package top.deepcommunity.app.ui.travel

import android.os.SystemClock
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import retrofit2.Retrofit
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.model.SendMessageRequest
import java.util.UUID
import javax.inject.Inject

data class TravelUi(
    val office: TravelOfficeState? = null, val busy: Boolean = false, val message: String? = null,
    val needsSync: Boolean = false, val letters: List<TravelLetter> = emptyList(),
    val starred: Boolean = false, val city: String = "", val hasMore: Boolean = false,
    val rooms: List<TravelShareRoom>? = null, val shareLetter: TravelLetter? = null,
    val shareUncertain: Boolean = false, val observedAt: Long = 0L,
    val downloading: Boolean = false,
) {
    fun serverNow(elapsed: Long = SystemClock.elapsedRealtime()): Long =
        (office?.now ?: 0) + ((elapsed - observedAt).coerceAtLeast(0) / 1000)
}

@HiltViewModel
class TravelOfficeViewModel @Inject constructor(retrofit: Retrofit, private val tokens: TokenManager, @ApplicationContext private val context: Context) : ViewModel() {
    private val api = retrofit.create(TravelApi::class.java)
    private val state = MutableStateFlow(TravelUi())
    val ui = state.asStateFlow()
    private var generation = tokens.chatSessionGeneration.value
    private var autoDue: Long? = null
    private var shareRequest: String? = null
    private var uploaded: Pair<Int, String>? = null
    private var pendingRoom: String? = null
    init {
        viewModelScope.launch {
            tokens.chatSessionGeneration.collect {
                if (generation != it) {
                    generation = it
                    state.value = TravelUi()
                    autoDue = null; shareRequest = null; uploaded = null; pendingRoom = null
                }
            }
        }
    }
    private fun valid(session: EditorSession) =
        tokens.isLoggedIn.value && tokens.chatSessionGeneration.value == session.generation
    private fun session() = EditorSession(tokens.chatSessionGeneration.value)
    private fun start(block: suspend (EditorSession) -> Unit) {
        if (state.value.busy || !tokens.isLoggedIn.value) return
        val owner = session()
        state.value = state.value.copy(busy = true, message = null)
        viewModelScope.launch {
            try { block(owner) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (valid(owner)) state.value = state.value.copy(message = "暂时无法连接旅行邮局，请刷新后核对")
            } finally { if (valid(owner)) state.value = state.value.copy(busy = false) }
        }
    }
    private fun <T> value(response: Response<T>): T {
        if (response.isSuccessful) return response.body() ?: error("空响应")
        val detail = response.errorBody()?.use { body ->
            runCatching { org.json.JSONObject(body.string()).optString("detail").take(160) }.getOrNull()
        }
        throw TravelFailure(detail?.takeIf { it.isNotBlank() } ?: "请求失败 (${response.code()})")
    }
    private class TravelFailure(message: String) : Exception(message)
    fun sync() = action(TravelAction("sync"))
    fun syncIfDue(now: Long) {
        val end = state.value.office?.trip?.end ?: return
        if (now >= end && autoDue != end && !state.value.busy) { autoDue = end; sync() }
    }
    fun action(action: TravelAction) {
        val before = state.value
        if (action.op != "sync" && (before.needsSync || before.office == null)) return
        if (state.value.busy) return
        val payload = before.office?.payload(action) ?: action.copy(version = -1, hasCatalog = false, companion = "")
        if (action.companion.isNotEmpty() && payload.companion != action.companion) return
        // Version checks and a refresh after an uncertain write prevent accidental
        // repeat spending/departures. No blind retries of a mutation.
        if (action.op != "sync") state.value = before.copy(needsSync = true)
        start { owner ->
            try {
                var office = value(api.office(owner, payload)).withCatalog(before.office)
                // An updated server may change route IDs after our cached catalog. A read-only
                // sync fetches the missing catalog once, never replays the original mutation.
                if (office.cities.isEmpty() && office.routes.isNotEmpty()) {
                    if (!valid(owner)) return@start
                    office = value(api.office(owner, TravelAction("sync")))
                }
                require(office.cities.isNotEmpty() || office.routes.isEmpty())
                if (!valid(owner)) return@start
                val current = state.value
                val filtered = current.starred || current.city.isNotEmpty()
                val message = when (action.op) {
                    "go" -> "已出发，离线也会按时归来"
                    "buy" -> "已购买，金币由菜园账本扣除"
                    "sync" -> if (before.office != null && office.count > before.office.count) "新信到了，收益已到账" else null
                    else -> null
                }
                state.value = current.copy(office = office, needsSync = false, observedAt = SystemClock.elapsedRealtime(),
                    letters = if (filtered) current.letters else office.letters,
                    hasMore = if (filtered) current.hasMore else office.letters.size >= 24,
                    message = message)
                if (filtered) {
                    val rows = value(api.letters(owner, 0, current.starred, current.city))
                    if (valid(owner)) state.value = state.value.copy(letters = rows, hasMore = rows.size >= 24)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (valid(owner)) state.value = state.value.copy(needsSync = action.op != "sync" || before.needsSync,
                    message = if (e is TravelFailure) e.message else "网络中断，结果未确认，请先刷新")
            }
        }
    }
    fun history(starred: Boolean = false, city: String = "", more: Boolean = false) {
        val before = state.value
        if (more && !before.hasMore) return
        val cursor = if (more) before.letters.lastOrNull()?.number ?: return else 0
        start { owner ->
            try {
                val rows = value(api.letters(owner, cursor, starred, city))
                if (valid(owner)) state.value = state.value.copy(
                    letters = if (more) (before.letters + rows).distinctBy { it.number } else rows,
                    starred = starred, city = city, hasMore = rows.size >= 24)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { if (valid(owner)) state.value = state.value.copy(message = e.message ?: "信件加载失败") }
        }
    }
    fun downloadOriginal(art: String, uri: Uri, expectedGeneration: Long) {
        // The picker can outlive the account or race a resume-triggered sync.
        // Download is an independent read-only operation, not another game mutation.
        if (expectedGeneration != tokens.chatSessionGeneration.value ||
            state.value.office?.canDownload(art) != true || state.value.downloading || !tokens.isLoggedIn.value) {
            viewModelScope.launch(Dispatchers.IO) { runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) } }
            return
        }
        val owner = session()
        state.value = state.value.copy(downloading = true)
        viewModelScope.launch {
            var saved = false
            var temporary: java.io.File? = null
            try {
                val response = value(api.original(owner, art))
                withContext(Dispatchers.IO) {
                    val file = java.io.File.createTempFile("travel-card-", ".part", context.cacheDir)
                    temporary = file
                    response.use { body ->
                        require(body.contentType()?.type == "image" && body.contentType()?.subtype == "png")
                        file.outputStream().use { output ->
                            val stream = body.byteStream()
                            val header = ByteArray(8)
                            java.io.DataInputStream(stream).readFully(header)
                            require(isTravelPng(header))
                            output.write(header)
                            val buffer = ByteArray(32768)
                            var size = header.size
                            while (true) {
                                val n = stream.read(buffer)
                                if (n < 0) break
                                require(valid(owner) && size + n <= 24 * 1024 * 1024)
                                output.write(buffer, 0, n)
                                size += n
                            }
                        }
                    }
                    require(valid(owner))
                    context.contentResolver.openOutputStream(uri, "w")?.use { stream ->
                        file.inputStream().use { input ->
                            val buffer = ByteArray(32768)
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                require(valid(owner))
                                stream.write(buffer, 0, n)
                            }
                        }
                    } ?: error("无法保存此文件")
                    require(valid(owner))
                    saved = true
                }
                if (valid(owner)) state.value = state.value.copy(message = "明信片原图已保存")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (valid(owner)) state.value = state.value.copy(message = (e as? TravelFailure)?.message ?: "原图保存失败，请重试")
            } finally {
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                    temporary?.delete()
                    if (!saved) runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                }
                if (valid(owner)) state.value = state.value.copy(downloading = false)
            }
        }
    }
    fun downloadGeneration(): Long = tokens.chatSessionGeneration.value
    fun openShare(letter: TravelLetter) {
        if (state.value.shareUncertain) return
        start { owner ->
            val rooms = value(api.rooms(owner)).filter { it.isMember }
            if (valid(owner)) {
                shareRequest = UUID.randomUUID().toString(); uploaded = null; pendingRoom = null
                state.value = state.value.copy(rooms = rooms, shareLetter = letter, shareUncertain = false)
            }
        }
    }
    fun closeShare() {
        if (state.value.busy) return
        state.value = state.value.copy(rooms = null, shareLetter = null, shareUncertain = false)
        shareRequest = null; uploaded = null; pendingRoom = null
    }
    fun share(roomId: String) {
        val before = state.value
        val letter = before.shareLetter ?: return
        val city = before.office?.cities?.get(letter.city) ?: return
        if (before.rooms?.none { it.id == roomId && it.isMember } != false || travelArt(city.id) == null) return
        val uuid = shareRequest ?: return
        if (pendingRoom != null && pendingRoom != roomId) return
        start { owner ->
            try {
                val url = uploaded?.takeIf { it.first == letter.number }?.second ?: run {
                    val art = letterArt(city, letter)
                    val response = value(if (before.office?.passportAvailable() == true) api.preview(owner, art) else api.artwork(owner, city.id))
                    val bytes = withContext(Dispatchers.IO) {
                        response.use { body ->
                            val stream = body.byteStream()
                            val out = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(16384)
                            while (true) {
                                val n = stream.read(buffer)
                                if (n < 0) break
                                require(out.size() + n <= 5 * 1024 * 1024)
                                out.write(buffer, 0, n)
                            }
                            out.toByteArray()
                        }
                    }
                    if (!valid(owner)) return@start
                    val part = MultipartBody.Part.createFormData("file", "${letterArt(city, letter)}.webp", bytes.toRequestBody("image/webp".toMediaType()))
                    val link = value(api.upload(owner, part)).url?.takeIf { it.isNotBlank() } ?: error("未返回图片")
                    uploaded = letter.number to link
                    link
                }
                if (!valid(owner)) return@start
                pendingRoom = roomId
                // Identical UUID and body if the user explicitly retries an uncertain send.
                value(api.send(owner, roomId, SendMessageRequest(publicTravelMessage(city, letter, url), uuid)))
                if (valid(owner)) {
                    state.value = state.value.copy(rooms = null, shareLetter = null, shareUncertain = false, message = "明信片已寄到群聊")
                    uploaded = null; shareRequest = null; pendingRoom = null
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { if (valid(owner)) state.value = state.value.copy(shareUncertain = pendingRoom != null,
                message = if (pendingRoom != null) "寄送结果尚未确认，请核对群聊，或重试原消息" else (e as? TravelFailure)?.message ?: "寄送失败") }
        }
    }
}
