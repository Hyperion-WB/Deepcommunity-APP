package top.deepcommunity.app.ui.geng

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import top.deepcommunity.app.core.designsystem.component.GlassChoicePill
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.LiquidDialog
import top.deepcommunity.app.core.designsystem.component.LiquidDialogButton
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed

internal typealias GengAct = (String, JsonObject) -> Unit

@Composable internal fun GengCard(title: String, detail: String = "", content: @Composable ColumnScope.() -> Unit = {}) {
    GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (detail.isNotBlank()) GengSmall(detail)
            content()
        }
    }
}

@Composable internal fun GengSmall(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable internal fun GengChoices(choices: Map<String, String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        choices.forEach { (key, label) ->
            GlassChoicePill(selected = key == selected, emphasized = key == selected, onClick = { onSelect(key) }, compact = true) { Text(label, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

private val gengYardCache = android.util.LruCache<String, ImageBitmap>(1)

@Composable private fun rememberGengYard(): ImageBitmap? {
    val app = LocalContext.current.applicationContext
    val art by produceState<ImageBitmap?>(gengYardCache.get("yard"), app) {
        if (value == null) value = withContext(Dispatchers.IO) {
            runCatching { app.assets.open("geng-brawl/yard.webp").use { android.graphics.BitmapFactory.decodeStream(it)?.asImageBitmap() } }
                .getOrNull()?.also { gengYardCache.put("yard", it) }
        }
    }
    return art
}

/** The art is local and independent of account/save availability. This is a welcome panel, not a local save. */
@Composable internal fun GengGameEntry(ui: GengBrawlUiState, onRetry: () -> Unit, onBack: () -> Unit) {
    val art = rememberGengYard()
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().aspectRatio(1.8f).clip(DeepCorners.Card).background(colors.surfaceVariant).testTag("geng-entry-banner")) {
        art?.let { Image(it, null, Modifier.matchParentSize().testTag("geng-entry-art"), contentScale = ContentScale.Crop) }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
            colors.surface.copy(alpha = 0.03f), colors.surface.copy(alpha = .5f), colors.surface,
        ))))
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(Modifier.weight(1f)) {
                Text("菜园冒险", style = MaterialTheme.typography.titleLarge, maxLines = 2)
                GengSmall("摆阵 · 推图 · 招募伙伴")
            }
            GengPortrait("h04", Modifier.size(46.dp))
            GengPortrait("h10", Modifier.size(46.dp))
        }
    }
    val connecting = ui.loading || !ui.sessionResolved
    val heading = when {
        connecting -> "正在读取云存档"
        ui.requiresSignIn || ui.accountId == null -> "请先登录"
        ui.pending -> "有操作待核对"
        else -> "暂时无法加载存档"
    }
    val detail = when {
        connecting -> "手机和网页共用同一份进度。"
        ui.error != null -> ui.error
        ui.accountId == null -> "登录社区账号后，就能使用原来的进度。"
        else -> "不会建立临时存档，也不会覆盖原有进度。"
    }
    GengCard(heading, detail) {
        when {
            connecting -> GengSmall("像素素材已在手机上，不需要等待重新下载。")
            ui.requiresSignIn || ui.accountId == null -> {
                DeepButton("返回社区", onBack, isPrimary = false)
                DeepButton("已登录，重新连接", onRetry, enabled = !ui.busy, isPrimary = false)
            }
            else -> DeepButton(if (ui.pending) "核对上次操作" else "重新加载", onRetry, enabled = !ui.busy)
        }
    }
}

