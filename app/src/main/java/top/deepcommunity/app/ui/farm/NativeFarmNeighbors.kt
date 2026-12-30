package top.deepcommunity.app.ui.farm

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.*
import top.deepcommunity.app.core.designsystem.component.*

private interface NativeNeighborApi {
    @GET("api/farm/neighbors") suspend fun page(@Query("friends_only") friends: Boolean,
        @Query("stealable_only") ready: Boolean, @Query("offset") offset: Int): Response<NativeNeighborPage>
    @POST("api/farm/visit/{id}/open") suspend fun open(@Path("id") id: String): Response<NativeNeighborGarden>
    @GET("api/farm/visit/{id}") suspend fun detail(@Path("id") id: String): Response<NativeNeighborGarden>
    @POST("api/farm/visit/{id}/ticket")
    @Headers("Cache-Control: no-store")
    suspend fun ticket(@Path("id") id: String, @Body request: NativeNeighborAction): Response<NeighborTicket>
    @POST("api/farm/visit/{id}/interact") suspend fun action(@Path("id") id: String,
        @Body action: NativeNeighborAction): Response<NativeNeighborResult>
    @GET("api/farm/script-verification")
    @Headers("Cache-Control: no-store")
    suspend fun challenge(): Response<NeighborChallengeDto>
    @POST("api/farm/script-verification")
    @Headers("Cache-Control: no-store")
    suspend fun verify(@Body request: NeighborVerifyRequest): Response<NeighborVerifyResult>
    @POST("api/farm/visit/{id}/orchard/pick") suspend fun fruit(@Path("id") id: String,
        @Body pick: NativeNeighborFruit): Response<NativeNeighborResult>
}

@Serializable internal data class NativeNeighborPage(val neighbors: List<NativeNeighborGarden> = emptyList(),
    val offset: Int? = null, @SerialName("has_more") val hasMore: Boolean = false, val restriction: String? = null)
@Serializable internal data class NativeNeighborGarden(val id: String, val name: String,
    @SerialName("visitor_mode") val mode: String = "", val plots: List<NativeNeighborPlot> = emptyList(),
    val orchard: List<NativeNeighborTree?> = emptyList())
@Serializable internal data class NativeNeighborPlot(@SerialName("plot_id") val id: Int,
    @SerialName("crop_id") val crop: String? = null, val progress: Int = 0, @SerialName("soil_state") val soil: String? = null,
    val rotten: Boolean = false, val withered: Boolean? = null, val mutation: String? = null,
    @SerialName("is_greenhouse") val greenhouse: Boolean? = null, @SerialName("is_tea_field") val tea: Boolean? = null,
    @SerialName("has_bugs") val bugs: Boolean? = null, @SerialName("has_weeds") val weeds: Boolean? = null,
    @SerialName("can_steal") val canSteal: Boolean = false, @SerialName("can_pick") val canPick: Boolean = false,
    @SerialName("basket_units") val basketUnits: Int = 0) {
    val healthy get() = crop != null && !rotten && withered != true && mutation != "evil"
    val canWater get() = healthy && greenhouse != true && progress < 100 && soil == "dry"
    val title get() = when { tea == true -> "茶田 ${id - 21}"; greenhouse == true -> "温室 ${id - 15}"; else -> "露天 ${id + 1}" }
}
@Serializable internal data class NativeNeighborTree(val species: String, val ready: Int = 0,
    @SerialName("can_pick") val canPick: Boolean = false)
@Serializable internal data class NeighborTicket(val ticket: String?)
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
@Serializable internal data class NativeNeighborAction(
    val action: String, @SerialName("plot_id") val plotId: Int, val basket: Boolean,
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val ticket: String? = null
)

private val visitTicketFormat = Regex("[0-9]{1,12}[.][0-9a-f]{32}[.][0-9a-f]{64}")

internal fun neighborTicket(response: Response<NeighborTicket>): String? {
    // Older servers have no ticket route. A transport or guard failure is never
    // permission to send an interaction, and mutations are never replayed.
    if (response.code() == 404 || response.code() == 405) {
        response.errorBody()?.close()
        return null
    }
    return farmBody(response).ticket?.also { require(visitTicketFormat.matches(it)) }
}

