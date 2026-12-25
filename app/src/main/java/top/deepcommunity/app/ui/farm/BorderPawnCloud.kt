package top.deepcommunity.app.ui.farm

import android.content.Context
import android.util.AtomicFile
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import okhttp3.CacheControl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.network.TokenManager
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject

internal const val PawnSaveCap = 512 * 1024
private const val EntryCap = 480 * 1024
internal val PawnOwner = Regex("[A-Za-z0-9_-]{1,80}")
private val monday = Regex("weekly:([0-9]{4}-[0-9]{2}-[0-9]{2})")
private val kinds = setOf("story", "guest", "stall", "shop", "night-seed", "night-story", "night-roam")

internal data class PawnLedger(val raw: String, val entries: JsonObject) {
    val hasProgress: Boolean get() = entries.keys.any { it != "night-seed" }
    val report: String get() {
        if (!hasProgress) return "无游戏进度"
        val total="${entries.keys.count { it != "night-seed" }} 项游戏进度"
        val shop=(entries["shop"] as? JsonPrimitive)?.content?.let { runCatching { readObject(it) }.getOrNull() }
        val days=(shop?.get("actions") as? JsonArray)?.count { row ->
            ((row as? JsonArray)?.firstOrNull() as? JsonPrimitive)?.content=="next_day"
        }
        return if(days==null)total else "营运第 ${days+1} 班 · $total"
    }
}
internal class PawnSyncError(message: String) : IOException(message)
private fun invalid(): Nothing = throw PawnSyncError("账簿格式或大小未通过核对，原存档不变。")
private fun readObject(text: String): JsonObject {
    var depth=0
    var quoted=false
    var escaped=false
    for(c in text){
        if(quoted){
            if(escaped)escaped=false else if(c=='\\')escaped=true else if(c=='"')quoted=false
        }else{
            when(c){
                '"' -> quoted=true
                '{','[' -> if(++depth>64)invalid()
                '}',']' -> if(--depth<0)invalid()
            }
        }
    }
    if(depth!=0||quoted)invalid()
    return try { Json.parseToJsonElement(text) as? JsonObject ?: invalid() }
    catch (_: IllegalArgumentException) { invalid() }
}
private fun JsonObject.strictInt(key: String): Int =
    (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull ?: invalid()
private fun JsonObject.strictString(key: String): String =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: invalid()
internal fun parsePawnLedger(raw: String): PawnLedger {
    if (raw.length > PawnSaveCap || raw.toByteArray(Charsets.UTF_8).size > PawnSaveCap) invalid()
    val root = readObject(raw)
    val entries = root["entries"] as? JsonObject ?: invalid()
    if (root.keys != setOf("schema","entries") || root.strictInt("schema") != 1 || entries.size > 128) invalid()
    for ((k, v) in entries) {
        val value = (v as? JsonPrimitive)?.takeIf { it.isString }?.content ?: invalid()
        val date = monday.matchEntire(k)?.groupValues?.get(1)
        val week = date?.let { runCatching { LocalDate.parse(it).let { day->day.year>0&&day.dayOfWeek==DayOfWeek.MONDAY } }.getOrDefault(false) } ?: false
        if ((!week && k !in kinds) || '\u0000' in value || value.toByteArray(Charsets.UTF_8).size > EntryCap) invalid()
        if (k == "night-seed") {
            if (!Regex("[A-Za-z0-9_-]{1,100}").matches(value)) invalid()
        } else readObject(value)
    }
    return PawnLedger(raw, entries)
}

private fun boundedText(input: InputStream, cap: Int): String {
    val out = ByteArrayOutputStream()
    val chunk = ByteArray(8192)
    while (true) {
        val n = input.read(chunk)
        if (n < 0) break
        if (n > cap - out.size()) invalid()
        out.write(chunk, 0, n)
    }
    return try { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(out.toByteArray())).toString() }
    catch (_: java.nio.charset.CharacterCodingException) { invalid() }
}

internal data class PawnCloudIdentity(val owner: String, val generation: Long)
internal data class PawnRemote(val slot: Int, val revision: Int, val date: String?, val ledger: PawnLedger?)

