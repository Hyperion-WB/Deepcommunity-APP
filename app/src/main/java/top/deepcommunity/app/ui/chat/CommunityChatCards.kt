package top.deepcommunity.app.ui.chat

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path as ApiPath
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import top.deepcommunity.app.core.designsystem.component.LiquidDialog
import top.deepcommunity.app.core.designsystem.component.LiquidDialogButton
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.ui.profile.IdentityItemDto
import top.deepcommunity.app.ui.profile.IdentityProfileDto
import top.deepcommunity.app.ui.profile.IdentityPreview
import top.deepcommunity.app.ui.profile.identityArtCodes
import top.deepcommunity.app.ui.profile.normalizedIdentityFields

internal enum class CommunityCardMode(val label: String) { Normal("完整卡片"), Compact("紧凑摘要"), Plain("纯文字") }

internal object CommunityCardPreferences {
    private const val KEY = "community_card_mode"
    private val mutable = MutableStateFlow(CommunityCardMode.Normal)
    val mode = mutable.asStateFlow()

    fun load(context: Context) {
        val saved = context.getSharedPreferences("community_cards", Context.MODE_PRIVATE).getString(KEY, null)
        mutable.value = CommunityCardMode.entries.firstOrNull { it.name == saved } ?: CommunityCardMode.Normal
    }

    fun update(context: Context, mode: CommunityCardMode) {
        context.getSharedPreferences("community_cards", Context.MODE_PRIVATE).edit().putString(KEY, mode.name).apply()
        mutable.value = mode
    }
}

internal sealed interface CommunityChatCard {
    data class Identity(val id: String) : CommunityChatCard
    data class Settlement(val title: String, val players: Int, val rounds: Int, val reason: String?) : CommunityChatCard
    data object SettlementUnavailable : CommunityChatCard
}

private const val CARD_UUID = "[a-fA-F0-9]{8}(?:-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}"
private val identityLink = Regex("(?:https://(?:www\\.)?deepcommunity\\.top)?/\\?identityCard=($CARD_UUID)")
private val identityMarkdown = Regex("\\[查看社区身份卡]\\(([^)]+)\\)")
private val uuidOnly = Regex(CARD_UUID)

