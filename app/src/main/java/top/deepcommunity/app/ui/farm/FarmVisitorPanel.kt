package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.api.FarmApi

private val journalGuests = listOf("山谷厨师", "邮差小麦", "白鹭先生", "巡游商人")
private val journalStamps = listOf("厨房来信", "车轮邮戳", "河湾羽印", "黄铜罗盘")

@Composable
internal fun FarmVisitorPanel(api: FarmApi, owner: String?, currentOwner: () -> String?) = key(owner) {
    var journal by remember { mutableStateOf<FarmJournal?>(null) }
    var adventures by remember { mutableStateOf<FarmVisitorAdventures?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    fun ownsSession() = owner != null && currentOwner() == owner
    suspend fun readCloud() {
        if (!ownsSession()) return
        val fresh = farmBody(api.visitorJournal())
        if (!ownsSession()) return
        journal = fresh
        val more = farmBody(api.visitorAdventures())
        if (ownsSession()) adventures = more
    }
    LaunchedEffect(revision) {
        if (!ownsSession()) return@LaunchedEffect
        busy = true; error = null
        try { readCloud() }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { if (ownsSession()) error = farmFeedback(e) }
        finally { busy = false }
    }
    fun change(op: suspend () -> Unit) {
        if (busy || error != null || !ownsSession()) return
        busy = true
        scope.launch {
            try {
                if (!ownsSession()) return@launch
                op()
                if (ownsSession()) readCloud()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (ownsSession()) error = "互动结果尚未确认，请核对云端手记；不会自动重发。"
            } finally { busy = false }
        }
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 550.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        GlassTabs(listOf("今日来客", "纪念图鉴", "故事回顾"), tab, { tab = it })
        error?.let { FarmGlassCard {
            Text(it, color = MaterialTheme.colorScheme.error)
            GlyphTextButton({ revision++ }, enabled = !busy) { Text("核对云端记录") }
        } }
        val current = journal
        val stories = adventures
        if (current == null) { if (error == null) QuietActivityDots(true); return@Column }
        val actionReady = !busy && error == null && ownsSession()
        FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tab == 0) {
                item("ordinary") { FarmGlassCard {
                    Text("今日来客 · ${journalGuests.getOrNull(current.guest) ?: "农场访客"}", style = MaterialTheme.typography.titleMedium)
                    Text(if (current.paused) "来访暂停" else when (current.outcome) {
                        "collect" -> "已收下纪念章"; "dismiss" -> "今日已谢客"; else -> "有新来客"
                    })
                    if (!current.paused && current.outcome == null) {
                        GlyphFilledTonalButton({ change {
                            val updated = farmBody(api.visitorVisit(FarmVisitorRequest(current.day,"collect")))
                            if (ownsSession()) journal = updated
                        } }, enabled = actionReady) { Text("收下 ${journalStamps.getOrNull(current.guest) ?: "纪念章"}") }
                        GlyphTextButton({ change {
                            val updated = farmBody(api.visitorVisit(FarmVisitorRequest(current.day,"dismiss")))
                            if (ownsSession()) journal = updated
                        } }, enabled = actionReady) { Text("今日谢客") }
                    }
                    GlyphTextButton({ change {
                        val updated = farmBody(api.visitorPreference(FarmVisitorPreference(!current.paused,current.revision)))
                        if (ownsSession()) journal = updated
                    } }, enabled = actionReady) { Text(if (current.paused) "恢复来访" else "暂停来访") }
                } }
                if (stories != null) {
                    val canChange = actionReady && !current.paused && current.outcome != "dismiss" &&
                        !stories.paused && !stories.dismissed && stories.day == current.day
                    items(stories.offers.entries.filter { it.key in setOf("regular","rare") },
                        key = { "quest:" + it.key }) { (lane, offer) ->
                        FarmGlassCard {
                            Text("${if (lane=="rare") "稀有" else "普通"}来客 · ${offer.guest}", style = MaterialTheme.typography.labelMedium)
                            Text(offer.title, style = MaterialTheme.typography.titleSmall)
                            Text(if (offer.state=="done") offer.ending.orEmpty() else offer.intro)
                            if (offer.state=="done") Text("已收藏 · ${offer.stamp}")
                            else {
                                Text("委托：${offer.task}", style = MaterialTheme.typography.bodySmall)
                                when (offer.state) {
                                    "offered" -> offer.options.take(2).forEachIndexed { i, option ->
                                        GlyphFilledTonalButton({ change {
                                            val updated=farmBody(api.visitorAdventure(FarmAdventureRequest(stories.day,lane,"accept",i)))
                                            if (ownsSession()) adventures = updated
                                        } }, enabled=canChange) { Text("$option · 接单") }
                                    }
                                    "ready" -> GlyphFilledTonalButton({ change {
                                        val updated=farmBody(api.visitorAdventure(FarmAdventureRequest(stories.day,lane,"finish")))
                                        if (ownsSession()) adventures = updated
                                    } }, enabled = canChange) { Text("完成委托 · 收录结局") }
                                    "active" -> {
                                        Text("进行中：请按委托到对应农场地点完成真实操作。")
                                        GlyphTextButton({ revision++ }, enabled = !busy) { Text("核对进度") }
                                    }
                                }
                            }
                        }
                    }
                    item("rare") { FarmGlassCard {
                        Text("稀有访客 · ${stories.rareGuest}", style = MaterialTheme.typography.titleSmall)
                        stories.rareDay?.let { Text("预计 ${farmVisitorDay(it)} 到访；先完成 ${stories.priorDays}/2 天普通委托。") }
                    } }
                }
            } else if (tab == 1) {
                item("ordinary-stamps") { FarmGlassCard {
                    Text("原有来访纪念章 · ${current.stamps.size}/4", style = MaterialTheme.typography.titleMedium)
                    journalStamps.forEach { Text("$it · ${if (it in current.stamps) "已收藏" else "未解锁"}") }
                } }
                val gallery = stories?.gallery.orEmpty()
                items(gallery.distinctBy { it.stamp }, key = { "stamp:" + it.stamp }) { entry ->
                    FarmGlassCard {
                        Text(entry.stamp, style=MaterialTheme.typography.titleSmall)
                        Text("${entry.guest} · ${if (entry.rare) "稀有" else "常驻"} · ${if (entry.owned) "已收藏" else "待相遇"}")
                        Text("${entry.relation.orEmpty()} · ${entry.visits} 次相遇", style=MaterialTheme.typography.bodySmall)
                        if (entry.owned) Text(entry.note, style=MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                val history=stories?.recent.orEmpty()
                if (history.isEmpty()) item("empty") { Text("完成委托之后，这里会保留你的故事。") }
                items(history.distinctBy { it.day to it.title }, key = { "story:${it.day}:${it.title}" }) { h ->
                    FarmGlassCard { Text(h.title, style=MaterialTheme.typography.titleSmall); Text(farmVisitorDay(h.day)); Text(h.ending) }
                }
            }
            item("note") { Text("访客仅收录剧情与纪念章，不发放额外金币，记录仅自己可见。", style=MaterialTheme.typography.bodySmall) }
        }
    }
}
