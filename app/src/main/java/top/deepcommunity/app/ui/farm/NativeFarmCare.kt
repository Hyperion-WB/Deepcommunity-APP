package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.FarmSnapshot
import java.util.UUID

@Serializable data class NativeCareBoard(val contacts: List<NativeCareContact> = emptyList(),
    val outgoing: List<NativeCareGrant> = emptyList(), val incoming: List<NativeCareGrant> = emptyList())
@Serializable data class NativeCareContact(val id: String, val name: String)
@Serializable data class NativeCareGrant(val id: String, val name: String, val actions: List<String>,
    @SerialName("expires_at") val expiresAt: Long)
@Serializable data class NativeCareGrantBody(val helper: String, val days: Int, val actions: List<String>)
@Serializable data class NativeCareWorkBody(val action: String)
private data class CareConfirm(val title: String, val detail: String, val action: suspend FarmApi.() -> Response<FarmSnapshot>)

private val careLabels = linkedMapOf("water" to "代浇水", "harvest" to "代收作物", "fruit" to "代采果实")
internal fun validFarmUuid(id: String) = id.length == 36 && runCatching { UUID.fromString(id).toString().equals(id, true) }.getOrDefault(false)

internal fun NativeCareBoard.grantRequest(id: String, days: Int, actions: Set<String>, now: Long): NativeCareGrantBody? {
    if (!validFarmUuid(id) || days !in 1..7 || actions.any { it !in careLabels }) return null
    val valid = outgoing.filter { it.expiresAt > now }.distinctBy(NativeCareGrant::id)
    val exists = valid.any { it.id == id }
    if (actions.isEmpty() && !exists) return null
    if (actions.isNotEmpty() && (contacts.none { it.id == id } || (!exists && valid.size >= 5))) return null
    return NativeCareGrantBody(id, days, careLabels.keys.filter { it in actions })
}
internal fun NativeCareBoard.workRequest(id: String, action: String, now: Long): NativeCareWorkBody? =
    if (validFarmUuid(id) && action in careLabels && incoming.any { it.id == id && it.expiresAt > now && action in it.actions })
        NativeCareWorkBody(action) else null

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun FarmCare(farm: FarmSnapshot, api: FarmApi, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit, initialOwner: String? = null) {
    var pane by rememberSaveable(initialOwner) { mutableIntStateOf(if (initialOwner == null) 0 else 1) }
    var data by remember { mutableStateOf<NativeCareBoard?>(null) }
    var pending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<NativeCareContact?>(null) }
    var days by rememberSaveable { mutableIntStateOf(3) }
    var chosen by remember { mutableStateOf(setOf<String>()) }
    var dialog by remember { mutableStateOf<CareConfirm?>(null) }
    val now = rememberFarmClock(farm, true)
    LaunchedEffect(refresh, farm.receivedAtNanos) {
        pending = true
        error = null
        try { data = farmBody(api.careBoard()) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = farmFeedback(e) }
        finally { pending = false }
    }
    val board = data
    val enabled = !busy && !pending && error == null
    val wave = rememberContentWave(true, board != null, key = pane)
    fun select(contact: NativeCareContact) {
        days = 3
        chosen = board?.outgoing?.firstOrNull { it.id == contact.id }?.actions?.filter { it in careLabels }?.toSet().orEmpty()
        editing = contact
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 565.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FarmGameTabs(listOf("我委托的", "我受托的"), pane, { pane = it })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (pane == 0) "仅限已关注的菜园好友，最多同时授权 5 位。" else "只办好友授权的操作，收成进入园主仓库。",
                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            QuietActivityDots(pending)
            GlyphTextButton({ refresh++ }, enabled = !pending && !busy) { FarmActionLabel(FarmGlyph.Refresh, "刷新") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (board != null) key(pane) {
            FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (pane == 0) {
                    val outgoing = board.outgoing.filter { it.expiresAt > now }.distinctBy(NativeCareGrant::id)
                    val contacts = board.contacts.filterNot { c -> outgoing.any { it.id == c.id } }.distinctBy(NativeCareContact::id)
                    if (outgoing.isEmpty() && contacts.isEmpty()) item("empty") { Text("暂无可选好友。请先关注已开通菜园的用户。") }
                    items(outgoing, key = { "grant:${it.id}" }) { grant -> FarmGlassCard(Modifier.contentWave(wave, 0)) {
                        Text(grant.name, style = MaterialTheme.typography.titleMedium)
                        Text(grant.actions.mapNotNull(careLabels::get).joinToString("、") + " · ${farmClock(grant.expiresAt)} 到期")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            board.contacts.firstOrNull { it.id == grant.id }?.let { c ->
                                GlyphTextButton({ select(c) }, enabled = enabled) { Text("修改") }
                            }
                            GlyphTextButton({
                                val req = board.grantRequest(grant.id, 1, emptySet(), now)
                                if (req != null) dialog = CareConfirm("撤销对${grant.name}的委托？", "撤销后对方不再有这份照料权限。") { careGrant(req) }
                            }, enabled = enabled) { Text("撤销") }
                        }
                    } }
                    items(contacts, key = { "contact:${it.id}" }) { c -> FarmGlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.name, Modifier.weight(1f))
                            GlyphFilledTonalButton({ select(c) }, enabled = enabled && outgoing.size < 5) { FarmActionLabel(FarmGlyph.Care, "委托照料") }
                        }
                    } }
                } else {
                    val incoming = board.incoming.filter { it.expiresAt > now }.distinctBy(NativeCareGrant::id)
                        .sortedByDescending { it.id == initialOwner }
                    if (incoming.isEmpty()) item("empty") { Text("还没有好友委托你照料。") }
                    items(incoming, key = { "incoming:${it.id}" }) { grant -> FarmGlassCard(Modifier.contentWave(wave, 0)) {
                        Text(grant.name, style = MaterialTheme.typography.titleMedium)
                        Text("${farmClock(grant.expiresAt)} 到期")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            careLabels.filterKeys { it in grant.actions }.forEach { (action, label) ->
                                GlyphFilledTonalButton({
                                    if (board.workRequest(grant.id, action, now) != null) {
                                        dialog = CareConfirm("替${grant.name}$label？", "处理当前符合条件的地块或果树，收益归园主。") {
                                            careWork(grant.id, NativeCareWorkBody(action))
                                        }
                                    }
                                }, enabled = enabled) { Text(label) }
                            }
                        }
                    } }
                }
            }
        }
    }
    editing?.let { c ->
        val request = board?.grantRequest(c.id, days, chosen, now)
        GlassAlertDialog(onDismissRequest = { editing = null }, title = { Text("委托 ${c.name}") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("保存时重新计时，请只选需要授予的权限。")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    (1..7).forEach { day -> FilterChip(days == day, { days = day }, label = { Text("$day 天") }) }
                }
                careLabels.forEach { (key, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f))
                        GlassSwitch(key in chosen, { chosen = if (it) chosen + key else chosen - key })
                    }
                }
            } }, confirmButton = { GlyphButton({
                editing = null
                if (enabled && request != null && request.actions.isNotEmpty()) submit { careGrant(request) }
            }, enabled = enabled && request?.actions?.isNotEmpty() == true) { Text("保存授权") } },
            dismissButton = { LiquidDialogButton("取消", false, { editing = null }) }, emphasis = ModalGlassEmphasis.Reading)
    }
    dialog?.let { request -> FarmConfirmation(request.title, request.detail, { dialog = null }, {
        dialog = null
        if (enabled) submit(request.action)
    }) }
}