@HiltViewModel
internal class BorderPawnCloudViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val tokens: TokenManager,
) : ViewModel() {
    // UI-only memory belongs to the current account and auth generation.
    private var workspaceIdentity: PawnCloudIdentity? = null
    private var workspaceUi = PawnWorkspaceUi()
    internal fun workspaceFor(identity: PawnCloudIdentity?): PawnWorkspaceUi {
        if (workspaceIdentity != identity) {
            workspaceIdentity = identity
            workspaceUi = PawnWorkspaceUi()
        }
        return workspaceUi
    }
    private val advicePath = File(context.noBackupFilesDir, "border-pawn-advice-v1")
    private val adviceLock = kotlinx.coroutines.sync.Mutex()
    private val backups = File(context.noBackupFilesDir, "border-pawn-backups-v1")
    val loggedIn = tokens.isLoggedIn
    val generation = tokens.chatSessionGeneration
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS).writeTimeout(8, TimeUnit.SECONDS).callTimeout(12, TimeUnit.SECONDS).build()
    private val baseUrl = Constants.BASE_URL.toHttpUrl()
    fun identity(): PawnCloudIdentity? {
        if (!tokens.isLoggedIn.value) return null
        val owner = tokens.getCurrentUserJson()?.let { runCatching { readObject(it).strictString("id") }.getOrNull() }
            ?.takeIf(PawnOwner::matches) ?: return null
        return PawnCloudIdentity(owner, generation.value)
    }
    private fun requireCurrent(expected: PawnCloudIdentity) {
        if (identity() != expected) throw PawnSyncError("登录账号已变化，本次同步已暂停。")
    }
    private fun backupFile(identity: PawnCloudIdentity, slot: Int, type: String): AtomicFile {
        if (!PawnOwner.matches(identity.owner) || slot !in 1..3 || type !in setOf("local","cloud","device","synced")) invalid()
        if (!backups.isDirectory && !backups.mkdirs()) throw PawnSyncError("无法创建私有备份，未覆盖原档。")
        return AtomicFile(File(backups, "${identity.owner}-${slot}-${type}.json"))
    }
    suspend fun readBackup(identity: PawnCloudIdentity, slot: Int, type: String): PawnLedger? = withContext(Dispatchers.IO) {
        requireCurrent(identity)
        val file = backupFile(identity, slot, type)
        val backup = try { file.openRead().use { parsePawnLedger(boundedText(it, PawnSaveCap)) } }
        catch (_: java.io.FileNotFoundException) { null }
        requireCurrent(identity)
        backup
    }
    suspend fun keepBackup(identity: PawnCloudIdentity, slot: Int, type: String, ledger: PawnLedger) = withContext(Dispatchers.IO) {
        requireCurrent(identity)
        val file = backupFile(identity, slot, type)
        val output = file.startWrite()
        try {
            output.write(parsePawnLedger(ledger.raw).raw.toByteArray(Charsets.UTF_8))
            requireCurrent(identity)
            file.finishWrite(output)
        } catch (e: Exception) {
            file.failWrite(output)
            throw e
        }
    }
    private fun adviceFile(identity: PawnCloudIdentity, slot: Int, caseId: String): AtomicFile {
        requireCurrent(identity)
        if (slot !in 1..3 || !PawnAdviceKey.matches(caseId)) invalid()
        if (!advicePath.isDirectory && !advicePath.mkdirs()) throw IOException("Cannot create advice storage")
        return AtomicFile(File(advicePath, "${identity.owner}-$slot-$caseId.json"))
    }
    private fun adviceLines(file: AtomicFile): List<PawnAdviceLine> {
        val raw = try { file.openRead().use { boundedText(it, 8192) } }
        catch (_: java.io.FileNotFoundException) { return emptyList() }
        val rows = Json.parseToJsonElement(raw) as? JsonArray ?: invalid()
        if (rows.size > 5) invalid()
        return rows.map {
            val row = it as? JsonObject ?: invalid()
            val source = row.strictString("type")
            val line = row.strictString("line")
            if (source !in setOf("ai", "local") || line.length !in 1..360) invalid()
            PawnAdviceLine(line, source == "ai")
        }
    }
    suspend fun readAdvice(identity: PawnCloudIdentity, slot: Int, caseId: String): List<PawnAdviceLine> = withContext(Dispatchers.IO) {
        adviceLock.withLock { adviceLines(adviceFile(identity, slot, caseId)).also { requireCurrent(identity) } }
    }
    suspend fun appendAdvice(identity: PawnCloudIdentity, slot: Int, caseId: String, line: PawnAdviceLine): List<PawnAdviceLine> = withContext(Dispatchers.IO) {
        adviceLock.withLock {
            val file = adviceFile(identity, slot, caseId)
            val rows = adviceLines(file)
            if (rows.size >= 5) return@withLock rows
            if (line.line.length !in 1..360) invalid()
            val next = rows + line
            val packed = JsonArray(next.map { item -> buildJsonObject {
                put("type", if (item.fromAi) "ai" else "local")
                put("line", item.line)
            } }).toString().toByteArray(Charsets.UTF_8)
            val output = file.startWrite()
            try {
                output.write(packed)
                requireCurrent(identity)
                file.finishWrite(output)
            } catch (e: Exception) {
                file.failWrite(output)
                throw e
            }
            next
        }
    }
    suspend fun askAdvice(identity: PawnCloudIdentity, caseId: String, phase: String, evidence: List<String>, question: String): PawnAdviceReply =
        withContext(Dispatchers.IO) {
            requireCurrent(identity)
            if (!baseUrl.isHttps || !PawnAdviceKey.matches(caseId) || phase !in setOf("inspection","negotiation","decision") ||
                evidence.size > 4 || evidence.any { !PawnAdviceKey.matches(it) } || question.trim().length !in 1..160) invalid()
            val token = tokens.getAccessToken()?.takeIf { it.isNotBlank() } ?: throw PawnSyncError("请先登录深度社区。")
            val data = buildJsonObject {
                put("case_id", caseId)
                put("phase", phase)
                put("evidence", JsonArray(evidence.map { JsonPrimitive(it) }))
                put("question", question.trim())
            }
            val request = Request.Builder().url(baseUrl.newBuilder().encodedPath("/api/border-pawn/advice").query(null).build())
                .header("Authorization", "Bearer $token").header("Accept", "application/json")
                .cacheControl(CacheControl.FORCE_NETWORK)
                .post(data.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            requireCurrent(identity)
            http.newCall(request).execute().use { response ->
                requireCurrent(identity)
                if (!response.isSuccessful) throw PawnSyncError("站内 AI 暂不可用。")
                val body = response.body ?: invalid()
                if (body.contentLength() > 8192) invalid()
                val dto = readObject(boundedText(body.byteStream(), 8192))
                val source = dto.strictString("source")
                val reason = dto.strictString("reason")
                if (source !in setOf("ai", "local") || reason !in setOf("ok", "quota", "privacy", "unavailable")) invalid()
                val line = (dto["line"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.length in 1..360 }
                val remaining = (dto["remaining"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull?.takeIf { it in 0..5 }
                PawnAdviceReply(line, source, reason, remaining)
            }
        }
    suspend fun get(identity: PawnCloudIdentity, slot: Int): PawnRemote = execute(identity, slot, null, null)
    suspend fun put(identity: PawnCloudIdentity, slot: Int, revision: Int, ledger: PawnLedger): PawnRemote =
        execute(identity, slot, revision, ledger)
    private suspend fun execute(identity: PawnCloudIdentity, slot: Int, expected: Int?, ledger: PawnLedger?): PawnRemote =
        withContext(Dispatchers.IO) {
            requireCurrent(identity)
            if (slot !in 1..3 || !baseUrl.isHttps || (expected == null) != (ledger == null)) invalid()
            val access = tokens.getAccessToken()?.takeIf { it.isNotBlank() }
                ?: throw PawnSyncError("请先登录深度社区。")
            requireCurrent(identity)
            val url = baseUrl.newBuilder().encodedPath("/api/border-pawn/save").query(null)
                .addQueryParameter("slot", slot.toString()).build()
            val request = Request.Builder().url(url).header("Authorization", "Bearer $access")
                .header("Accept", "application/json").cacheControl(CacheControl.FORCE_NETWORK)
            if (expected != null && ledger != null) {
                if (expected !in 0 until Int.MAX_VALUE) invalid()
                val content = buildJsonObject { put("revision",expected);put("save",readObject(ledger.raw)) }.toString()
                if (content.toByteArray(Charsets.UTF_8).size > PawnSaveCap) invalid()
                request.put(content.toRequestBody("application/json; charset=utf-8".toMediaType()))
            }
            requireCurrent(identity)
            http.newCall(request.build()).execute().use { response ->
                requireCurrent(identity)
                when (response.code) {
                    401,403 -> throw PawnSyncError("这个登录状态不能访问账号存档。请重新登录，原档不变。")
                    404 -> throw PawnSyncError("网站尚未提供账号存档接口；仍可在本机离线玩。")
                    409 -> throw PawnSyncError("网页或另一台设备改了云端账簿，没覆盖。请重新核对两份存档。")
                    413,422 -> throw PawnSyncError("网站无法接收这份账簿，原本机档仍保留。")
                }
                if (!response.isSuccessful) throw PawnSyncError("云端暂不可用，本机进度仍保留。")
                val body = response.body ?: invalid()
                if (body.contentLength() > PawnSaveCap + 8192) invalid()
                val dto = readObject(boundedText(body.byteStream(),PawnSaveCap+8192))
                val revision = dto.strictInt("revision")
                if (dto.strictString("owner") != identity.owner || dto.strictInt("slot") != slot || revision < 0 ||
                    expected != null && revision != expected + 1) invalid()
                val date = (dto["updated_at"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.take(64)
                val data = dto["save"] as? JsonObject
                if (expected == null && ((revision == 0) == (data != null))) invalid()
                if (expected == null && revision == 0 && dto["save"] != kotlinx.serialization.json.JsonNull) invalid()
                requireCurrent(identity)
                PawnRemote(slot,revision,date,data?.let { parsePawnLedger(it.toString()) })
            }
        }
}

