package top.deepcommunity.app.ui.expedition

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.*
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.GlyphOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassContextAction
import top.deepcommunity.app.core.designsystem.component.GlassContextMenu

@Composable
fun ExpeditionWeekly(
    vm: ExpeditionViewModel, ui: ExpeditionUiState, isText: Boolean,
    onBackOverrideChanged: ((() -> Unit)?) -> Unit = {},
) {
    val profile = ui.profile ?: return
    val week = profile.weekly
    val saved = profile.runFor(true)?.takeIf { it.weekKey == week.key }
    var groupId by rememberSaveable(week.key) { mutableStateOf<String?>(null) }
    var raceOpen by rememberSaveable(week.key) { mutableStateOf(false) }
    var replacedRunId by rememberSaveable(week.key) { mutableStateOf<String?>(null) }
    var replayId by rememberSaveable(week.key) { mutableStateOf<String?>(null) }
    var replayName by rememberSaveable(week.key) { mutableStateOf("") }
    var rankTick by rememberSaveable(week.key) { mutableIntStateOf(0) }
    var showDeck by rememberSaveable(week.key) { mutableStateOf(false) }
    val catalog = remember(profile.cards) { profile.cards.associateBy { it.id } }
    val ranks = ui.leaderboard?.takeIf { it.weekKey == week.key && it.groupId == groupId }

    // A completed run changes the revision, making the newly earned rank visible on return.
    LaunchedEffect(week.key, groupId, saved?.takeIf { it.state.status == "won" }?.revision, rankTick) {
        vm.loadLeaderboard(groupId)
    }

    if (raceOpen && saved != null && saved.id != replacedRunId) {
        val exit = { raceOpen = false }
        ExpeditionGameRegisterBack("weekly:${saved.id}", onBackOverrideChanged, exit)
        ExpeditionGameBattle(
            run = saved, stage = week.stage, cards = profile.cards, isText = isText,
            busy = ui.busy, onExit = exit,
            onMove = { vm.move(saved, it) },
            onRetry = if (saved.state.status == "lost") ({ vm.start(week.stageId, weekly = true) }) else null
        )
        return
    }

    val activeReplay = replayId
    if (activeReplay != null) {
        val replayVisible = ranks?.entries?.any { it.replayId == activeReplay } == true
        LaunchedEffect(activeReplay, groupId, replayVisible) {
            if (replayVisible) vm.loadReplay(activeReplay, groupId)
        }
        val close = { replayId = null; vm.closeReplay() }
        ExpeditionGameRegisterBack("replay:$activeReplay", onBackOverrideChanged, close)
        BackHandler(onBack = close)
        val replay = ui.replay
        FeatheredLazyColumn(
            modifier = Modifier.fillMaxSize(), contentPadding = expeditionContentPadding,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "replay-intro") {
                ExpeditionGamePanel {
                    ExpeditionGameHeading("本周排行 · 对局回放", replayName.ifBlank { "榜单回放" })
                    when {
                        ui.leaderboardLoading || ui.replayLoading -> CircularProgressIndicator(Modifier.size(22.dp))
                        !replayVisible -> Text("该回放暂不可查看，请返回并刷新排行。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ui.replayError != null -> {
                            Text(ui.replayError.orEmpty(), color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = { vm.loadReplay(activeReplay, groupId) }) { Text("重试") }
                        }
                        replay != null -> Text("${replay.score} 分 · ${replay.turns} 回合")
                    }
                    TextButton(onClick = close) { Text("返回榜单") }
                }
            }
            if (replayVisible && !ui.replayLoading && ui.replayError == null && replay != null) {
                item(key = "replay-deck") {
                    ExpeditionGamePanel {
                        Text("借用牌序", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(replay.deck.mapIndexed { i, id -> "${i + 1} · ${catalog[id]?.name ?: id}" }.joinToString("   "),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
                items(replay.moves.size, key = { "replay-turn:$it" }) { index ->
                    ExpeditionGamePanel {
                        Text("第 ${index + 1} 回合", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val order = replay.moves[index]
                        if (order.isEmpty() || isText) Text(
                            if (order.isEmpty()) "跳过"
                            else order.joinToString(" → ") { catalog[it]?.name ?: it },
                            style = MaterialTheme.typography.bodyMedium
                        ) else order.forEachIndexed { i, id ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                ExpeditionPicture("expedition/cards/$id.webp", null, Modifier.size(40.dp))
                                Text("${i + 1} · ${catalog[id]?.name ?: id}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    FeatheredLazyColumn(
        modifier = Modifier.fillMaxSize(), contentPadding = expeditionContentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "weekly-intro") {
            ExpeditionGamePanel {
                ExpeditionGameHeading(
                    "每周同题 · ${week.stage.chapter}", week.stage.name,
                    "所有玩家用同一副借用牌。排行榜取本周最高成绩，不发金币。"
                )
                Text(week.stage.description, style = MaterialTheme.typography.bodyMedium)
                Text("${expeditionGameTime(week.endsAt)} 截止（北京时间）", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium)
                ExpeditionGameGoals(week.stage.goals)
                val playing = saved?.state?.status == "playing"
                DeepButton(
                    if (playing) "继续本周挑战 · 第 ${saved?.state?.turn ?: 1} 回合" else "使用借用牌组挑战",
                    onClick = {
                        raceOpen = true
                        replacedRunId = if (playing) null else saved?.id
                        if (!playing) vm.start(week.stageId, weekly = true)
                    },
                    isLoading = ui.busy, enabled = !ui.busy
                )
                TextButton(onClick = { showDeck = !showDeck }) {
                    Text(if (showDeck) "收起借用牌组" else "查看借用牌组 · ${week.deck.size} 张")
                }
            }
        }
        if (showDeck) items(week.deck.distinct().mapNotNull(catalog::get), key = { "weekly-card:${it.id}" }) {
            ExpeditionGameCard(it, isText, mark = "借用")
        }
        item(key = "leaderboard") {
            ExpeditionGamePanel {
                ExpeditionGameHeading("积分优先 · 同分比较回合数", "本周排行", "前三名可查看回放，最多显示前 50 名。")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                ) {
                    var menu by remember { mutableStateOf(false) }
                    Box(Modifier.weight(1f)) {
                        OutlinedButton(onClick = { menu = true }) {
                            Text(ui.groups.firstOrNull { it.id == groupId }?.name ?: "全站排行", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        GlassContextMenu(expanded = menu, onDismissRequest = { menu = false }, title = "排行范围") {
                            GlassContextAction("全站排行", icon = { Icon(Icons.Outlined.Public, null) }, onClick = { menu = false; groupId = null })
                            ui.groups.forEach { group ->
                                GlassContextAction(group.name, icon = { Icon(Icons.Outlined.Groups, null) }, onClick = { menu = false; groupId = group.id })
                            }
                        }
                    }
                    TextButton(enabled = !ui.leaderboardLoading, onClick = { rankTick++ }) { Text("刷新") }
                }
                ui.groupsError?.let { Text("$it；全站排行仍可查看。", style = MaterialTheme.typography.bodySmall) }
                when {
                    ui.leaderboardLoading -> CircularProgressIndicator(Modifier.size(22.dp))
                    ui.leaderboardError != null -> Text(ui.leaderboardError.orEmpty(), color = MaterialTheme.colorScheme.error)
                    ranks != null && ranks.entries.isEmpty() -> Text("本周还没有成绩。", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (!ui.leaderboardLoading && ui.leaderboardError == null) {
            items(ranks?.entries.orEmpty(), key = { "rank:${it.userId}" }) { entry ->
                val palette = MaterialTheme.colorScheme
                Surface(
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                    color = palette.surfaceContainerLow, border = BorderStroke(1.dp, palette.outlineVariant)
                ) {
                    Row(
                        Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(entry.rank.toString().padStart(2, '0'), fontWeight = FontWeight.Bold, color = palette.primary)
                        Column(Modifier.weight(1f)) {
                            Text(if (entry.userId == ui.ownerId) "${entry.name}（我）" else entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${entry.score} 分 · ${entry.turns} 回合", style = MaterialTheme.typography.labelSmall)
                        }
                        entry.replayId?.let { id ->
                            TextButton(onClick = { replayId = id; replayName = entry.name }) { Text("回放") }
                        }
                    }
                }
            }
        }
    }
}