/** The game wallet is a fixed HUD rather than a line of wrapping page text. */
@Composable internal fun GengWalletBar(view: GengView) {
    val w = view.wallet
    val colors = MaterialTheme.colorScheme
    val resources = listOf("铜币" to w.coins, "经验" to w.experience, "泡泡" to w.tickets, "白玉" to w.gems)
    val accents = listOf(colors.tertiary, colors.primary, colors.secondary, colors.onSurface)
    Row(Modifier.fillMaxWidth().testTag("geng-wallet"), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        resources.forEachIndexed { i, (name, amount) ->
            Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                .background(colors.surfaceVariant.copy(alpha = .55f)).padding(horizontal = 4.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(name, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
                Text(amount.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                    color = accents[i], maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Compact native game navigation. On unusually narrow or enlarged text screens keep all
 * destinations accessible by scrolling rather than reducing hit targets. */
@Composable internal fun GengNavigation(page: String, onPage: (String) -> Unit) {
    val choices = listOf("campaign" to "战斗", "team" to "阵容", "recruit" to "招募",
        "operations" to "经营", "community" to "社区")
    val colors = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val equal = maxWidth >= 250.dp && fontScale <= 1.25f
        Row(Modifier.fillMaxWidth().then(if (equal) Modifier else Modifier.horizontalScroll(rememberScrollState())),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            choices.forEach { (key, label) ->
                val chosen = page == key
                val shape = RoundedCornerShape(9.dp)
                Column(Modifier.then(if (equal) Modifier.weight(1f) else Modifier.widthIn(min = 62.dp))
                    .heightIn(min = 48.dp).clip(shape)
                    .background(if (chosen) colors.primaryContainer else colors.surfaceVariant.copy(alpha = .35f))
                    .clickable(role = Role.Tab) { onPage(key) }
                    .semantics { selected = chosen }.testTag("geng-nav-$key")
                    .padding(horizontal = 4.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(label, style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                        color = if (chosen) colors.onPrimaryContainer else colors.onSurfaceVariant, maxLines = 1)
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.size(width = 18.dp, height = 3.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (chosen) colors.primary else Color.Transparent))
                }
            }
        }
    }
}

@Composable internal fun GengCampaignPage(
    ui: GengBrawlUiState, view: GengView, active: Boolean, enabled: Boolean, vm: GengBrawlViewModel,
) {
    var mode by rememberSaveable { mutableStateOf("story") }
    var continuous by remember { mutableStateOf<GengNextRun?>(null) }
    var practiceStage by rememberSaveable { mutableStateOf<Int?>(null) }
    var fast by rememberSaveable { mutableStateOf(false) }
    var summaryOnly by rememberSaveable { mutableStateOf(false) }
    var practiceMeal by rememberSaveable { mutableStateOf("none") }
    val m = view.mode.field(mode)
    val motion = rememberThemeMotionAllowed()
    val action: GengAct = vm::action
    fun startBattle(auto: Boolean = false) {
        val fields = buildJsonObject {
            put("mode", mode)
            if (auto) put("meal", JsonNull)
        }
        if (auto && mode == "story" && summaryOnly) vm.battleSummary(fields) else action("battle", fields)
    }
    LaunchedEffect(active, enabled, ui.busy, ui.error, ui.snapshot?.revision, ui.battle, continuous, motion, fast) {
        val queue = continuous ?: return@LaunchedEffect
        when {
            !active || ui.error != null -> continuous = null
            ui.busy || ui.loading || ui.pending || !enabled -> Unit
            (ui.snapshot?.revision ?: 0) <= queue.startRevision -> Unit
            else -> {
                val next = queue.afterBattle(ui.snapshot, ui.battle)
                if (next == null) continuous = null else {
                    val playbackMs = if (ui.battle.flag("summaryOnly")) 500L else if (!motion) 850L else
                        (ui.battle.rows("frames").size * if (fast) 90L else 155L).coerceAtLeast(850L)
                    delay(playbackMs + 150L) // No overlap between the visible playback and the next action.
                    continuous = next
                    startBattle(auto = true)
                }
            }
        }
    }
    LaunchedEffect(active, mode, ui.snapshot?.revision) {
        if (active && mode == "raid") vm.refreshRaid()
    }
    GengChoices(gengModes, mode) { continuous = null; practiceStage = null; mode = it }
    val stage = m.number("stage")
    val title = when (mode) {
        "story" -> "第 $stage 关"
        "tower" -> "第 $stage 层"
        "arena" -> "模拟对战 · ${m.number("rating")} 分"
        "raid" -> "本周全站首领"
        else -> "第 $stage 阶段"
    }
    val chapter = m.value("chapterName")
    val attempts = m.gengIdentity("attempts")?.let { "今日剩余 $it 次" }.orEmpty()
    val palette = MaterialTheme.colorScheme
    // Stage header and first action stay above the arena even on short portrait screens.
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(palette.surfaceVariant.copy(alpha = .55f))
        .padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (chapter.isNotBlank()) GengSmall(chapter)
                if (attempts.isNotBlank()) GengSmall(attempts)
            }
            if (mode == "story" || mode == "tower") Text(
                if (stage > 0 && stage % 10 == 0) "首领" else "冒险",
                color = palette.onTertiaryContainer, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(palette.tertiaryContainer).padding(7.dp))
        }
        if (mode == "arena") GengSmall("对手为电脑，不消耗社区金币。")
        if (mode == "raid") ui.raid?.let {
            GengSmall("全站剩余生命 ${it.remainingHp} / ${it.maxHp} · 已造成 ${it.damage} 伤害")
            LinearProgressIndicator(progress = { (it.remainingHp.toFloat() / it.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        }
        if (view.team.none { it != null }) GengSmall("还没有上阵角色。先到「阵容」安排队伍。")
        val raidReady = ui.raid?.remainingHp?.let { it > 0 } ?: true
        if (continuous == null) {
            DeepButton("开始战斗", { practiceStage = null; startBattle() }, enabled = enabled && m.flag("available") && raidReady)

        } else {
            GengSmall("连续作战最多还会尝试 ${continuous?.remaining ?: 0} 场，战败或退出时停止。")
            DeepButton("停止连续作战", { continuous = null }, isPrimary = false)
        }
        val meal = view.farm.rows("choices").find { it.value("id") == view.farm.value("selected") }
        meal?.let { GengSmall("下场料理：${it.value("name")}") }
    }
    val practice = ui.practice.field("battle")
    val battle = if (practiceStage != null) practice else (ui.battle ?: view.lastBattle).takeIf { it.value("mode") == mode }
    val playback = if (practiceStage != null) practice else ui.battle.takeIf { it.value("mode") == mode }
    if (ui.practiceLoading && practiceStage != null) GengSmall("正在演练，不消耗资源…")
    if (practiceStage != null) (ui.practiceError ?: ui.practice.gengIdentity("message"))?.let { GengSmall(it) }
    if (battle.flag("summaryOnly")) {
        GengCard("普通关结算 · 第 ${battle.number("stage")} 关", "已获胜 · 仅显示结算") {
            GengSmall(battle.value("message").ifBlank { "本关已完成。" })
            GengSmall("共 ${battle.number("rounds")} 回合")
            val reward = battle.field("rewards").gengPoints()
            if (reward.isNotBlank()) GengSmall("战利品 · $reward")
            DeepButton("查看最近完整战报", vm::loadRecentBattle,
                enabled = enabled && continuous == null, isPrimary = false)
        }
    } else {
        GengBattleboard(view, battle, playback != null && motion, fast)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeepButton(if (fast) "回放 ×2" else "回放 ×1", { fast = !fast }, Modifier.weight(1f), isPrimary = false)
        }
        val recap = remember(battle) { battle.defeatRecap() }
        if (recap.isNotEmpty()) GengCard("战败复盘", "仅根据服务器回合记录，不猜测技能或战力。") {
            for (fact in recap) {
                GengSmall(fact.text)
                GengSmall(fact.hint)
            }
        }
    }
    if (continuous == null && mode in setOf("story", "tower")) GengCard("作战指令", "每次作战都在服务器逐关结算。") {
        if (mode == "story") {
            GengChoices(linkedMapOf("full" to "观战", "summary" to "只看结果"),
                if (summaryOnly) "summary" else "full") { summaryOnly = it == "summary" }
            if (summaryOnly) GengSmall("普通关仅取结算摘要，首领、战败仍保留完整战斗。")
        }
        DeepButton(if (mode == "story") "连续推图 · 最多 20 关" else "连续爬塔 · 最多 20 层", {
            practiceStage = null
            continuous = GengNextRun(mode, view.revision, 20)
            startBattle(auto = true)
        }, enabled = enabled && m.flag("available"), isPrimary = false)
        val sweepReady = if (mode == "tower") !view.daily.flag("towerSweep") else view.wallet.sweeps > 0
        DeepButton("扫荡", { action("sweep", buildJsonObject { put("mode", mode) }) },
            enabled = enabled && stage > 1 && sweepReady, isPrimary = false)
    }
    if (mode == "story") {
        val first = if (stage <= 0) 1 else ((stage - 1) / 10) * 10 + 1
        GengCard("战线进度", "第 ${(first + 9) / 10} 章 · 已通过 ${view.records.number("storyCleared")} 关") {
            val passed = view.records.number("storyCleared")
            GengSmall((first until first + 10).joinToString("  ") { n -> if (n <= passed) "✓$n" else if (n == stage) "›$n" else n.toString() })
            GengSmall("每章最后一关为首领战。")
        }
    }
    if (mode == "story" && view.bossPractice.isNotEmpty()) {
        var showPractice by rememberSaveable { mutableStateOf(false) }
        GengCard("首领回放演练", "不计入主线进度，也不会消耗资源。") {
            DeepButton(if (showPractice) "收起首领" else "展开首领", { showPractice = !showPractice }, isPrimary = false)
            if (showPractice) GengChoices(linkedMapOf("none" to "无料理", "shield" to "青菜护盾", "haste" to "果盘提速", "ward" to "鱼汤护心"),
                practiceMeal) { practiceMeal = it }
            if (showPractice) view.bossPractice.forEach { gate ->
                val n = gate.number("stage")
                DeepButton("第 $n 关 · ${gate.value("name").ifBlank { "首领" }}", {
                    practiceStage = n
                    vm.practice(n, practiceMeal.takeUnless { it == "none" })
                }, enabled = enabled && continuous == null && !ui.practiceLoading && gate.flag("available"), isPrimary = false)
                if (gate.value("hint").isNotBlank()) GengSmall(gate.value("hint"))
            }
        }
    }
}

@Composable internal fun GengBattleboard(view: GengView, battle: JsonObject?, animate: Boolean, fast: Boolean) {
    val frames = battle.rows("frames")
    val motion = rememberThemeMotionAllowed()
    var index by remember(battle, animate, motion) { mutableIntStateOf(if (animate && motion) 0 else frames.lastIndex.coerceAtLeast(0)) }
    LaunchedEffect(battle, animate, motion, fast) {
        if (animate && motion) while (index < frames.lastIndex) { delay(if (fast) 90 else 155); index++ }
    }
    val frame = frames.getOrNull(index)
    val cue = remember(frame) { frame.combatCue() }
    val art = rememberGengYard()
    val colors = MaterialTheme.colorScheme
    val arenaShape = RoundedCornerShape(13.dp)
    Column(Modifier.fillMaxWidth().clip(arenaShape).background(colors.surfaceVariant.copy(alpha = .4f)),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("战斗现场", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            val round = frame?.number("round") ?: battle.number("rounds")
            Text(if (battle == null) "备战" else "回合 $round", style = MaterialTheme.typography.labelMedium,
                color = colors.onPrimaryContainer, modifier = Modifier.clip(RoundedCornerShape(5.dp))
                    .background(colors.primaryContainer).padding(horizontal = 6.dp, vertical = 4.dp))
        }
        Box(Modifier.fillMaxWidth().clip(arenaShape).testTag("geng-battle-arena")) {
            art?.let { Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(
                colors.surface.copy(alpha = .78f), colors.surface.copy(alpha = .42f), colors.surface.copy(alpha = .78f))))
                .padding(horizontal = 8.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                // Four fixed rows retain their geometry before the first round, for missing/dead slots,
                // and after settlement. Signed server cue slots identify the actual attack, not guessed heroes.
                GengBattleLine("敌方 · 后排", 2..4, -1, frame.array("foe"), emptyList(), cue)
                GengBattleLine("敌方 · 前排", 0..1, -1, frame.array("foe"), emptyList(), cue)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(Modifier.weight(1f), color = colors.outline)
                    Text("VS", fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurface)
                    HorizontalDivider(Modifier.weight(1f), color = colors.outline)
                }
                GengBattleLine("我方 · 前排", 0..1, 1, frame.array("player"), if (frame == null) view.teamMembers else emptyList(), cue)
                GengBattleLine("我方 · 后排", 2..4, 1, frame.array("player"), if (frame == null) view.teamMembers else emptyList(), cue)
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (frames.isNotEmpty() && index < frames.lastIndex) {
            LinearProgressIndicator(progress = { ((index + 1).toFloat() / frames.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(3.dp).testTag("geng-replay-progress"))

            val line = battle.labels("log").getOrNull(frame.number("logIndex") - 1).orEmpty()
            Text(line.ifBlank { "双方准备就绪" }, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, minLines = 2)
            val cueText = cue?.let {
                val detail = when { it.broken -> "护盾破碎"; it.blocked -> "触发格挡"; it.critical -> "暴击"; else -> "命中" }
                "$detail · 实际扣血 ${it.damage}"
            } ?: "等待本回合行动"
            GengSmall(cueText)
            DeepButton("跳到结算", { index = frames.lastIndex }, isPrimary = false)
        } else battle?.let {
            Text(it.value("message"), style = MaterialTheme.typography.titleSmall)
            val prize = it.field("rewards").gengPoints()
            if (prize.isNotEmpty()) GengSmall("战利品 · $prize")
            val raid = it.number("raidAppliedDamage")
            if (raid > 0) GengSmall("全站首领实际扣血 · $raid")
            var logs by remember(battle) { mutableStateOf(false) }
            if (it.labels("log").isNotEmpty()) {
                DeepButton(if (logs) "收起战报" else "展开战报", { logs = !logs }, isPrimary = false)
                if (logs) it.labels("log").takeLast(30).forEach { line -> GengSmall(line) }
            }
        } ?: GengSmall("安排阵容后开始战斗，逐回合查看状态。")
        }
    }
}

@Composable private fun GengBattleLine(
    label: String,
    slots: IntRange,
    side: Int,
    party: List<JsonElement>,
    preview: List<GengHero?>,
    cue: GengCombatCue?,
) {
    val colors = MaterialTheme.colorScheme
    Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
        color = if (side < 0) colors.error else colors.primary, maxLines = 1)
    // Fallback glyph metrics (Chinese, numbers, em-dash) vary at large font scales.
    // Reserve one calculated text line exactly, so changing labels cannot move the arena.
    val lineHeight = 18.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        slots.forEach { index ->
            val actor = party.getOrNull(index) as? JsonObject
            val hero = preview.getOrNull(index)
            val signed = side * (index + 1)
            val attacking = cue?.attacker == signed
            val targeted = cue?.target == signed
            val name = actor.gengIdentity("name") ?: hero?.name ?: "空位"
            val hpValue = if (actor != null) actor.number("hp") else hero?.hp ?: 0
            val maxHp = if (actor != null) actor.number("maxHp") else hero?.hp ?: 0
            val shield = actor.number("shield")
            val motion = rememberThemeMotionAllowed()
            val hp by animateFloatAsState(
                (hpValue.toFloat() / maxHp.coerceAtLeast(1)).coerceIn(0f, 1f),
                tween(if (motion) 115 else 0), label = "battle hp",
            )
            val color = when {
                targeted -> colors.error
                attacking -> colors.primary
                shield > 0 -> colors.tertiary
                else -> colors.outlineVariant
            }
            Column(Modifier.weight(1f).clip(DeepCorners.Media)
                .background(colors.surface.copy(alpha = .68f))
                .border(1.dp, color.copy(alpha = if (attacking || targeted || shield > 0) .85f else .17f), DeepCorners.Media)
                .padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // Scale only the sprite on a real server cue; arena geometry and hit boxes never move.
                val spriteScale by animateFloatAsState(
                    if (attacking) 1.10f else if (targeted) .94f else 1f,
                    tween(if (motion) 100 else 0), label = "battle sprite")
                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                    if (actor != null) GengBattlePortrait(actor.value("id"), name, actor.value("role"),
                        Modifier.matchParentSize().graphicsLayer {
                            scaleX = spriteScale; scaleY = spriteScale
                            alpha = if (hpValue > 0) 1f else .42f
                        })
                    else if (hero != null) GengPortrait(hero.id, Modifier.matchParentSize())
                    else Text("·", style = MaterialTheme.typography.titleLarge, color = colors.outline)
                    if (attacking) Canvas(Modifier.align(Alignment.TopEnd).size(15.dp)) {
                        // Crossed blades; actual attacker only. Drawn locally, not a network asset.
                        val w = size.width; val h = size.height
                        val stroke = 2.dp.toPx()
                        drawLine(color, Offset(w * .12f, h * .12f), Offset(w * .86f, h * .86f), stroke, StrokeCap.Round)
                        drawLine(color, Offset(w * .88f, h * .12f), Offset(w * .14f, h * .86f), stroke, StrokeCap.Round)
                        drawLine(color, Offset(w * .57f, h * .86f), Offset(w * .85f, h * .58f), stroke, StrokeCap.Round)
                        drawLine(color, Offset(w * .15f, h * .58f), Offset(w * .43f, h * .86f), stroke, StrokeCap.Round)
                    }
                }
                Box(Modifier.fillMaxWidth().height(lineHeight), contentAlignment = Alignment.Center) {
                    Text(name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                LinearProgressIndicator(progress = { hp }, modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = if (side < 0) colors.error else colors.primary, trackColor = colors.outlineVariant)
                Box(Modifier.fillMaxWidth().height(lineHeight), contentAlignment = Alignment.Center) {
                    Text(if (actor != null || hero != null) "$hpValue/$maxHp" else "—",
                        style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.fillMaxWidth().height(lineHeight), contentAlignment = Alignment.Center) {
                    Text(when {
                        targeted && cue?.broken == true -> "破盾"
                        targeted && cue?.blocked == true -> "格挡"
                        targeted && cue?.critical == true -> "暴击"
                        targeted -> "受击"
                        shield > 0 -> "盾 $shield"
                        attacking -> "攻击"
                        actor != null && hpValue == 0 -> "退场"
                        else -> "—"
                    }, style = MaterialTheme.typography.labelSmall,
                        color = if (!attacking && !targeted && shield == 0) colors.onSurfaceVariant else color,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable internal fun GengTeamPage(view: GengView, enabled: Boolean, action: GengAct) {
    var spot by rememberSaveable { mutableStateOf<Int?>(null) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var gallery by rememberSaveable { mutableStateOf(false) }
    var heroPage by rememberSaveable { mutableIntStateOf(0) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val app = LocalContext.current.applicationContext
    val catalog by produceState(emptyList<GengHero>(), app) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                app.assets.open("geng-brawl/roster.json").bufferedReader().use { reader ->
                    Json { ignoreUnknownKeys = true }.decodeFromString(kotlinx.serialization.builtins.ListSerializer(GengHero.serializer()), reader.readText())
                }
            }.getOrDefault(emptyList())
        }
    }
    val members = view.teamMembers
    val bounds = remember { mutableStateMapOf<Int, androidx.compose.ui.geometry.Rect>() }
    val freshAction by rememberUpdatedState(action)
    var dragged by remember { mutableStateOf<Int?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var dragStart by remember { mutableStateOf(Offset.Zero) }
    val destination = dragged?.let { source -> bounds.entries.firstOrNull { (index, rect) ->
        index != source && rect.contains(dragStart + dragDelta)
    }?.key }

    val selected = view.owned.find { it.id == chosen }
    GengCard("我的阵容", "前排 2 位、后排 3 位。长按拖动换位，也可以点位置后选择角色。") {
        listOf(0..1, 2..4).forEach { range ->
            GengSmall(if (range.first == 0) "前排" else "后排")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                range.forEach { index ->
                    val hero = members.getOrNull(index)
                    val handle = if (hero == null || !enabled) Modifier else Modifier.pointerInput(hero.id, index, enabled) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { local ->
                                dragged = index
                                dragStart = (bounds[index]?.topLeft ?: Offset.Zero) + local
                                dragDelta = Offset.Zero
                            },
                            onDrag = { change, amount -> change.consume(); dragDelta += amount },
                            onDragCancel = { dragged = null; dragDelta = Offset.Zero },
                            onDragEnd = {
                                val point = dragStart + dragDelta
                                val target = bounds.entries.firstOrNull { it.key != index && it.value.contains(point) }?.key
                                dragged = null
                                dragDelta = Offset.Zero
                                if (target != null) freshAction("team", buildJsonObject { put("slot", target); put("id", hero.id) })
                            },
                        )
                    }
                    Surface(Modifier.weight(1f).heightIn(min = 84.dp)
                        .onGloballyPositioned { if (dragged == null) bounds[index] = it.boundsInRoot() }
                        .zIndex(if (dragged == index) 1f else 0f)
                        .graphicsLayer {
                            if (dragged == index) {
                                translationX = dragDelta.x
                                translationY = dragDelta.y
                                scaleX = 1.04f
                                scaleY = 1.04f
                            }
                        }.clip(DeepCorners.Media).then(handle)
                        .clickable(enabled = enabled, role = Role.Button) { spot = index; gallery = true },
                        color = if (spot == index || destination == index) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                        Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (hero != null) GengPortrait(hero.id, Modifier.size(44.dp)) else Text("＋", style = MaterialTheme.typography.headlineSmall)
                            Text(hero?.name ?: "空位", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        val target = spot
        if (target != null) {
            GengSmall("正在调整 ${if (target < 2) "前排" else "后排"} · ${target + 1} 号位")
            DeepButton("撤下角色", {
                action("team", buildJsonObject { put("slot", target); put("id", JsonNull) }); spot = null
            }, enabled = enabled && members.getOrNull(target) != null, isPrimary = false)
            DeepButton("完成调整", { spot = null }, isPrimary = false)
        }
    }
    GengCard("预设阵容", "可保存三套；套用不会修改预设本身。") {
        (0..2).forEach { idx ->
            val stored = view.presets.getOrNull(idx)
            GengSmall("${idx + 1} 号阵容 · ${stored?.count { it != null }?.let { "$it 位角色" } ?: "未保存"}")
            val args = buildJsonObject { put("slot", idx) }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                DeepButton("保存", { action("preset_save", args) }, Modifier.weight(1f), enabled && view.team.any { it != null }, isPrimary = false)
                DeepButton("套用", { action("preset_load", args) }, Modifier.weight(1f), enabled && stored != null, isPrimary = false)
                DeepButton("清空", { action("preset_clear", args) }, Modifier.weight(1f), enabled && stored != null, isPrimary = false)
            }
        }
    }
    GengCard("梗灵图鉴 · ${view.collection.number("count")}/${view.collection.number("total")}", "收集同阵营以及达成图鉴目标可以得到属性加成。") {
        view.collection.rows("bonuses").forEach { GengSmall("${it.number("goal")} 位 · ${it.value("label")}${if (it.flag("unlocked")) "（已解锁）" else ""}") }
        view.collection.rows("factions").forEach { GengSmall("${gengFactions[it.value("id")] ?: it.value("id")} · ${it.number("count")}/${it.number("goal")}") }
        DeepButton(if (gallery) "收起已拥有" else "查看已拥有", { gallery = !gallery }, isPrimary = false)
        if (gallery) {
            val ownedById = remember(view.owned) { view.owned.associateBy { it.id } }
            val source = if (showAll && spot == null && catalog.isNotEmpty())
                catalog.map { ownedById[it.id] ?: it } else view.owned
            if (spot == null && catalog.isNotEmpty()) GengChoices(linkedMapOf("owned" to "已拥有", "all" to "全部图鉴"),
                if (showAll) "all" else "owned") { showAll = it == "all"; heroPage = 0 }
            val maxPage = ((source.size - 1).coerceAtLeast(0)) / 10
            val page = heroPage.coerceIn(0, maxPage)
            if (source.isEmpty()) GengSmall("还没有收录角色。")
            source.drop(page * 10).take(10).forEach { hero ->
                val owned = hero.id in ownedById
                Row(Modifier.fillMaxWidth().clip(DeepCorners.Media).clickable(enabled = enabled && owned, role = Role.Button) {
                    val target = spot
                    if (target != null) {
                        if (view.team.getOrNull(target) != hero.id) action("team", buildJsonObject { put("slot", target); put("id", hero.id) })
                        spot = null
                    } else chosen = hero.id
                }.padding(5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GengPortrait(hero.id, Modifier.size(42.dp))
                    Column(Modifier.weight(1f)) {
                        Text(hero.name, style = MaterialTheme.typography.titleSmall)
                        GengSmall("${hero.rarity} · ${gengRoles[hero.role] ?: hero.role} · " +
                            if (owned) "等级 ${hero.level} · ${hero.stars} 星" else "${hero.skillName} · ${hero.description}")
                    }
                    GengSmall(if (!owned) "未收录" else if (spot != null) "上阵" else "培养")
                }
            }
            if (maxPage > 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                DeepButton("上一页", { heroPage = page - 1 }, Modifier.weight(1f), enabled = page > 0, isPrimary = false)
                GengSmall("${page + 1} / ${maxPage + 1}")
                DeepButton("下一页", { heroPage = page + 1 }, Modifier.weight(1f), enabled = page < maxPage, isPrimary = false)
            }
        }
    }
    selected?.let { hero -> GengHeroGrowth(hero, view, enabled, action, onClose = { chosen = null }) }
}

@Composable private fun GengHeroGrowth(hero: GengHero, view: GengView, enabled: Boolean, action: GengAct, onClose: () -> Unit) {
    var confirm by remember(hero.id) { mutableStateOf<Pair<String, String>?>(null) }
    fun apply(type: String, slot: String? = null, spirit: JsonElement? = null, levels: Int? = null) = action(type, buildJsonObject {
        put("id", hero.id); if (slot != null) put("slot", slot); if (spirit != null) put("spirit", spirit)
        if (type == "upgrade" && levels == 10) put("count", 10)
    })
    GengCard(hero.name, "${hero.rarity} · 等级 ${hero.level} · ${hero.stars} 星 · 战力 ${hero.power}") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GengPortrait(hero.id, Modifier.size(70.dp))
            Column(Modifier.weight(1f)) {
                GengSmall("生命 ${hero.hp} · 攻击 ${hero.attack} · 防御 ${hero.defense}")
                GengSmall("${hero.skillName} · ${hero.description}")
            }
        }
        if (hero.upgradeCost.gengPoints().isNotEmpty()) GengSmall("升 1 级：${hero.upgradeCost.gengPoints()}")
        val batch = hero.affordableUpgradeBatch(view.wallet)
        // One server-authoritative batch, never ten independent mutations.
        batch?.let { GengSmall("连升 ${it.count} 级至 Lv.${it.targetLevel} · ${it.cost.gengPoints()}") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DeepButton("升 1 级", { apply("upgrade") }, Modifier.weight(1f), enabled = enabled && hero.canUpgrade, isPrimary = false)
            DeepButton("连升 10 级", { apply("upgrade", levels = 10) }, Modifier.weight(1.25f),
                enabled = enabled && batch != null)
        }
        GengSmall("专属碎片 ${hero.shards}/${hero.starCost} · 万能碎碎 ${view.wallet.fragments}")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DeepButton("升星", { apply("star") }, Modifier.weight(1f), enabled && hero.canStar, isPrimary = false)
            DeepButton("兑换碎片", { confirm = "shard_exchange" to "用 10 个万能碎碎换成 10 份${hero.name}碎片？" },
                Modifier.weight(1f), enabled && hero.stars < 5 && view.wallet.fragments >= 10, isPrimary = false)
        }
        gengSlots.forEach { (slot, label) ->
            if (slot != "signature" || hero.rarity in setOf("SSR", "SP")) {
                val lv = hero.gear?.get(slot) ?: 0
                val cost = hero.gearCosts[slot].gengPoints()
                if (slot == "signature")
                    GengSmall(listOf(hero.signature.value("name"), hero.signature.value("detail"), hero.signature.value("description")).filter(String::isNotBlank).distinct().joinToString(" · "))
                DeepButton("$label · " + if (lv > 0) "+$lv" else "未装备", {
                    confirm = (if (lv == 0) "equip" else "gear_upgrade") to slot
                }, enabled = enabled && lv < 15 && (lv > 0 || if (slot == "signature") view.wallet.essence > 0 else view.wallet.gear > 0), isPrimary = false)
                if (lv in 1..14 && cost.isNotBlank()) GengSmall("强化：$cost")
            }
        }
        GengSmall("鱼灵")
        if (hero.fishSpiritId != null) DeepButton("卸下鱼灵", { apply("fish_equip", spirit = JsonNull) }, enabled = enabled, isPrimary = false)
        view.fish.rows("spirits").filter { it.number("available") > 0 && (!it.flag("spOnly") || hero.rarity == "SP") }.forEach { row ->
            DeepButton("${row.value("name")} · 余 ${row.number("available")}", {
                apply("fish_equip", spirit = JsonPrimitive(row.value("id")))
            }, enabled = enabled && hero.fishSpiritId != row.value("id"), isPrimary = false)
        }
        DeepButton("关闭培养详情", onClose, isPrimary = false)
    }
    confirm?.let { (type, arg) ->
        val lv = hero.gear?.get(arg) ?: 0
        val message = if (type == "shard_exchange") arg else "${gengSlots[arg]} · " + if (lv == 0) "消耗 1 ${if (arg == "signature") "本命结晶" else "装备件"}。" else hero.gearCosts[arg].gengPoints()
        LiquidDialog(onDismissRequest = { confirm = null }) {
            Text("确认培养", style = MaterialTheme.typography.titleLarge)
            Text(message)
            LiquidDialogButton("确认", true, onClick = { if (enabled) apply(type, arg.takeIf { type != "shard_exchange" }); confirm = null })
            LiquidDialogButton("取消", false, onClick = { confirm = null })
        }
    }
}

@Composable internal fun GengOperationsPage(view: GengView, enabled: Boolean, action: GengAct) {
    var page by rememberSaveable { mutableStateOf("daily") }
    fun issue(type: String, id: String) = action(type, buildJsonObject { put("id", id) })
    GengChoices(linkedMapOf("daily" to "任务", "jars" to "资源罐", "farm" to "料理", "fish" to "钓鱼", "shop" to "补给"), page) { page = it }
    when (page) {
        "daily" -> {
            GengCard("每日签到", "本游戏独立签到 · 已累计 ${view.daily.number("checkinCount")} 天") {
                DeepButton(if (view.daily.flag("checkedIn")) "今日已签到" else "签到", { action("checkin", buildJsonObject {}) }, enabled = enabled && !view.daily.flag("checkedIn"))
            }
            GengCard("挂机收益", "最多累计 ${view.idle.number("capSeconds") / 3600} 小时。") {
                GengSmall("已累积 ${view.idle.number("seconds") / 60} 分钟 · 铜币 ${view.idle.number("coins")} · 经验 ${view.idle.number("experience")} · 泡泡 ${view.idle.number("tickets")}")
                DeepButton("领取挂机收益", { action("idle_claim", buildJsonObject {}) }, enabled = enabled && view.idle.flag("ready"))
            }
            GengCard("今日任务 · ${view.daily.value("date")}") {
                val day = view.daily.gengIdentity("key")?.toIntOrNull()
                view.daily.rows("objectives").forEach { row ->
                    GengReward(row, "label", enabled) {
                        action("daily_claim", buildJsonObject { put("id", row.value("id")); if (day != null) put("dayKey", day) })
                    }
                }
            }
            GengCard(view.weekly.gengIdentity("name") ?: "周轮换活动", "本周累计 ${view.weekly.number("progress")}") {
                view.weekly.rows("tiers").forEach { row -> GengSmall("${row.number("goal")} · ${row.value("reward")}" + if (row.flag("claimed")) " · 已领取" else "") }
                DeepButton("领取当前档", { action("weekly_claim", buildJsonObject {}) }, enabled = enabled && view.weekly.flag("ready"))
            }
            GengCard("成就") { view.achievements.forEach { row -> GengReward(row, "name", enabled) { issue("achievement_claim", row.value("id")) } } }
            GengCard("里程碑伙伴") { view.fixed.forEach { row -> GengReward(row, "hero", enabled) { issue("claim_hero", row.value("id")) } } }
        }
        "jars" -> {
            view.jars.forEach { row ->
                GengCard(row.value("name"), row.value("description")) {
                    if (!row.flag("unlocked")) GengSmall("通关第 ${row.number("unlockStage")} 关后解锁")
                    if (row.flag("placed")) GengSmall("已攒 ${row.number("cycles")} 轮" + if (row.flag("full")) " · 已满" else " · 下轮约 ${(row.number("secondsLeft") + 59) / 60} 分钟")
                    DeepButton(if (row.flag("placed")) "收取 · ${row.field("available").gengPoints()}" else "放置资源罐", {
                        issue(if (row.flag("placed")) "jar_collect" else "jar_place", row.value("id"))
                    }, enabled = enabled && row.flag("unlocked") && (!row.flag("placed") || row.flag("collectReady")))
                }
            }
        }
        "farm" -> {
            GengCard("独立食材篮", "食材与社区菜园分开；每种料理当天第一份免费。") {
                val stock = view.farm.field("ingredients")
                GengSmall("蔬菜 ${stock.number("vegetable")} · 水果 ${stock.number("fruit")} · 鱼食材 ${stock.number("fish")}")
                DeepButton("补菜篮", { action("farm_harvest", buildJsonObject {}) }, enabled = enabled && view.farm.flag("harvestReady"))
                if (!view.farm.flag("harvestReady")) GengSmall("约 ${(view.farm.number("harvestSeconds") + 59) / 60} 分钟后可再次领取。")
            }
            GengCard("战前料理", "下场战斗实际开打才消耗；可以不带料理。") {
                view.farm.rows("choices").forEach { row ->
                    val id = row.value("id")
                    val selected = view.farm.value("selected") == id
                    GengSmall(listOf(row.value("detail"), row.value("description"), if (row.flag("free")) "首份免费" else "消耗 1 食材").filter(String::isNotBlank).joinToString(" · "))
                    DeepButton(row.value("name") + if (selected) " · 已选" else "", {
                        action("farm", buildJsonObject { put("meal", id) })
                    }, enabled = enabled && row.flag("available") && !selected, isPrimary = false)
                }
                if (view.farm.value("selected").isNotBlank())
                    DeepButton("不带料理", { action("farm", buildJsonObject { put("meal", JsonNull) }) }, enabled = enabled, isPrimary = false)
            }
        }
        "fish" -> {
            GengCard("鱼灵池", "每次 1 珍珠，今日剩余 ${view.fish.number("left")} 次 · 珍珠余额 ${view.wallet.pearls}") {
                DeepButton("抛竿", { action("fish", buildJsonObject {}) }, enabled = enabled && view.fish.number("left") > 0 && view.wallet.pearls > 0)
                view.fish.labels("log").reversed().forEach { GengSmall(it) }
            }
            GengCard("鱼灵图鉴", "到阵容的角色培养中装配鱼灵。") {
                view.fish.rows("spirits").forEach { row ->
                    GengSmall("${row.value("name")} · 已有 ${row.number("count")} · 已装备 ${row.number("equipped")}")
                }
            }
        }
        "shop" -> {
            GengCard("轮换补给", "约 ${(view.shopRefreshSeconds + 59) / 60} 分钟后刷新。") {
                view.shop.forEach { row ->
                    GengSmall("${row.value("name")} · ${row.value("detail")}")
                    DeepButton(if (row.number("left") <= 0) "已售罄" else "${row.number("cost")} ${row.value("currencyName")} 兑换", {
                        issue("shop_buy", row.value("id"))
                    }, enabled = enabled && row.flag("available"), isPrimary = false)
                }
            }
            GengCard("宝箱与脆片", "脆片余额 ${view.wallet.crisps}") {
                view.chests.forEach { row ->
                    DeepButton("打开${row.value("name")}（${row.number("count")}）", {
                        action("chest", buildJsonObject { put("kind", row.value("id")) })
                    }, enabled = enabled && row.number("count") > 0, isPrimary = false)
                }
                DeepButton("${view.crispsExchange.number("cost")} 脆片换 1 白玉", { action("crisps_exchange", buildJsonObject {}) },
                    enabled = enabled && view.crispsExchange.flag("available"), isPrimary = false)
            }
        }
    }
}

@Composable private fun GengReward(row: JsonObject, nameKey: String, enabled: Boolean, claim: () -> Unit) {
    HorizontalDivider()
    Text(row.value(nameKey), style = MaterialTheme.typography.titleSmall)
    GengSmall(listOf("${row.number("progress")}/${row.number("goal")}", row.value("description"),
        row.value("rewardText").ifBlank { row.value("reward") }).filter(String::isNotBlank).joinToString(" · "))
    DeepButton(if (row.flag("claimed")) "已领取" else "领取", claim, enabled = enabled && row.flag("ready"), isPrimary = false)
}

@Composable internal fun GengCommunityPage(ui: GengBrawlUiState, enabled: Boolean, initialMailId: String?, vm: GengBrawlViewModel, active: Boolean) {
    var filter by rememberSaveable { mutableStateOf("story") }
    var code by rememberSaveable(ui.accountId) { mutableStateOf("") }
    LaunchedEffect(ui.accountId, filter, ui.snapshot?.revision, initialMailId, active) {
        if (active && ui.accountId != null) vm.loadSocial(filter, initialMailId)
    }
    if (ui.socialLoading) GengSmall("正在同步社区数据…")
    ui.socialError?.let {
        GengSmall(it)
        DeepButton("重试", { vm.loadSocial(filter, initialMailId) }, enabled = !ui.socialLoading, isPrimary = false)
    }
    GengCard("游戏邮箱", "站内通知也可以打开这里；不会自动领取。") {
        val items = ui.mail?.items.orEmpty()
        if (items.isEmpty() && !ui.socialLoading) GengSmall(if (ui.mail == null) "邮件暂未加载。" else "没有可显示的游戏邮件。")
        if (!ui.socialLoading && initialMailId != null && items.none { it.id == initialMailId }) GengSmall("这封邮件无法打开，下面是其余邮件。")
        items.forEach { item ->
            HorizontalDivider()
            Text(item.title, style = MaterialTheme.typography.titleSmall)
            if (item.body.isNotBlank()) GengSmall(item.body)
            GengSmall(item.materials.entries.joinToString(" · ") { "${gengMaterial(it.key)} ${it.value}" })
            DeepButton(when { item.expired -> "已过期"; item.claimed -> "已领取"; else -> "领取邮件奖励" },
                { vm.claimMail(item.id) }, enabled = enabled && !item.claimed && !item.expired)
        }
    }
    GengCard("礼包码", "超级管理员按需发放；没有固定发送时间。") {
        OutlinedTextField(code, { code = it.take(24) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("输入兑换码") })
        DeepButton("兑换", { vm.redeem(code) }, enabled = enabled && code.isNotBlank(), isPrimary = false)
    }
    GengCard("社区排行榜", "自愿上榜，可以随时关闭昵称展示。") {
        val on = ui.snapshot?.leaderboardOptIn == true
        DeepButton(if (on) "退出公开排名" else "加入公开排名", { vm.setLeaderboardVisibility(!on) }, enabled = enabled, isPrimary = false)
        GengChoices(linkedMapOf("story" to "主线", "tower" to "古塔", "raid" to "首领"), filter) { filter = it }
        val rows = ui.leaderboard?.takeIf { it.mode == filter }?.items
        if (rows != null && rows.isEmpty()) GengSmall("暂时没有公开排名。")
        rows.orEmpty().forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${row.rank}. ${row.name}", Modifier.weight(1f))
                Text(row.score.toString())
            }
        }
    }
    GengCard("全站首领") {
        ui.raid?.let { GengSmall("第 ${it.week} 周 · 生命 ${it.remainingHp}/${it.maxHp} · 全站伤害 ${it.damage}") }
    }
}

@Composable internal fun GengHandbook(onDismiss: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val pages = listOf(
        "开战" to "先在阵容排出 2 个前排、3 个后排。前排保护队伍，后排可以输出或治疗。进入主线后逐回合显示双方血量与战报；连续推图最多 20 关，可选观战或只看结果；普通胜利使用摘要，首领与战败完整展示。战败、异常或退出时停止。",
        "招募与成长" to "单抽 1 泡泡，十连 10 泡泡。重复角色变成碎片，传奇 60 抽保底，焦点角色 120 抽保底。升级消耗铜币与经验，可按云端预估连升最多 10 级；升星消耗专属碎片，装备和鱼灵改变战斗属性。手机摇一摇仅在开启并停留在招募页时生效。",
        "塔与首领" to "古塔逐层推进，通关后可以扫荡。试炼和电脑竞技按日结算次数，首领扣除全站共享生命。已解锁的主线首领也可以演练，演练不结算任何奖励。",
        "经营" to "挂机收益、每日任务、资源罐、补给和轮换活动分别领取。鱼灵池每次花费 1 珍珠；料理食材和社区菜园独立，下场开打才消耗。",
        "社区与存档" to "安卓与网页用同一社区账号和云存档。邮箱奖励需要主动领取，排行榜可以退出。只用局内资源，操作遇到网络错误时可核对原请求，不需要重复购买。"
    )
    val motion = rememberThemeMotionAllowed()
    LiquidDialog(onDismissRequest = onDismiss) {
        Text("摸鱼手册", style = MaterialTheme.typography.titleLarge)
        Crossfade(page, animationSpec = tween(if (motion) 170 else 0), label = "handbook page") { i ->
            Column(Modifier.fillMaxWidth().heightIn(min = 200.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("${pages[i].first} · ${i + 1}/${pages.size}", style = MaterialTheme.typography.titleSmall)
                Text(pages[i].second, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeepButton("上一页", { page-- }, Modifier.weight(1f), enabled = page > 0, isPrimary = false)
            DeepButton(if (page < pages.lastIndex) "下一页" else "合上手册",
                { if (page < pages.lastIndex) page++ else onDismiss() }, Modifier.weight(1f))
        }
    }
}