internal fun requiresGardenChallenge(response: Response<*>) =
    response.code() == 429 && response.headers()["X-Farm-Challenge-Required"] == "1"

@Serializable private data class NativeNeighborFruit(@SerialName("plot_id") val plotId: Int)
@Serializable private data class NativeNeighborResult(val message: String? = null,
    @SerialName("neighbor_plots") val plots: List<NativeNeighborPlot>? = null,
    @SerialName("neighbor_orchard") val orchard: List<NativeNeighborTree?>? = null)

@Serializable private data class NeighborChallengeDto(
    @SerialName("challenge_id") val id: String, val image: String,
    @SerialName("expires_in") val expiresIn: Int,
    @SerialName("attempts_remaining") val attemptsRemaining: Int,
)
@Serializable private data class NeighborVerifyRequest(@SerialName("challenge_id") val id: String, val answer: String)
@Serializable private data class NeighborVerifyResult(
    val verified: Boolean, @SerialName("attempts_remaining") val attemptsRemaining: Int = 0,
    @SerialName("cooldown_seconds") val cooldownSeconds: Int = 0,
)
internal data class NeighborChallenge(val id: String, val image: Bitmap, val deadline: Long, val attempts: Int)
private val verificationId = Regex("^[A-Za-z0-9_-]{43}$")
internal data class NativeNeighborState(val ready: Boolean = true, val friends: Boolean = false, val offset: Int = 0,
    val page: NativeNeighborPage? = null, val detail: NativeNeighborGarden? = null, val loading: Boolean = true,
    val busy: Boolean = false, val error: String? = null, val message: String? = null, val changes: Int = 0,
    val verificationRequired: Boolean = false, val verificationOpen: Boolean = false,
    val challenge: NeighborChallenge? = null)

