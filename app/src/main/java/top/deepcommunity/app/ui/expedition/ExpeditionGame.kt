package top.deepcommunity.app.ui.expedition

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val resourceLabels = linkedMapOf("growth" to "生长", "tide" to "水势", "pantry" to "补给")
private val familyLabels = mapOf("crop" to "作物", "fish" to "鱼获", "meal" to "料理", "tool" to "农具", "person" to "人物", "special" to "特殊")
private val effectLabels = resourceLabels + mapOf("guard" to "防护", "energy" to "行动力")
private val rarityLabels = mapOf("common" to "普通", "rare" to "稀有", "collector" to "至尊")
internal val expeditionContentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 28.dp)

@Composable
internal fun ExpeditionGamePanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .64f))
    ) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
            content = content
        )
    }
}

@Composable
internal fun ExpeditionGameHeading(kicker: String, title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(kicker, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal fun expeditionGameTime(seconds: Long): String = runCatching {
    SimpleDateFormat("M月d日 HH:mm", Locale.SIMPLIFIED_CHINESE).apply {
        timeZone = TimeZone.getTimeZone("Asia/Shanghai")
    }.format(Date(seconds * 1_000L))
}.getOrDefault("—")

private fun weatherLabel(weather: ExpeditionWeather): String {
    val name = resourceLabels[weather.resource]
    return if (name != null && weather.loss > 0) "${weather.name} · $name −${weather.loss}" else weather.name
}

@Composable
internal fun ExpeditionGameGoals(goals: Map<String, Int>, progress: Map<String, Int>? = null) {
    val visible = resourceLabels.filterKeys { (goals[it] ?: 0) > 0 }
    if (visible.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
        visible.forEach { (id, label) ->
            val target = goals.getValue(id)
            val current = progress?.get(id) ?: 0
            Surface(
                modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                Column(Modifier.padding(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (progress == null) "$target" else "$current / $target", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (progress != null) LinearProgressIndicator(
                        progress = { (current.toFloat() / target).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BossScene(stage: ExpeditionStage, isText: Boolean, clear: Boolean = false) {
    val boss = expeditionBossStories[stage.id] ?: return
    val caption = if (clear) boss.clear else boss.intro
    if (isText) {
        Text(caption, style = MaterialTheme.typography.bodyMedium)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
            ExpeditionPicture(
                "expedition/bosses/${stage.id}.webp", "${stage.name}：${boss.look}",
                Modifier.width(88.dp).aspectRatio(1f)
            )
            Text(caption, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun ExpeditionCampaign(
    vm: ExpeditionViewModel, ui: ExpeditionUiState, deck: List<String>, isText: Boolean,
    onBackOverrideChanged: ((() -> Unit)?) -> Unit = {},
) {
    val profile = ui.profile ?: return
    val stages = profile.stages
    val catalog = remember(profile.cards) { profile.cards.associateBy { it.id } }
    val budget = profile.deckBudget
    val points = budget?.total(deck, catalog)
    val suggestedDeck = remember(profile.cards, profile.collection, profile.cardGrades, profile.gradeBonusPct, budget, profile.starterDeck) {
        expeditionSuggestedDeck(profile)
    }
    val tooLarge = budget != null && points != null && points > budget.expanded
    val needsPermit = budget != null && points != null && points > budget.base && !tooLarge
    if (stages.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("主线关卡暂未开放")
        }
        return
    }
    val active = profile.runFor(false)
    val flags = remember(profile.campaign) { profile.campaign?.stages?.associateBy { it.id }.orEmpty() }
    val cleared = remember(profile.cleared) { profile.cleared.toSet() }
    val isCleared: (String) -> Boolean = { flags[it]?.cleared ?: (it in cleared) }
    val isUnlocked: (String) -> Boolean = { flags[it]?.unlocked == true }
    val next = stages.firstOrNull { isUnlocked(it.id) && !isCleared(it.id) }
    val chapterList = remember(stages) { stages.map { it.chapter }.distinct() }
    val visibleRun = active?.takeIf { it.state.status == "playing" }
    var chapterId by rememberSaveable { mutableStateOf<String?>(null) }
    var pickedId by rememberSaveable { mutableStateOf<String?>(null) }
    var battleStageId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingStage by rememberSaveable { mutableStateOf<String?>(null) }
    var replacedRunId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingQuickStageId by rememberSaveable { mutableStateOf<String?>(null) }
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val chapter = chapterId?.takeIf(chapterList::contains) ?: stages.find { it.id == visibleRun?.stageId }?.chapter ?: next?.chapter ?: chapterList.first()
    val targets = stages.filter { it.chapter == chapter }
    val selected = targets.firstOrNull { it.id == pickedId }
        ?: targets.firstOrNull { it.id == visibleRun?.stageId }
        ?: targets.firstOrNull { isUnlocked(it.id) && !isCleared(it.id) }
        ?: targets.first()

    fun startStage(stageId: String, replace: Boolean, permit: Boolean = false) {
        val currentlyDisplayed = active?.stageId == battleStageId && active?.id != replacedRunId
        if (!currentlyDisplayed) replacedRunId = active?.id
        battleStageId = stageId
        vm.start(stageId, replace = replace, capacityPermit = permit)
    }
    fun startQuickStage(stageId: String, quickDeck: List<String>) {
        if (ui.busy || ui.loading || ui.pendingPermit || ui.pendingPaidItem || visibleRun != null || pendingQuickStageId != null) return
        if (battleStageId != null) {
            pendingQuickStageId = stageId
        } else {
            replacedRunId = active?.id
            battleStageId = stageId
        }
        vm.startQuick(stageId, quickDeck)
    }
    LaunchedEffect(active?.id, ui.busy, pendingQuickStageId) {
        val target = pendingQuickStageId ?: return@LaunchedEffect
        if (active != null && active.stageId == target && active.state.status == "playing") {
            battleStageId = target
            replacedRunId = null
            pendingQuickStageId = null
        } else if (!ui.busy) pendingQuickStageId = null
    }
    val pending = stages.find { it.id == pendingStage }
    if (pending != null) {
        val isReplacement = visibleRun != null
        val permit = budget?.takeIf { needsPermit }
        GlassAlertDialog(
            onDismissRequest = { pendingStage = null },
            title = { Text(if (permit != null) "确认本局扩容？" else "开启另一个关卡？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (permit != null) Text("当前牌组 $points 点，超过 ${permit.base} 点。花费 ${permit.permitCost} 菜园金币后，本局上限提高到 ${permit.expanded} 点；不会永久扩容。")
                    if (isReplacement) Text("将覆盖目前未完成的主线对局。已通关记录和每周挑战不会受到影响。")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !ui.busy && !ui.pendingPermit && !ui.pendingPaidItem && !tooLarge && deck.size == 8 &&
                        (permit == null || profile.coins >= permit.permitCost),
                    onClick = {
                        pendingStage = null
                        startStage(pending.id, isReplacement, permit != null)
                    }
                ) { Text(if (permit != null) "确认花费 ${permit.permitCost} 金币" else "替换并开始") }
            },
            dismissButton = { TextButton(onClick = { pendingStage = null }) { Text("取消") } }
        )
    }

    // The user is not moved into an old run while a new start is still in flight.
    val run = active?.takeIf { (it.stageId == battleStageId || it.stageId == pendingQuickStageId) && it.id != replacedRunId }
    if (run != null) {
        val exit = { pendingQuickStageId = null; battleStageId = null }
        ExpeditionGameRegisterBack("campaign:${run.id}", onBackOverrideChanged, exit)
        val stage = stages.firstOrNull { it.id == run.stageId }
        val continuation = expeditionNextQuickStage(profile, run.stageId)
        val continuationDeck = run.state.deck.takeIf { expeditionFreeDeck(profile, it) } ?: suggestedDeck
        ExpeditionGameBattle(
            run = run, stage = stage, cards = profile.cards,
            isText = isText, busy = ui.busy, onExit = exit,
            onMove = { vm.move(run, it) },
            onDuelMove = { plays, item -> vm.move(run, plays, item.id, item.cost.takeIf { it > 0 }) },
            coins = profile.coins,
            pendingPaidItem = ui.pendingPaidItem,
            retryPaidItem = vm::retryPaidItem,
            onNext = if (run.state.duel != null && run.state.status == "won" && continuation != null &&
                continuationDeck != null && !ui.pendingPermit && !ui.pendingPaidItem) ({
                pickedId = continuation.id
                chapterId = continuation.chapter
                startQuickStage(continuation.id, continuationDeck)
            }) else if (run.state.duel == null && run.state.status == "won" && next != null) ({
                pickedId = next.id
                chapterId = next.chapter
                battleStageId = null
            }) else null,
            quickAssist = run.state.duel != null,
            nextCaption = if (run.state.duel != null && continuation != null && continuationDeck != null) "下一关 · ${continuation.name}" else null,
            onRetry = if (run.state.status == "lost" && stage != null && deck.size == 8 && !tooLarge && !ui.pendingPermit) ({
                if (needsPermit) pendingStage = stage.id else vm.start(stage.id)
            }) else null
        )
        return
    }

    FeatheredLazyColumn(
        modifier = Modifier.fillMaxSize(), state = state, contentPadding = expeditionContentPadding,
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        item(key = "route") {
            ExpeditionGamePanel {
                val completed = stages.count { isCleared(it.id) }
                ExpeditionGameHeading(
                    "远征地图 · $completed / ${stages.size} 已通关",
                    if (visibleRun != null) "接着上次远征" else if (next == null) "主线已通关" else "下一站 · ${next.name}",
                    if (visibleRun != null) "第 ${visibleRun.state.turn} / ${visibleRun.state.maxTurns} 回合 · " +
                        (visibleRun.savedAt?.let { "${expeditionGameTime(it)} 已存档" } ?: "每次结算自动存档")
                    else "每关最多出两张牌，按顺序触发连锁。"
                )
                if (ui.pendingPermit) {
                    Text("上一笔扩容尚未核对，不会再次扣款。", style = MaterialTheme.typography.bodySmall)
                    DeepButton("核对上次扩容", onClick = vm::retryPermit, enabled = !ui.busy && !ui.loading)
                }
                if (ui.pendingPaidItem) {
                    Text("上一笔战术道具尚未核对，不会重复扣金币。", style = MaterialTheme.typography.bodySmall)
                    DeepButton("核对上次用道具", onClick = vm::retryPaidItem, enabled = !ui.busy && !ui.loading)
                }
                if (visibleRun != null) DeepButton("继续主线", onClick = { replacedRunId = null; battleStageId = visibleRun.stageId }, enabled = !ui.busy)
                if (visibleRun == null && next?.duel != null && suggestedDeck != null) {
                    DeepButton("一键组牌并开打", onClick = { startQuickStage(next.id, suggestedDeck) },
                        enabled = !ui.busy && !ui.loading && !ui.pendingPermit && !ui.pendingPaidItem)
                    Text("稳过牌组 · ${budget?.total(suggestedDeck, catalog)} / ${budget?.base} 点 · 不改原牌组",
                        style = MaterialTheme.typography.labelMedium)
                }
                if (visibleRun == null && next != null && selected.id != next.id) DeepButton(
                    "定位下一站", onClick = { chapterId = next.chapter; pickedId = next.id }, isPrimary = false
                )
            }
        }
        item(key = "chapters") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                chapterList.forEachIndexed { i, id ->
                    val locked = stages.none { it.chapter == id && isUnlocked(it.id) }
                    FilterChip(
                        selected = chapter == id,
                        onClick = { chapterId = id; pickedId = null },
                        label = { Text("${i + 1} · $id${if (locked) " · 未解锁" else ""}") }
                    )
                }
            }
        }
        expeditionChapterStories[chapter]?.let { story ->
            item(key = "story:$chapter") {
                ExpeditionGamePanel { ExpeditionGameHeading("章节手记", story.title, story.scene) }
            }
        }

        item(key = "stage-detail") {
            ExpeditionGamePanel {
                ExpeditionGameHeading(
                    "${if (selected.boss) "首领关" else "常规关"} · ${selected.maxTurns} 回合",
                    selected.name, selected.description
                )
                if (selected.boss) BossScene(selected, isText)
                val duel = selected.duel
                if (duel != null) ExpeditionDuelBrief(duel)
                else ExpeditionGameGoals(selected.goals)
                if (duel == null && selected.forecast.isNotEmpty()) {
                    Text("沿途预报", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    selected.forecast.forEachIndexed { i, weather ->
                        Text("${i + 1} · ${weatherLabel(weather)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                val current = visibleRun?.stageId == selected.id
                val unlocked = isUnlocked(selected.id)
                if (!current && budget != null && points != null) {
                    Text("当前牌组 · $points / ${budget.base} 点", style = MaterialTheme.typography.bodyMedium)
                    if (tooLarge) Text("超过扩容上限 ${budget.expanded} 点，请在卡组与图鉴调整牌组。")
                    else if (needsPermit) Text("超过免费上限：需花费 ${budget.permitCost} 金币，仅扩容本局。")
                }
                val canPay = !needsPermit || profile.coins >= (budget?.permitCost ?: 0)
                val startable = unlocked && (current || deck.size == 8 && !tooLarge && !ui.pendingPermit && !ui.pendingPaidItem && canPay) && !ui.busy
                DeepButton(
                    text = when {
                        !unlocked -> "完成上一章后解锁"
                        current -> "继续本关"
                        ui.pendingPermit -> "请先核对上次扩容"
                        ui.pendingPaidItem -> "请先核对上次道具"
                        deck.size != 8 -> "先配满 8 张牌"
                        tooLarge -> "牌组超过扩容上限"
                        !canPay -> "金币不足，无法扩容"
                        needsPermit -> "扩容后出发"
                        isCleared(selected.id) -> "重新挑战"
                        else -> "使用当前牌组出发"
                    },
                    enabled = startable,
                    onClick = {
                        when {
                            current -> { replacedRunId = null; battleStageId = selected.id }
                            visibleRun != null || needsPermit -> pendingStage = selected.id
                            else -> startStage(selected.id, replace = false)
                        }
                    }
                )
            }
        }

        items(targets, key = { "stage:${it.id}" }) { stage ->
            val selectedStage = selected.id == stage.id
            val label = if (!isUnlocked(stage.id)) "未解锁" else if (isCleared(stage.id)) "已通关"
                else if (visibleRun?.stageId == stage.id) "进行中" else if (stage.boss) "首领" else "待挑战"
            Surface(
                onClick = {
                    pickedId = stage.id
                    scope.launch { state.scrollToItem(if (expeditionChapterStories.containsKey(chapter)) 3 else 2) }
                },
                modifier = Modifier.fillMaxWidth().semantics { this.selected = selectedStage },
                shape = RoundedCornerShape(12.dp),
                color = if (selectedStage) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stage.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
internal fun ExpeditionGameRegisterBack(
    token: String, onBackOverrideChanged: ((() -> Unit)?) -> Unit, onBack: () -> Unit,
) {
    val currentBack by rememberUpdatedState(onBack)
    val register by rememberUpdatedState(onBackOverrideChanged)
    DisposableEffect(token) {
        register { currentBack() }
        onDispose { register(null) }
    }
}

@Composable
internal fun ExpeditionGameBattle(
    run: ExpeditionRun, stage: ExpeditionStage?, cards: List<ExpeditionCard>,
    isText: Boolean, busy: Boolean, onExit: () -> Unit, onMove: (List<String>) -> Unit,
    onNext: (() -> Unit)? = null, onRetry: (() -> Unit)? = null,
    onDuelMove: ((List<String>, ExpeditionDuelItem) -> Unit)? = null, coins: Int = 0,
    pendingPaidItem: Boolean = false, retryPaidItem: (() -> Unit)? = null,
    quickAssist: Boolean = false, nextCaption: String? = null
) {
    BackHandler(onBack = onExit)
    val board = run.state
    val catalog = remember(cards) { cards.associateBy { it.id } }
    var picked by remember(run.id, run.revision) { mutableStateOf(emptyList<String>()) }
    var pass by rememberSaveable(run.id, run.revision) { mutableStateOf(false) }
    var pickedItemId by rememberSaveable(run.id, run.revision) { mutableStateOf<String?>(null) }
    var confirmPaidId by rememberSaveable(run.id, run.revision) { mutableStateOf<String?>(null) }
    val selectedItem = board.duel?.takeIf { it.itemUsed == null && onDuelMove != null }
        ?.items?.firstOrNull { it.id == pickedItemId }
    val selected = validateExpeditionTurn(board, picked, catalog)
    val isPlaying = board.status == "playing"
    val isWin = board.status == "won"
    val recommendation = remember(run, catalog, quickAssist) { if (quickAssist) expeditionRecommend(run, catalog) else null }
    val useRecommendation = recommendation != null && picked.isEmpty() && selectedItem == null
    Column(Modifier.fillMaxSize()) {
        FeatheredLazyColumn(
            modifier = Modifier.weight(1f), contentPadding = expeditionContentPadding,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "battle-status") {
                ExpeditionGamePanel {
                    ExpeditionGameHeading(
                        when {
                            run.weekly -> "每周同题 · 借用牌组"
                            board.duel != null -> "远征对决"
                            else -> "进行中的远征"
                        },
                        stage?.name ?: run.stageId,
                        when {
                            isPlaying -> "第 ${board.turn} / ${board.maxTurns} 回合 · 结算后存档"
                            isWin -> "已通关${board.score?.let { " · $it 分" }.orEmpty()}"
                            board.duel?.hp == 0 -> "生命耗尽"
                            board.duel != null -> "回合用尽，未击败对手"
                            else -> "未达成目标"
                        }
                    )
                    if (pendingPaidItem && retryPaidItem != null) {
                        Text("上一笔战术道具尚未核对，不会重复扣金币。", style = MaterialTheme.typography.bodySmall)
                        DeepButton("核对上次用道具", onClick = retryPaidItem, enabled = !busy)
                    }
                    run.deckCap?.let { Text("本局牌组上限 · $it 点", style = MaterialTheme.typography.labelMedium) }
                    if (board.duel != null) ExpeditionDuelBoard(
                        board, isPlaying, picked, catalog, selectedItem, coins,
                        onItemChange = if (onDuelMove != null && !busy && !pendingPaidItem) ({ pickedItemId = it }) else null,
                    )
                    else {
                        ExpeditionGameGoals(board.goals, board.progress)
                        if (isPlaying) Text("本回合天气 · ${weatherLabel(board.forecast)}", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (quickAssist) ExpeditionQuickFeedback(run, isText)
                    if (stage?.boss == true) BossScene(stage, isText, clear = isWin)
                    if (!isPlaying) {
                        onNext?.let { DeepButton(nextCaption ?: "前往下一关", onClick = it, enabled = !busy) }
                        onRetry?.let { DeepButton("重试本关", onClick = it, enabled = !busy) }
                    }
                    if (!isPlaying || !isText) TextButton(onClick = onExit) {
                        Text(if (run.weekly) "返回周赛" else if (isPlaying) "返回地图，保留进度" else "返回地图")
                    }
                }
            }
            if (isPlaying) {
                item(key = "hand-title") {
                    ExpeditionGameHeading(
                        "手牌 · 剩余行动力 ${selected?.energy ?: board.energy}",
                        "按出牌顺序选择",
                        if (picked.isEmpty()) "每回合最多两张。第二张满足前置家族时触发连锁。"
                        else "已选 ${picked.size} 张 · 连锁 ${selected?.links ?: 0} 个"
                    )
                }
                items(board.hand.distinct().mapNotNull(catalog::get), key = { "hand:${it.id}" }) { card ->
                    val index = picked.indexOf(card.id)
                    val proposed = if (index >= 0) picked.filterNot { it == card.id } else picked + card.id
                    val valid = validateExpeditionTurn(board, proposed, catalog) != null
                    ExpeditionGameCard(card, isText, if (index >= 0) "第 ${index + 1} 张" else null,
                        selectable = true, enabled = !busy && (index >= 0 || valid),
                        onClick = { picked = if (valid) proposed else emptyList() }, duel = board.duel != null,
                        grade = board.cardGrades[card.id])
                }
            }
            if (board.log.isNotEmpty()) {
                item(key = "battle-log") {
                    ExpeditionGamePanel {
                        Text("远征日志", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        board.log.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
        if (isPlaying) {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                    if (quickAssist) {
                        val summary = if (useRecommendation && recommendation != null) buildList {
                            add(recommendation.plays.joinToString(" → ") { catalog[it]?.name ?: it })
                            add("伤害 ${recommendation.damage}")
                            if (recommendation.blocked > 0) add("格挡 ${recommendation.blocked}")
                            if (recommendation.healed > 0) add("回复 ${recommendation.healed}")
                        }.joinToString(" · ") else "手选卡牌或战术道具后，按原方式确认"
                        Text(summary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onExit) { Text("返回") }
                    DeepButton(
                        when {
                            selectedItem != null && selectedItem.cost > 0 -> "结算 · ${selectedItem.cost} 金币"
                            selectedItem != null && picked.isEmpty() -> "使用道具并结算"
                            selectedItem != null -> "出牌并使用道具"
                            useRecommendation && recommendation?.lethal == true -> "推荐出牌 · 可击倒"
                            useRecommendation -> "推荐出牌"
                            picked.isEmpty() -> "跳过本回合"
                            else -> "确认出牌 · ${picked.size} 张"
                        },
                        onClick = {
                            when {
                                selectedItem != null && selectedItem.cost > 0 -> confirmPaidId = selectedItem.id
                                selectedItem != null -> onDuelMove?.invoke(picked, selectedItem)
                                useRecommendation && recommendation != null -> onMove(recommendation.plays)
                                picked.isEmpty() -> pass = true
                                else -> onMove(picked)
                            }
                        },
                        modifier = Modifier.weight(1f), enabled = !busy && !pendingPaidItem && selected != null && (selectedItem?.cost ?: 0) <= coins,
                        isLoading = busy
                    )
                    }
                }
            }
        }
    }
    val approved = selectedItem?.takeIf { it.id == confirmPaidId && it.cost > 0 }
    if (approved != null && isPlaying && !pendingPaidItem) GlassAlertDialog(
        onDismissRequest = { confirmPaidId = null },
        title = { Text("使用「${approved.name}」？") },
        text = { Text("本回合将花费 ${approved.cost} 菜园金币。道具每局只能用一次，确认后结算。") },
        confirmButton = { TextButton(enabled = !busy && coins >= approved.cost && selected != null, onClick = {
            confirmPaidId = null
            onDuelMove?.invoke(picked, approved)
        }) { Text("确认花费 ${approved.cost} 金币") } },
        dismissButton = { TextButton(onClick = { confirmPaidId = null }) { Text("取消") } }
    )
    if (pass && isPlaying) GlassAlertDialog(
        onDismissRequest = { pass = false },
        title = { Text("跳过本回合？") },
        text = { Text(board.duel?.let { "不会出牌。对手仍会打出「${it.intent.name}」。" }
            ?: "不会出牌，但本回合天气仍会结算。") },
        confirmButton = { TextButton(onClick = { pass = false; onMove(emptyList()) }, enabled = !busy) { Text("确认跳过") } },
        dismissButton = { TextButton(onClick = { pass = false }) { Text("取消") } }
    )
}

@Composable
private fun ExpeditionQuickFeedback(run: ExpeditionRun, isText: Boolean) {
    val board = run.state
    val exchange = board.duel?.last
    val label = when {
        exchange?.enemyCancelled == true && board.status == "won" -> "终结一击 · 打出 ${exchange.damage} 点伤害"
        exchange != null && exchange.taken > 0 && board.duel?.hp == 1 && board.status == "playing" -> "还剩 1 滴血 · 扛住了！"
        exchange != null && exchange.enemyBlocked > 0 && exchange.damage > 0 -> "破防命中 · ${exchange.damage} 点伤害"
        board.log.any { it.startsWith("连锁") } -> "连锁命中 · ${exchange?.damage ?: 0} 点伤害"
        else -> null
    }
    val motion = rememberThemeMotionAllowed() && !isText
    var previousRevision by remember(run.id) { mutableIntStateOf(run.revision) }
    val pulse = remember(run.id) { Animatable(0f) }
    LaunchedEffect(run.revision, motion) {
        val changed = previousRevision != run.revision
        previousRevision = run.revision
        pulse.snapTo(0f)
        if (changed && motion && label != null) {
            pulse.snapTo(0.22f)
            pulse.animateTo(0f, tween(durationMillis = 390))
        }
    }
    Box(Modifier.fillMaxWidth().heightIn(min = 24.dp)
        .background(MaterialTheme.colorScheme.tertiary.copy(alpha = pulse.value), RoundedCornerShape(8.dp))
        .padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
        label?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
    }
}

@Composable
internal fun ExpeditionGameCard(
    card: ExpeditionCard, isText: Boolean, mark: String? = null, selectable: Boolean = false,
    enabled: Boolean = true, duel: Boolean = false, grade: String? = null, onClick: () -> Unit = {}
) {
    val labels = if (duel) expeditionDuelEffectLabels else effectLabels
    val palette = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val accent = when (card.rarity) {
        "collector" -> palette.tertiary
        "rare" -> palette.secondary
        else -> palette.onSurfaceVariant
    }
    val body: @Composable () -> Unit = {
        Row(
            Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isText) ExpeditionPicture(
                "expedition/cards/${card.id}.webp", null,
                Modifier.width(62.dp).aspectRatio(1f)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(card.name, fontWeight = FontWeight.SemiBold)
                Text("${familyLabels[card.family] ?: card.family} · ${rarityLabels[card.rarity] ?: card.rarity} · ${card.cost} 行动力",
                    style = MaterialTheme.typography.labelSmall, color = accent)
                grade.expeditionGrade()?.let { Text("品级 $it", style = MaterialTheme.typography.labelSmall) }
                val effects = card.effects.filterKeys(labels::containsKey).entries.joinToString(" · ") { (k, v) ->
                    "${labels[k]} ${if (v > 0) "+" else ""}$v"
                }
                if (effects.isNotBlank()) Text(effects, style = MaterialTheme.typography.bodySmall)
                card.combo?.let { combo ->
                    val extra = combo.effects.filterKeys(labels::containsKey).entries.joinToString(" · ") { (k, v) ->
                        "${labels[k]} ${if (v > 0) "+" else ""}$v"
                    }
                    Text("接在${familyLabels[combo.after] ?: combo.after}后 · ${combo.label}" + if (extra.isNotEmpty()) "：$extra" else "",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            if (mark != null) Text(mark, style = MaterialTheme.typography.labelMedium, color = palette.primary)
        }
    }
    val shape = RoundedCornerShape(12.dp)
    val bg = if (mark != null && selectable) palette.primaryContainer else palette.surfaceContainerLow
    val border = BorderStroke(1.dp, if (mark != null && selectable) palette.primary else palette.outlineVariant)
    if (selectable) Surface(
        onClick = { haptic.givePulse(Pulse.Selection); onClick() }, enabled = enabled, modifier = Modifier.fillMaxWidth().semantics { selected = mark != null },
        shape = shape, color = bg, border = border, content = body
    ) else Surface(Modifier.fillMaxWidth(), shape = shape, color = bg, border = border, content = body)
}
