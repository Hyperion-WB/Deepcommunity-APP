package top.deepcommunity.app.ui.expedition

import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton

@Composable
internal fun ExpeditionRaid(
    profile: ExpeditionProfile, isText: Boolean, active: Boolean,
    vm: ExpeditionRaidViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(vm, lifecycle, active, ui.generation) {
        if (active) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                vm.refresh()
                delay(30_000)
            }
        }
    }
    val snapshot = ui.snapshot
    val cycle = snapshot?.cycle
    val run = snapshot?.today?.run
    val board = run?.state
    val duel = board?.duel
    val playing = cycle?.status == "active" && board?.status == "playing" && duel != null
    val ready = !ui.busy && !ui.loading && ui.pending == null
    val catalog = remember(profile.cards) { profile.cards.associateBy { it.id } }
    var picks by remember(ui.generation, run?.id, run?.revision) { mutableStateOf(emptyList<String>()) }
    var itemId by rememberSaveable(ui.generation, run?.id, run?.revision) { mutableStateOf<String?>(null) }
    var itemsOpen by rememberSaveable(ui.generation, run?.id) { mutableStateOf(false) }
    var pass by rememberSaveable(ui.generation, run?.id, run?.revision) { mutableStateOf(false) }
    val chosen = duel?.takeIf { it.itemUsed == null }?.items?.firstOrNull { it.id == itemId }
    val selected = board?.let { validateExpeditionTurn(it, picks, catalog) }
    FeatheredLazyColumn(Modifier.fillMaxSize(), contentPadding = expeditionContentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "raid-summary") {
            ExpeditionGamePanel {
                ExpeditionGameHeading("菜园远征 · 全服共同讨伐", snapshot?.stage?.name ?: "全服首领",
                    "每天免费挑战一次，所有人的有效伤害共同削减首领生命。本期贡献越高，结算金币越多。")
                if (snapshot != null && cycle != null) {
                    if (!isText) ExpeditionPicture("expedition/bosses/root-colossus.webp", null,
                        Modifier.fillMaxWidth().height(130.dp))
                    Text(if (cycle.status == "defeated") "首领已击败" else "全服首领生命",
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${cycle.hp} / ${cycle.maxHp}", style = MaterialTheme.typography.titleLarge)
                    LinearProgressIndicator(
                        progress = { (cycle.hp.toFloat() / cycle.maxHp.coerceAtLeast(1L)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                    )
                    Text("${expeditionGameTime(cycle.endsAt)} 结算（北京时间）", style = MaterialTheme.typography.bodySmall)
                    Text("本期贡献 ${snapshot.myDamage} · 预计 ${snapshot.projectedReward} 金币",
                        style = MaterialTheme.typography.bodyMedium)
                    snapshot.coins?.takeIf { snapshot.eligible }?.let {
                        Text("菜园余额 $it 金币", style = MaterialTheme.typography.bodySmall)
                    }
                    snapshot.lastReward?.let {
                        Text("最近到账 · ${it.damage} 伤害 · ${it.coins} 金币",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    when {
                        !snapshot.eligible -> Text("先开通自己的菜园，再来参加挑战。")
                        cycle.status == "defeated" -> Text("本期讨伐结束，金币按本期有效伤害结算。")
                        run != null -> Text("今日已开战 · 已计入 ${run.damage} 伤害")
                        snapshot.today.canStart && ui.pending == null -> DeepButton(
                            "免费挑战 · 借用牌组", onClick = { vm.start(snapshot) }, enabled = ready,
                        )
                        !snapshot.today.canStart -> Text("今天已用完挑战机会，明天可再来。")
                    }
                } else if (ui.loading || ui.error == null) {
                    Text("正在读取首领状态…", style = MaterialTheme.typography.bodyMedium)
                }
                ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                if (ui.pending != null && snapshot != null && !ui.busy) {
                    Text("上次操作尚未确认。重试会使用同一个请求编号，不会再消耗一次机会。",
                        style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { vm.retry(snapshot) }, enabled = !ui.loading) { Text("重试原操作") }
                }
                TextButton(onClick = { vm.refresh(force = true) }, enabled = !ui.busy && !ui.loading) {
                    Text(if (ui.loading && snapshot != null) "同步中…" else "刷新")
                }
            }
        }
        if (run != null && board != null && duel != null && snapshot != null) {
            item(key = "raid-turn") {
                ExpeditionGamePanel {
                    ExpeditionGameHeading("今日对局 · ${run.damage} 已入账",
                        if (playing) "第 ${board.turn} / ${board.maxTurns} 回合" else "今日挑战结束")
                    Text("我的生命 ${duel.hp} / ${duel.maxHp}", style = MaterialTheme.typography.bodyMedium)
                    if (playing) {
                        val intent = duel.intent
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                Text("首领先亮牌 · ${intent.name}", fontWeight = FontWeight.Bold)
                                Text("攻击 ${intent.attack} · 护盾 ${intent.shield}")
                            }
                        }
                        val totals = raidEffects(picks, catalog)
                        val attack = totals["growth"] ?: 0
                        val pierce = (totals["tide"] ?: 0) + (chosen?.pierce ?: 0)
                        val healed = ((totals["pantry"] ?: 0) + (chosen?.heal ?: 0)).coerceIn(0, (duel.maxHp - duel.hp).coerceAtLeast(0))
                        val block = ((totals["guard"] ?: 0) + (chosen?.guard ?: 0)).coerceIn(0, intent.attack.coerceAtLeast(0))
                        if (picks.isNotEmpty() || chosen != null) {
                            val damage = ((attack - intent.shield).coerceAtLeast(0) + pierce).coerceAtLeast(0)
                            Text("预演 · 伤害 $damage · 格挡 $block · 治疗 $healed",
                                style = MaterialTheme.typography.bodySmall)
                            Text("实际计入以服务器结算为准。", style = MaterialTheme.typography.bodySmall)
                        } else Text("攻击受护盾影响；穿透无视护盾，格挡可抵消反击。",
                            style = MaterialTheme.typography.bodySmall)
                        if (duel.itemUsed != null) {
                            val name = duel.items.firstOrNull { it.id == duel.itemUsed }?.name ?: "战术道具"
                            Text("本局已使用 · $name", style = MaterialTheme.typography.bodySmall)
                        } else if (duel.items.isNotEmpty()) {
                            TextButton(onClick = { itemsOpen = !itemsOpen }, enabled = ready) {
                                Text(if (itemsOpen) "收起道具" else chosen?.let { "已选 ${it.name} · 更换" } ?: "战术道具 · 每局免费 1 次")
                            }
                            if (itemsOpen) duel.items.forEach { item ->
                                FilterChip(
                                    modifier = Modifier.fillMaxWidth(), selected = chosen?.id == item.id, enabled = ready,
                                    onClick = { itemId = if (chosen?.id == item.id) null else item.id; itemsOpen = false },
                                    label = { Column(Modifier.padding(vertical = 5.dp)) {
                                        Text(item.name, fontWeight = FontWeight.SemiBold)
                                        Text(item.description, style = MaterialTheme.typography.bodySmall)
                                    } },
                                )
                            }
                        }
                    }
                    duel.last?.let {
                        Text("上回合 · 首领打出「${it.move}」", style = MaterialTheme.typography.titleSmall)
                        Text("出牌伤害 ${it.damage} · 首领挡下 ${it.enemyBlocked} · 我方挡下 ${it.blocked} · 受伤 ${it.taken} · 恢复 ${it.healed}",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (playing) {
                item(key = "raid-hand-title") {
                    ExpeditionGameHeading("借用手牌 · 行动力 ${selected?.energy ?: board.energy}", "选择出牌顺序",
                        "每回合最多两张；第二张满足条件时触发连锁。")
                }
                items(board.hand.distinct().mapNotNull(catalog::get), key = { "raid-card:${it.id}" }) { card ->
                    val index = picks.indexOf(card.id)
                    val proposed = if (index >= 0) picks.filterNot { it == card.id } else picks + card.id
                    val valid = validateExpeditionTurn(board, proposed, catalog) != null
                    ExpeditionGameCard(card, isText, if (index >= 0) "第 ${index + 1} 张" else null,
                        selectable = true, enabled = ready && (index >= 0 || valid), duel = true,
                        onClick = { picks = if (valid) proposed else emptyList() })
                }
                item(key = "raid-confirm") {
                    DeepButton(
                        when {
                            chosen != null -> "结算回合 · 使用${chosen.name}"
                            picks.isEmpty() -> "跳过本回合"
                            else -> "确认出牌 · ${picks.size} 张"
                        },
                        onClick = {
                            if (picks.isEmpty() && chosen == null) pass = true
                            else vm.move(snapshot, picks, chosen?.id)
                        },
                        modifier = Modifier.fillMaxWidth(), enabled = ready && selected != null, isLoading = ui.busy,
                    )
                }
            }
        }
    }
    if (pass && playing && snapshot != null) GlassAlertDialog(
        onDismissRequest = { pass = false }, title = { Text("跳过本回合？") },
        text = { Text("不会出牌，首领仍会结算本回合的攻击。") },
        confirmButton = {
            TextButton(onClick = { pass = false; vm.move(snapshot, emptyList(), null) }, enabled = ready) { Text("确认跳过") }
        },
        dismissButton = { TextButton(onClick = { pass = false }) { Text("取消") } },
    )
}

private fun raidEffects(picks: List<String>, cards: Map<String, ExpeditionCard>): Map<String, Int> {
    val totals = mutableMapOf<String, Int>()
    var previous: String? = null
    for (id in picks) {
        val card = cards[id] ?: continue
        card.effects.forEach { (effect, amount) -> totals.merge(effect, amount, Int::plus) }
        card.combo?.takeIf { it.after == previous }?.effects?.forEach { (effect, amount) ->
            totals.merge(effect, amount, Int::plus)
        }
        previous = card.family
    }
    return totals
}