@HiltViewModel
internal class NativeFarmNeighborsViewModel @Inject constructor(retrofit: Retrofit) : ViewModel() {
    private val api = retrofit.create(NativeNeighborApi::class.java)
    private val state = MutableStateFlow(NativeNeighborState())
    val ui = state.asStateFlow()
    private var pageJob: Job? = null
    init { page() }
    fun page(offset: Int = ui.value.offset, ready: Boolean = ui.value.ready, friends: Boolean = ui.value.friends) {
        val prev = ui.value
        if (prev.busy) return
        pageJob?.cancel()
        state.value = prev.copy(ready = ready, friends = friends, offset = offset, loading = true,
            page = prev.page.takeIf { ready == prev.ready && friends == prev.friends && offset == prev.offset }, error = null)
        pageJob = viewModelScope.launch {
            try {
                val result = farmBody(api.page(friends, ready, offset))
                state.update { it.copy(page = result, offset = result.offset ?: offset, loading = false) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { state.update { it.copy(loading = false, error = farmFeedback(e)) } }
        }
    }
    fun enter(id: String, announce: Boolean) = act {
        val garden = farmBody(if (announce) api.open(id) else api.detail(id))
        state.update { it.copy(detail = garden) }
    }
    fun leave() { if (!ui.value.busy) state.update { it.copy(detail = null, error = null, message = null,
        verificationOpen = false, challenge = null) } }
    fun gardenAction(action: String, plot: Int, basket: Boolean = false) {
        val garden = ui.value.detail ?: return
        if (action == "steal" && ui.value.verificationRequired) { showVerification(); return }
        act(refreshQueue = true) {
            val request = NativeNeighborAction(action, plot, basket)
            val ticket = if (action == "steal") {
                val issued = api.ticket(garden.id, request)
                if (requiresGardenChallenge(issued)) {
                    beginVerification(issued)
                    return@act
                }
                neighborTicket(issued)
            } else null
            val response = if (action == "fruit") api.fruit(garden.id, NativeNeighborFruit(plot))
                else api.action(garden.id, request.copy(ticket = ticket))
            // Only the explicit server challenge header on theft triggers verification.
            // Do not turn ordinary 429s, or gardening and help actions, into challenges.
            if (action == "steal" && requiresGardenChallenge(response)) {
                beginVerification(response)
                return@act
            }
            val result = farmBody(response)
            state.update { before ->
                val latest = garden.copy(plots = result.plots ?: garden.plots, orchard = result.orchard ?: garden.orchard)
                before.copy(detail = latest, changes = before.changes + 1, message = result.message,
                    page = before.page?.let { page -> page.copy(neighbors = page.neighbors.mapNotNull {
                        if (it.id != latest.id) it else latest.takeUnless { before.ready && latest.plots.none(NativeNeighborPlot::canSteal) }
                    }) })
            }
        }
    }
    private suspend fun beginVerification(response: Response<*>) {
        response.errorBody()?.close()
        state.update { it.copy(verificationRequired = true, verificationOpen = true, challenge = null) }
        loadVerification()
    }

    private suspend fun loadVerification() {
        val response = api.challenge()
        if (response.code() == 409) {
            response.errorBody()?.close()
            state.update { it.copy(verificationRequired = false, verificationOpen = false, challenge = null,
                message = "当前无需验证，请手动重新尝试偷菜。") }
            return
        }
        val value = farmBody(response)
        val prefix = "data:image/png;base64,"
        require(value.id.matches(verificationId) && value.expiresIn in 1..600 &&
            value.attemptsRemaining in 1..3 && value.image.startsWith(prefix) &&
            value.image.length in (prefix.length + 1)..131072)
        // The challenge is ephemeral, locally decoded from a strictly bounded PNG.
        // Never load or follow an arbitrary remote image URL.
        val bitmap = withContext(Dispatchers.Default) {
            val bytes = Base64.decode(value.image.substring(prefix.length), Base64.NO_WRAP)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            require(bounds.outWidth in 1..1024 && bounds.outHeight in 1..512 && bounds.outMimeType == "image/png")
            requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        }
        state.update { it.copy(challenge = NeighborChallenge(value.id, bitmap,
            SystemClock.elapsedRealtime() + value.expiresIn * 1000L, value.attemptsRemaining)) }
    }

    fun showVerification() {
        if (ui.value.busy || !ui.value.verificationRequired) return
        state.update { it.copy(verificationOpen = true) }
        val current = ui.value.challenge
        if (current == null || current.deadline <= SystemClock.elapsedRealtime()) refreshVerification()
    }
    fun closeVerification() {
        if (!ui.value.busy) state.update { it.copy(verificationOpen = false, challenge = null, error = null) }
    }
    fun refreshVerification() = act {
        if (!ui.value.verificationRequired) return@act
        state.update { it.copy(challenge = null, verificationOpen = true) }
        loadVerification()
    }
    fun verifyChallenge(answer: String) {
        val current = ui.value.challenge ?: return
        if (answer.length != 5 || !answer.all { it in 'A'..'Z' || it in '0'..'9' } ||
            current.deadline <= SystemClock.elapsedRealtime()) return
        act {
            val response = api.verify(NeighborVerifyRequest(current.id, answer))
            if (response.code() == 409) {
                response.errorBody()?.close()
                state.update { it.copy(verificationOpen = false, verificationRequired = false, challenge = null,
                    message = "验证已失效，请手动重新尝试偷菜。") }
                return@act
            }
            val result = farmBody(response)
            when {
                result.verified -> state.update { it.copy(verificationRequired = false, verificationOpen = false,
                    challenge = null, message = "验证成功，请手动重新尝试偷菜。") }
                result.attemptsRemaining > 0 -> state.update { it.copy(challenge = current.copy(attempts = result.attemptsRemaining),
                    error = "验证码不正确，请再试一次。") }
                else -> state.update { it.copy(verificationRequired = false, verificationOpen = false, challenge = null,
                    error = "偷菜暂时冷却，请在 ${result.cooldownSeconds.coerceAtLeast(1)} 秒后再试。正常种植不受影响。") }
            }
        }
    }

    private fun act(refreshQueue: Boolean = false, body: suspend () -> Unit) {
        if (state.value.busy) return
        pageJob?.cancel()
        state.update { it.copy(busy = true, loading = false, error = null, message = null) }
        viewModelScope.launch {
            try {
                body()
                state.update { it.copy(busy = false) }
                if (refreshQueue && ui.value.ready && !ui.value.verificationRequired) page()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { state.update { it.copy(busy = false, error = farmFeedback(e)) } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FarmNeighbors(onClose: () -> Unit, cropName: (String) -> String, onFarmChanged: () -> Unit,
    basketAvailable: Boolean, onCare: (String) -> Unit, vm: NativeFarmNeighborsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsState()
    val detail = ui.detail
    val changed by rememberUpdatedState(onFarmChanged)
    var confirm by remember { mutableStateOf<Pair<NativeNeighborPlot, Boolean>?>(null) }
    LaunchedEffect(ui.changes) { if (ui.changes > 0) changed() }
    GlassBottomSheet(onDismissRequest = { if (!ui.busy) { vm.leave(); onClose() } }) {
        Column(Modifier.fillMaxWidth().heightIn(max = 590.dp).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(detail?.name ?: "邻居菜地", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                QuietActivityDots(ui.loading || ui.busy)
                GlyphTextButton(onClick = { if (detail == null) onClose() else vm.leave() }, enabled = !ui.busy) {
                    Text(if (detail == null) "关闭" else "返回邻居")
                }
            }
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            ui.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (ui.verificationRequired && !ui.verificationOpen) {
                GlyphTextButton({ vm.showVerification() }, enabled = !ui.busy) { Text("完成防脚本验证") }
            }
            if (detail == null) {
                GlassTabs(listOf("可偷菜", "所有菜地"), if (ui.ready) 0 else 1, { vm.page(0, ready = it == 0) },
                    farmGlyphs = listOf(FarmGlyph.Harvest, FarmGlyph.Neighbors))
                GlyphTextButton(onClick = { vm.page(0, friends = !ui.friends) }, enabled = !ui.busy) {
                    Text(if (ui.friends) "只看关注：开" else "只看关注：关")
                }
                val entries = ui.page?.neighbors.orEmpty()
                if (entries.isEmpty() && !ui.loading && ui.error == null) Text(ui.page?.restriction ?: "本范围暂时没有可显示的菜地。")
                val wave = rememberContentWave(true, entries.isNotEmpty(), key = Triple(ui.ready, ui.friends, ui.offset))
                FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    itemsIndexed(entries, key = { _, x -> x.id }) { i, x ->
                        FarmGlassCard(Modifier.contentWave(wave, i)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(x.name, style = MaterialTheme.typography.titleMedium)
                                    val count = x.plots.count { it.canSteal || it.canPick } + x.orchard.count { it?.canPick == true }
                                    Text("${if (x.mode == "classic") "可偷" else "可采"} $count", style = MaterialTheme.typography.bodySmall)
                                }
                                GlyphTextButton({ vm.enter(x.id, true) }, enabled = !ui.busy) { Text("串门") }
                            }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlyphTextButton({ vm.page((ui.offset - 24).coerceAtLeast(0)) }, enabled = !ui.loading && !ui.busy && ui.offset > 0) { Text("上一页") }
                    GlyphTextButton({ vm.page(ui.offset + 24) }, enabled = !ui.loading && !ui.busy && ui.page?.hasMore == true) { Text("下一页") }
                    GlyphTextButton({ vm.page() }, enabled = !ui.loading && !ui.busy) { FarmActionLabel(FarmGlyph.Refresh, "刷新") }
                }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlyphTextButton({ vm.gardenAction("like", 0) }, enabled = !ui.busy) { Text("点赞") }
                    GlyphTextButton({ vm.enter(detail.id, false) }, enabled = !ui.busy) { Text("刷新这块菜园") }
                    GlyphTextButton({ onCare(detail.id) }, enabled = !ui.busy) { FarmActionLabel(FarmGlyph.Care, "受托照料") }
                }
                val plots = remember(detail.plots) { detail.plots.sortedWith(compareByDescending<NativeNeighborPlot> { it.canSteal || it.canPick }
                    .thenByDescending { it.canWater || it.bugs == true || it.weeds == true }.thenBy { it.id }) }
                val wave = rememberContentWave(true, plots.isNotEmpty(), key = detail.id)
                FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    itemsIndexed(plots, key = { _, x -> x.id }) { i, x ->
                        FarmGlassCard(Modifier.contentWave(wave, i)) {
                            Text("${x.title} · ${x.crop?.let(cropName) ?: "空地"}")
                            if (x.healthy) Text(if (x.progress >= 100) "已成熟" else "生长 ${x.progress.coerceIn(0, 100)}%")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (x.canSteal) GlyphFilledTonalButton({ confirm = x to false }, enabled = !ui.busy) { FarmActionLabel(FarmGlyph.Harvest, "偷菜") }
                                if (basketAvailable && detail.mode == "classic" && x.basketUnits > 0) GlyphTextButton({ confirm = x to true }, enabled = !ui.busy) { Text("用顺手篮") }
                                if (x.canPick) GlyphFilledTonalButton({ vm.gardenAction("pick", x.id) }, enabled = !ui.busy) { FarmActionLabel(FarmGlyph.Harvest, "采摘") }
                                if (x.canWater) GlyphTextButton({ vm.gardenAction("help_water", x.id) }, enabled = !ui.busy) { FarmActionLabel(FarmGlyph.Water, "浇水") }
                                if (x.healthy && x.bugs == true) GlyphTextButton({ vm.gardenAction("help_debug", x.id) }, enabled = !ui.busy) { Text("除虫") }
                                if (x.healthy && x.weeds == true) GlyphTextButton({ vm.gardenAction("help_weed", x.id) }, enabled = !ui.busy) { Text("除草") }
                            }
                        }
                    }
                    itemsIndexed(detail.orchard, key = { index, _ -> "tree:$index" }) { i, tree ->
                        if (tree != null) FarmGlassCard {
                            Text("果树 ${i + 1} · ${cropName(tree.species)} · ${tree.ready} 份")
                            if (tree.canPick) GlyphTextButton({ vm.gardenAction("fruit", i) }, enabled = !ui.busy) { FarmActionLabel(FarmGlyph.Harvest, "采摘") }
                        }
                    }
                }
            }
        }
    }
    if (ui.verificationOpen) NeighborVerificationDialog(ui, vm::refreshVerification, vm::verifyChallenge, vm::closeVerification)
    confirm?.let { (x, basket) ->
        FarmConfirmation(if (basket) "用顺手篮？" else "尝试偷菜？",
            "${x.title} · ${x.crop?.let(cropName) ?: "作物"}。触发防御可能被罚款或降低信誉。" +
                if (basket) "可能消耗一个顺手篮。" else "",
            { confirm = null }, { confirm = null; vm.gardenAction("steal", x.id, basket) })
    }
}


@Composable
private fun NeighborVerificationDialog(
    ui: NativeNeighborState, refresh: () -> Unit, verify: (String) -> Unit, close: () -> Unit,
) {
    val challenge = ui.challenge
    var answer by remember(challenge?.id, challenge?.attempts, challenge?.deadline) { mutableStateOf("") }
    var now by remember(challenge?.deadline) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(challenge?.deadline) {
        while (challenge != null && now < challenge.deadline) {
            delay(1000)
            now = SystemClock.elapsedRealtime()
        }
    }
    val remaining = (((challenge?.deadline ?: now) - now + 999) / 1000).coerceAtLeast(0)
    GlassAlertDialog(
        onDismissRequest = { if (!ui.busy) close() },
        title = { Text("菜园防脚本验证") },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("仅用于非正常高频偷菜风险验证。种植、采摘和互助不受影响。")
                if (challenge != null && remaining > 0) {
                    Image(challenge.image.asImageBitmap(), contentDescription = "请输入图中的五位验证码",
                        modifier = Modifier.fillMaxWidth().heightIn(max = 96.dp))
                    Text("剩余 ${challenge.attempts} 次尝试 · ${remaining} 秒内有效",
                        style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = answer, onValueChange = { answer = it.uppercase(java.util.Locale.ROOT)
                            .filter { c -> c in 'A'..'Z' || c in '0'..'9' }.take(5) },
                        modifier = Modifier.fillMaxWidth(), label = { Text("五位验证码") },
                        singleLine = true, enabled = !ui.busy,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    )
                } else Text(if (ui.busy) "正在获取验证码…" else "验证码未加载或已过期。")
                ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                GlyphTextButton(onClick = refresh, enabled = !ui.busy) { Text("刷新验证码") }
            }
        },
        confirmButton = {
            GlyphTextButton(onClick = { verify(answer) },
                enabled = !ui.busy && challenge != null && remaining > 0 && answer.length == 5) {
                Text("验证")
            }
        },
        dismissButton = { GlyphTextButton(onClick = close, enabled = !ui.busy) { Text("暂不验证") } },
    )
}