internal fun parseCommunityChatCard(type: String, body: String, group: Boolean): CommunityChatCard? {
    if (type == "undercover_end") {
        if (!group || body.length > 2048) return CommunityChatCard.SettlementUnavailable
        val obj = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return CommunityChatCard.SettlementUnavailable
        val gameId = obj.text("game_id")
        val title = when (obj.text("winner")) {
            "civilians" -> "平民获胜"
            "undercover" -> "卧底获胜"
            "cancelled" -> "本局已取消"
            else -> return CommunityChatCard.SettlementUnavailable
        }
        val players = (obj["players"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
        val rounds = (obj["rounds"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
        if (gameId == null || !uuidOnly.matches(gameId) || players == null || players !in 3..64 ||
            rounds == null || rounds !in 1..100) return CommunityChatCard.SettlementUnavailable
        val reason = obj.text("reason")?.take(88)?.trim()?.takeUnless { it.any(Char::isISOControl) }
        return CommunityChatCard.Settlement(title, players, rounds, reason)
    }
    if (type != "text" || body.length > 180) return null
    val clean = body.trim()
    val url = identityMarkdown.matchEntire(clean)?.groupValues?.get(1) ?: clean
    return identityLink.matchEntire(url)?.let { CommunityChatCard.Identity(it.groupValues[1].lowercase()) }
}

private fun JsonObject.text(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

@Composable
internal fun CommunityChatCardContent(card: CommunityChatCard, mode: CommunityCardMode, onIdentity: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    when (card) {
        is CommunityChatCard.Identity -> if (mode == CommunityCardMode.Normal) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                CommunityCardMark(false)
                Text("社区身份卡", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("打开后查看对方选择公开的资料", style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant)
                GlyphTextButton(onClick = { onIdentity(card.id) }) { Text("查看身份卡") }
            }
        } else GlyphTextButton(onClick = { onIdentity(card.id) }) { Text("查看社区身份卡") }
        is CommunityChatCard.Settlement -> {
            val summary = "${card.title} · ${card.players} 人 · ${card.rounds} 轮"
            if (mode == CommunityCardMode.Normal) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CommunityCardMark(true)
                    Text("谁是卧底", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                    Text(summary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    card.reason?.takeIf(String::isNotBlank)?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            } else Text("谁是卧底 · $summary", style = if (mode == CommunityCardMode.Plain)
                MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelLarge)
        }
        CommunityChatCard.SettlementUnavailable -> Text("谁是卧底 · 结算不可用", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CommunityCardMark(settlement: Boolean) {
    val ink = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(27.dp)) {
        val t = size.minDimension
        val path = Path().apply {
            moveTo(t*.50f,t*.03f); lineTo(t*.93f,t*.29f); lineTo(t*.86f,t*.75f)
            lineTo(t*.50f,t*.98f); lineTo(t*.14f,t*.75f); lineTo(t*.07f,t*.29f); close()
        }
        drawPath(path, ink, alpha = .23f)
        if (settlement) {
            drawLine(ink, Offset(t*.27f,t*.50f), Offset(t*.44f,t*.65f), strokeWidth=t*.082f)
            drawLine(ink, Offset(t*.44f,t*.65f), Offset(t*.72f,t*.32f), strokeWidth=t*.082f)
        } else {
            drawCircle(ink, t*.13f, Offset(t*.50f,t*.36f))
            drawLine(ink, Offset(t*.29f,t*.68f), Offset(t*.71f,t*.68f), strokeWidth=t*.095f)
        }
    }
}

internal interface IdentityCardReadApi {
    @GET("api/identity-cards/share/{id}")
    suspend fun read(@ApiPath("id") id: String): Response<JsonObject>
}

internal sealed interface IdentityCardUi {
    data object Loading : IdentityCardUi
    data object Unavailable : IdentityCardUi
    data class Visible(val item: IdentityItemDto, val profile: IdentityProfileDto, val fields: List<String>, val details: List<String>) : IdentityCardUi
}

@HiltViewModel
internal class CommunityCardViewerViewModel @Inject constructor(
    retrofit: Retrofit,
    private val tokens: TokenManager,
) : ViewModel() {
    private val api = retrofit.create(IdentityCardReadApi::class.java)
    private val mutable = MutableStateFlow<IdentityCardUi?>(null)
    val state = mutable.asStateFlow()
    private var job: Job? = null

    init {
        viewModelScope.launch { tokens.chatSessionGeneration.drop(1).collect { close() } }
    }

    fun open(id: String) {
        if (!uuidOnly.matches(id)) return
        val generation = tokens.chatSessionGeneration.value
        job?.cancel()
        mutable.value = IdentityCardUi.Loading
        job = viewModelScope.launch {
            val result = try {
                val data = api.read(id).takeIf { it.isSuccessful }?.body()
                val profileRaw = data?.get("profile") as? JsonObject
                val code = data?.text("background_code")?.takeIf { it in identityArtCodes }
                val fieldSet = (data?.get("fields") as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.contentOrNull }.orEmpty()
                val fields = normalizedIdentityFields(fieldSet)
                val profile = profileRaw?.let { Json { ignoreUnknownKeys = true }.decodeFromJsonElement(IdentityProfileDto.serializer(), it) }
                if (data?.text("id") != id || profile == null || profile.name.isBlank() || code == null) IdentityCardUi.Unavailable
                else IdentityCardUi.Visible(
                    IdentityItemDto(code = code, name = data?.text("name")?.take(60) ?: "社区身份卡", tier = data?.text("tier") ?: ""),
                    profile, fields, buildList {
                        if ("username" in fields) profile.username?.take(64)?.let { add("@$it") }
                        if ("level" in fields) profile.level?.takeIf { it >= 0 }?.let { add("等级 $it") }
                        if ("joined" in fields) profile.joinedOn?.take(24)?.let { add("加入社区：$it") }
                        if ("title" in fields) profile.title?.take(64)?.let { add("称号：$it") }
                        if ("medal" in fields) profile.medal?.name?.take(64)?.let { add("勋章：$it") }
                    })
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { IdentityCardUi.Unavailable }
            if (tokens.chatSessionGeneration.value == generation) mutable.value = result
        }
    }

    fun close() { job?.cancel(); job = null; mutable.value = null }
}

@Composable
internal fun CommunityCardViewer(viewModel: CommunityCardViewerViewModel, mode: CommunityCardMode) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val card = state ?: return
    LiquidDialog(onDismissRequest = viewModel::close) {
        Text("社区身份卡", style = MaterialTheme.typography.titleLarge)
        when (card) {
            IdentityCardUi.Loading -> Text("正在读取公开资料…")
            IdentityCardUi.Unavailable -> Text("这张身份卡不可用。它可能已被撤回、功能尚未开启，或你没有查看权限。")
            is IdentityCardUi.Visible -> GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (mode != CommunityCardMode.Plain) {
                        IdentityPreview(card.item, card.profile, card.fields)
                    } else {
                        Text(card.profile.name, style = MaterialTheme.typography.titleMedium)
                        Text(card.item.name, color = MaterialTheme.colorScheme.primary)
                        card.details.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
        LiquidDialogButton("关闭", true, viewModel::close)
    }
}

@Composable
internal fun CommunityChatCardModeSetting() {
    val context = LocalContext.current.applicationContext
    val mode by CommunityCardPreferences.mode.collectAsState()
    LaunchedEffect(context) { CommunityCardPreferences.load(context) }
    GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("聊天卡片显示", style = MaterialTheme.typography.titleSmall)
            Text("仅本设备：适用于社区身份卡和卧底结算。", style = MaterialTheme.typography.bodySmall)
            GlassTabs(tabs = CommunityCardMode.entries.map { it.label }, selectedIndex = mode.ordinal,
                onSelect = { CommunityCardMode.entries.getOrNull(it)?.let { chosen ->
                    CommunityCardPreferences.update(context, chosen)
                } })
        }
    }
}
