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
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed

internal typealias GengAct = (String, JsonObject) -> Unit

@Composable internal fun GengCard(title: String, detail: String = "", content: @Composable ColumnScope.() -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    GengPlate(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GengMark(GengIcon.Jade, Modifier.size(13.dp), c.primary)
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.onSurface, fontWeight = FontWeight.Bold)
            }
            if (detail.isNotBlank()) GengSmall(detail)
            content()
        }
    }
}

@Composable internal fun GengSmall(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable internal fun GengChoices(choices: Map<String, String>, selected: String, onSelect: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        choices.forEach { (key, label) ->
            val chosen = key == selected
            Box(Modifier.heightIn(min = 42.dp).clip(GengButtonShape)
                .background(if (chosen) c.primaryContainer else c.surface)
                .border(1.dp, if (chosen) c.primary else c.outlineVariant, GengButtonShape)
                .clickable(role = Role.Tab) { onSelect(key) }.semantics { this.selected = chosen }
                .padding(horizontal = 13.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(label, style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                    color = if (chosen) c.onPrimaryContainer else c.onSurfaceVariant, maxLines = 1)
            }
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
                GengAction("返回社区", onBack, isPrimary = false)
                GengAction("已登录，重新连接", onRetry, enabled = !ui.busy, isPrimary = false)
            }
            else -> GengAction(if (ui.pending) "核对上次操作" else "重新加载", onRetry, enabled = !ui.busy)
        }
    }
}

/** The game wallet is a fixed HUD rather than a line of wrapping page text. */
@Composable internal fun GengWalletBar(view: GengView, compact: Boolean = false) {
    val w = view.wallet
    val colors = MaterialTheme.colorScheme
    val resources = listOf(Triple("铜币", w.coins, GengIcon.Coin), Triple("经验", w.experience, GengIcon.Exp),
        Triple("泡泡", w.tickets, GengIcon.Bubble), Triple("白玉", w.gems, GengIcon.Jade))
    val accents = listOf(colors.tertiary, colors.secondary, colors.primary, colors.secondary)
    Row(Modifier.fillMaxWidth().testTag("geng-wallet"), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        resources.forEachIndexed { i, (name, amount, mark) ->
            GengPlate(Modifier.weight(1f)) {
                if (compact) Row(Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)) {
                    GengMark(mark, Modifier.size(13.dp), accents[i])
                    Text("$name $amount", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                Column(Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        GengMark(mark, Modifier.size(13.dp), accents[i])
                        Text(name, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
                    }
                    Text(amount.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black,
                        color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                }
            }
        }
    }
}

/** Dedicated bottom navigation with game silhouettes, rather than community tabs. */
@Composable internal fun GengNavigation(page: String, onPage: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val equal = maxWidth >= 250.dp && fontScale <= 1.25f
        Row(Modifier.fillMaxWidth().then(if (equal) Modifier else Modifier.horizontalScroll(rememberScrollState())),
            horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            gengDestinations.forEach { destination ->
                val chosen = page == destination.key
                val shape = RoundedCornerShape(8.dp)
                Column(Modifier.then(if (equal) Modifier.weight(1f) else Modifier.widthIn(min = 68.dp))
                    .heightIn(min = 60.dp).clip(shape)
                    .background(if (chosen) colors.primaryContainer else colors.surface)
                    .border(1.dp, if (chosen) colors.primary else colors.outlineVariant, shape)
                    .clickable(role = Role.Tab) { onPage(destination.key) }
                    .semantics { selected = chosen }.testTag("geng-nav-${destination.key}")
                    .padding(horizontal = 4.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    GengMark(destination.icon, Modifier.size(21.dp), if (chosen) colors.onPrimaryContainer else colors.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(destination.title, style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (chosen) FontWeight.Black else FontWeight.Medium,
                        color = if (chosen) colors.onPrimaryContainer else colors.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

@Composable internal fun GengMeter(done: Int, target: Int, modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.secondary) {
    val c = MaterialTheme.colorScheme
    LinearProgressIndicator(progress = { gengProgress(done,target) },
        modifier = modifier.height(6.dp).clip(RoundedCornerShape(3.dp)), color = accent, trackColor = c.outlineVariant)
}

/** Existing packaged yard and actual featured character form a real recruit scene. */
@Composable internal fun GengRecruitShrine(view: GengView) {
    val art = rememberGengYard()
    Box(Modifier.fillMaxWidth().heightIn(min = 138.dp).clip(GengPlateShape)
        .background(Color(0xFF172B32)).border(1.dp, Color(0xFFB89756), GengPlateShape)) {
        art?.let { Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xEE17272F), Color(0x5517272F), Color(0xBB17272F)))))
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                GengMark(GengIcon.Recruit, Modifier.size(25.dp), Color(0xFFF0CC7C))
                Text("泡泡祭坛", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = Color(0xFFFFE9B2))
                Text(view.pity.featuredName ?: "招募新的伙伴", style = MaterialTheme.typography.titleSmall, color = Color(0xFFE5EEDF))
                Text("焦点保底剩余 ${view.pity.remainingFeatured} 抽", style = MaterialTheme.typography.labelMedium, color = Color(0xFFCADBD5))
            }
            view.pity.featuredId?.let { GengPortrait(it, Modifier.size(94.dp)) }
            if (view.pity.featuredId == null) GengMark(GengIcon.Bubble, Modifier.size(75.dp), Color(0xFF8CD7CE))
        }
    }
}

private data class GengContinuousLease(val run: GengNextRun, val ticket: Long)

@Composable internal fun GengCampaignPage(
    ui: GengBrawlUiState, view: GengView, active: Boolean, enabled: Boolean, vm: GengBrawlViewModel,
) {
    var mode by rememberSaveable { mutableStateOf("story") }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val runGate = remember(lifecycle, ui.accountId) { GengContinuousRunGate() }
    var continuous by remember(lifecycle, ui.accountId) { mutableStateOf<GengContinuousLease?>(null) }
    var resumed by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    // UpdatedState covers navigation changes even while an older delay is alive.
    val currentActive by rememberUpdatedState(active)
    val currentEnabled by rememberUpdatedState(enabled && !view.offlineAuto.flag("active"))
    fun stopContinuous() { runGate.stop(); continuous = null }
    DisposableEffect(lifecycle, runGate) {
        val observer = LifecycleEventObserver { _, event ->
            // ON_PAUSE is synchronous on main, even if a quick resume would
            // coalesce both state changes before Compose has recomposed.
            resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && event != Lifecycle.Event.ON_PAUSE
            if (!resumed) stopContinuous()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            runGate.stop() // Never cancel the already-persisted mutation in vm.
        }
    }
    var practiceStage by rememberSaveable { mutableStateOf<Int?>(null) }
    var fast by rememberSaveable { mutableStateOf(false) }
    var summaryOnly by rememberSaveable { mutableStateOf(false) }
    var practiceMeal by rememberSaveable { mutableStateOf("none") }
    val m = view.mode.field(mode)
    val motion = rememberThemeMotionAllowed()
    val action: GengAct = vm::action
    fun startBattle(lease: GengContinuousLease? = null): Boolean {
        val auto = lease != null
        if (lease != null && !runGate.permits(
                lease.ticket, currentActive,
                lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),
                currentEnabled && vm.state.value.readyForContinuousBattle(ui.accountId, lease.run.startRevision),
            )) return false
        val fields = buildJsonObject {
            put("mode", lease?.run?.mode ?: mode)
            if (auto) put("meal", JsonNull)
        }
        if (auto && lease?.run?.mode == "story" && summaryOnly) vm.battleSummary(fields) else action("battle", fields)
        return true
    }
    // Cancelling this delay/lease only stops future auto-submissions. The
    // ViewModel writeJob is independent and keeps its persisted request ID.
    LaunchedEffect(active, resumed, enabled, ui.busy, ui.loading, ui.pending, ui.error,
        ui.snapshot?.revision, ui.battle, continuous, motion, fast) {
        val lease = continuous ?: return@LaunchedEffect
        val queue = lease.run
        when {
            !active || !resumed || ui.error != null -> stopContinuous()
            ui.busy || ui.loading || ui.pending || !enabled -> Unit
            (ui.snapshot?.revision ?: 0) <= queue.startRevision -> Unit
            else -> {
                val next = queue.afterBattle(ui.snapshot, ui.battle)
                if (next == null) stopContinuous() else {
                    val playbackMs = if (ui.battle.flag("summaryOnly")) 500L else if (!motion) 850L else
                        (ui.battle.rows("frames").size * if (fast) 90L else 155L).coerceAtLeast(850L)
                    delay(playbackMs + 150L)
                    // A pause, stop, account change or new run during playback
                    // may invalidate the old continuation even before recomposition.
                    if (continuous !== lease) return@LaunchedEffect
                    val advance = lease.copy(run = next)
                    if (!startBattle(advance)) stopContinuous()
                    else continuous = advance
                }
            }
        }
    }
    LaunchedEffect(active, mode, ui.snapshot?.revision) {
        if (active && mode == "raid") vm.refreshRaid()
    }
    val choices = expansionBattleModes(view)
    GengChoices(choices, mode) { stopContinuous(); practiceStage = null; mode = it }
    if (mode !in gengModes) {
        when (mode) {
            "offline" -> GengOfflinePanel(view, enabled, action, { vm.refresh() })
            else -> GengExpansionChallenge(mode, view, enabled, action)
        }
        LaunchedEffect(active, mode) {
            if (active && mode == "offline") vm.refresh(force = false)
        }
        return
    }
    val battleEnabled = enabled && !view.offlineAuto.flag("active")
    if (!battleEnabled && view.offlineAuto.flag("active")) {
        GengCard("离线推图进行中", "服务器会保护当前阵容，不同时开启其他挑战。") {
            GengAction("查看离线推图", { stopContinuous(); mode = "offline" }, isPrimary = false)
        }
    }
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
    GengPlate(Modifier.fillMaxWidth(), highlighted = true) {
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(44.dp).clip(GengButtonShape).background(palette.surfaceVariant), contentAlignment = Alignment.Center) {
                GengMark(if (mode == "raid") GengIcon.Crown else GengIcon.Battle, Modifier.size(29.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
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
            GengRaidContribution(it)
            LinearProgressIndicator(progress = { (it.remainingHp.toFloat() / it.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        }
        if (view.team.none { it != null }) GengSmall("还没有上阵角色。先到「阵容」安排队伍。")
        val raidReady = mode != "raid" || ui.raid?.mayChallenge() == true
        if (continuous == null) {
            GengAction("开始战斗", { practiceStage = null; startBattle() }, enabled = battleEnabled && m.flag("available") && raidReady)

        } else {
            GengSmall("连续作战最多还会尝试 ${continuous?.run?.remaining ?: 0} 场，战败、离开或切到后台时停止。")
            GengAction("停止连续作战", { stopContinuous() }, isPrimary = false)
        }
        val meal = view.farm.rows("choices").find { it.value("id") == view.farm.value("selected") }
        meal?.let { GengSmall("下场料理：${it.value("name")}") }
    }
    }
    val practice = ui.practice.field("battle")
    val battle = if (practiceStage != null) practice else (ui.battle ?: view.lastBattle).takeIf { it.value("mode") == mode }
    val playback = if (practiceStage != null) practice else ui.battle.takeIf { it.value("mode") == mode }
    if (ui.practiceLoading && practiceStage != null) GengSmall("正在演练，不消耗资源…")
    if (practiceStage != null) (ui.practiceError ?: ui.practice.gengIdentity("message"))?.let { GengSmall(it) }
    if (battle.flag("summaryOnly")) {
        GengCard("普通关结算 · 第 ${battle.number("stage")} 关", "已获胜 · 仅显示结算") {
            GengBattleResult(battle)
            GengSmall(battle.value("message").ifBlank { "本关已完成。" })
            GengSmall("共 ${battle.number("rounds")} 回合")
            val reward = battle.field("rewards").gengPoints()
            if (reward.isNotBlank()) GengSmall("战利品 · $reward")
            GengAction("查看最近完整战报", vm::loadRecentBattle,
                enabled = enabled && continuous == null, isPrimary = false)
        }
    } else {
        GengBattleboard(view, battle, playback != null && motion, fast)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GengAction(if (fast) "回放 ×2" else "回放 ×1", { fast = !fast }, Modifier.weight(1f), isPrimary = false)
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
        GengAction(if (mode == "story") "连续推图 · 最多 20 关" else "连续爬塔 · 最多 20 层", {
            if (continuous == null) {
                val ticket = runGate.begin(currentActive,
                    lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
                if (ticket != null) {
                    practiceStage = null
                    val first = GengContinuousLease(GengNextRun(mode, view.revision, 20), ticket)
                    if (startBattle(first)) continuous = first else stopContinuous()
                }
            }
        }, enabled = battleEnabled && resumed && active && m.flag("available"), isPrimary = false)
        val sweepReady = if (mode == "tower") !view.daily.flag("towerSweep") else view.wallet.sweeps > 0
        GengAction("扫荡", { action("sweep", buildJsonObject { put("mode", mode) }) },
            enabled = battleEnabled && stage > 1 && sweepReady, isPrimary = false)
    }
    if (mode == "story") {
        val first = if (stage <= 0) 1 else ((stage - 1) / 10) * 10 + 1
        GengCard("战线进度", "第 ${(first + 9) / 10} 章 · 已通过 ${view.records.number("storyCleared")} 关") {
            val passed = view.records.number("storyCleared")
            GengStageTrack(first, stage, passed)
            GengSmall("每章最后一关为首领战。")
        }
    }
    if (mode == "story" && view.bossPractice.isNotEmpty()) {
        var showPractice by rememberSaveable { mutableStateOf(false) }
        GengCard("首领回放演练", "不计入主线进度，也不会消耗资源。") {
            GengAction(if (showPractice) "收起首领" else "展开首领", { showPractice = !showPractice }, isPrimary = false)
            if (showPractice) GengChoices(linkedMapOf("none" to "无料理", "shield" to "青菜护盾", "haste" to "果盘提速", "ward" to "鱼汤护心"),
                practiceMeal) { practiceMeal = it }
            if (showPractice) view.bossPractice.forEach { gate ->
                val n = gate.number("stage")
                GengAction("第 $n 关 · ${gate.value("name").ifBlank { "首领" }}", {
                    practiceStage = n
                    vm.practice(n, practiceMeal.takeUnless { it == "none" })
                }, enabled = enabled && continuous == null && !ui.practiceLoading && gate.flag("available"), isPrimary = false)
                if (gate.value("hint").isNotBlank()) GengSmall(gate.value("hint"))
            }
        }
    }
}

@Composable private fun GengStageTrack(first: Int, current: Int, passed: Int) {
    val c = MaterialTheme.colorScheme
    for (row in listOf(first until first + 5, first + 5 until first + 10)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            row.forEach { number ->
                val cleared = number <= passed
                val selected = number == current
                val boss = number % 10 == 0
                Column(Modifier.weight(1f).heightIn(min = 50.dp).clip(GengButtonShape)
                    .background(if (selected) c.primaryContainer else c.surfaceVariant)
                    .border(1.dp, if (selected) c.primary else c.outlineVariant, GengButtonShape)
                    .padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    GengMark(if (boss) GengIcon.Crown else if (cleared) GengIcon.Star else GengIcon.Shield,
                        Modifier.size(17.dp), if (selected || boss) c.primary else if (cleared) c.secondary else c.outline)
                    Text(number.toString(), style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Black else FontWeight.Normal,
                        color = if (selected) c.onPrimaryContainer else c.onSurfaceVariant)
                }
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
    Column(Modifier.fillMaxWidth().clip(arenaShape).background(colors.surface)
        .border(1.dp, colors.outlineVariant, arenaShape),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            GengMark(GengIcon.Battle, Modifier.size(19.dp))
            Spacer(Modifier.width(7.dp))
            Text("战斗现场", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
            val round = frame?.number("round") ?: battle.number("rounds")
            Text(if (battle == null) "备战" else "回合 $round", style = MaterialTheme.typography.labelMedium,
                color = colors.onPrimaryContainer, modifier = Modifier.clip(RoundedCornerShape(5.dp))
                    .background(colors.primaryContainer).padding(horizontal = 6.dp, vertical = 4.dp))
        }
        Box(Modifier.fillMaxWidth().clip(arenaShape).testTag("geng-battle-arena")) {
            art?.let { Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(
                Color(0xB814232A), Color(0x4014232A), Color(0xC614232A))))
                .padding(horizontal = 8.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                // Four fixed rows retain their geometry before the first round, for missing/dead slots,
                // and after settlement. Signed server cue slots identify the actual attack, not guessed heroes.
                GengBattleLine("敌方 · 后排", 2..4, -1, frame.array("foe"), emptyList(), cue)
                GengBattleLine("敌方 · 前排", 0..1, -1, frame.array("foe"), emptyList(), cue)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(Modifier.weight(1f), color = Color(0xFFBFA56A))
                    GengMark(GengIcon.Battle, Modifier.size(19.dp), Color(0xFFF4D68F))
                    Text("VS", fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFF4D68F))
                    HorizontalDivider(Modifier.weight(1f), color = Color(0xFFBFA56A))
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
            GengAction("跳到结算", { index = frames.lastIndex }, isPrimary = false)
        } else battle?.let {
            GengBattleResult(it)
            Text(it.value("message"), style = MaterialTheme.typography.titleSmall)
            val prize = it.field("rewards").gengPoints()
            if (prize.isNotEmpty()) GengSmall("战利品 · $prize")
            val raid = it.number("raidAppliedDamage")
            if (raid > 0) GengSmall("全站首领实际扣血 · $raid")
            var logs by remember(battle) { mutableStateOf(false) }
            if (it.labels("log").isNotEmpty()) {
                GengAction(if (logs) "收起战报" else "展开战报", { logs = !logs }, isPrimary = false)
                if (logs) it.labels("log").takeLast(30).forEach { line -> GengSmall(line) }
            }
        } ?: GengSmall("安排阵容后开始战斗，逐回合查看状态。")
        }
    }
}

@Composable private fun GengBattleResult(battle: JsonObject?) {
    val c = MaterialTheme.colorScheme
    val result = (battle?.get("won") as? JsonPrimitive)?.booleanOrNull
    val accent = when (result) { true -> c.primary; false -> c.error; null -> c.secondary }
    val label = when (result) { true -> "战斗胜利"; false -> "战斗结束 · 惜败"; null -> "战斗结算" }
    GengPlate(Modifier.fillMaxWidth(), highlighted = result == true) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GengMark(if (result == true) GengIcon.Crown else GengIcon.Shield, Modifier.size(33.dp), accent)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = accent)
                GengSmall("回合 ${battle.number("rounds")}" +
                    (battle.gengIdentity("enemyName")?.let { " · $it" } ?: ""))
            }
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
    val battleGold = Color(0xFFF4D68F)
    val battleRed = Color(0xFFFFA692)
    val battleInk = Color(0xFFF5EEDF)
    val battleSoft = Color(0xFFBFD1C8)
    val battleTrack = Color(0xFF3B5456)
    Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
        color = if (side < 0) battleRed else battleGold, maxLines = 1)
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
                targeted -> battleRed
                attacking -> battleGold
                shield > 0 -> Color(0xFFA5E2F2)
                else -> battleTrack
            }
            Column(Modifier.weight(1f).clip(DeepCorners.Media)
                .background(Color(0xAE14232A))
                .border(1.dp, color.copy(alpha = if (attacking || targeted || shield > 0) .92f else .50f), DeepCorners.Media)
                .padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // Scale only the sprite on a real server cue; arena geometry and hit boxes never move.
                val spriteScale by animateFloatAsState(
                    if (attacking) 1.10f else if (targeted) .94f else 1f,
                    tween(if (motion) 100 else 0), label = "battle sprite")
                Box(Modifier.size(47.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.matchParentSize()) {
                        drawOval(Color(0xC830514D), topLeft = Offset(size.width * .10f, size.height * .75f),
                            size = androidx.compose.ui.geometry.Size(size.width * .80f, size.height * .21f))
                    }
                    if (actor != null) GengBattlePortrait(actor.value("id"), name, actor.value("role"),
                        Modifier.matchParentSize().graphicsLayer {
                            scaleX = spriteScale; scaleY = spriteScale
                            alpha = if (hpValue > 0) 1f else .42f
                        })
                    else if (hero != null) GengPortrait(hero.id, Modifier.matchParentSize())
                    else GengMark(GengIcon.Shield, Modifier.size(16.dp), battleTrack)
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
                    Text(name, style = MaterialTheme.typography.labelSmall, color = battleInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                LinearProgressIndicator(progress = { hp }, modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = if (side < 0) battleRed else Color(0xFF7ED7A2), trackColor = battleTrack)
                Box(Modifier.fillMaxWidth().height(lineHeight), contentAlignment = Alignment.Center) {
                    Text(if (actor != null || hero != null) "$hpValue/$maxHp" else "—",
                        style = MaterialTheme.typography.labelSmall, color = battleSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        color = if (!attacking && !targeted && shield == 0) battleSoft else color,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable internal fun GengTeamPage(view: GengView, enabled: Boolean, action: GengAct) {
    var spot by rememberSaveable { mutableStateOf<Int?>(null) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var gallery by rememberSaveable { mutableStateOf(true) }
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
    val dispatched = view.dispatchedHeroes()
    val bounds = remember { mutableStateMapOf<Int, androidx.compose.ui.geometry.Rect>() }
    val freshAction by rememberUpdatedState(action)
    var dragged by remember { mutableStateOf<Int?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var dragStart by remember { mutableStateOf(Offset.Zero) }
    val destination = dragged?.let { source -> bounds.entries.firstOrNull { (index, rect) ->
        index != source && rect.contains(dragStart + dragDelta)
    }?.key }

    val selected = view.owned.find { it.id == chosen }
    GengSectionHero("伙伴营地", "已上阵 ${view.team.count { it != null }}/5 · 队伍战力 ${members.filterNotNull().sumOf { it.power.toLong() }}", GengIcon.Team, "FORMATION")
    GengCard("我的阵容", "前排 2 位、后排 3 位。长按拖动换位，也可以点位置后选择角色。") {
        if (view.offlineAuto.flag("active")) GengSmall("离线推图期间阵容与培养暂锁定，先到战斗页结算。")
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
                    Surface(Modifier.weight(1f).heightIn(min = 100.dp)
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
                        Column(Modifier.fillMaxWidth().border(1.dp, if (spot == index || destination == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, DeepCorners.Media).padding(5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("0${index + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (hero != null) GengPortrait(hero.id, Modifier.size(56.dp)) else GengMark(GengIcon.Shield, Modifier.size(56.dp), MaterialTheme.colorScheme.outline)
                            Text(hero?.name ?: "空位", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        val target = spot
        if (target != null) {
            GengSmall("正在调整 ${if (target < 2) "前排" else "后排"} · ${target + 1} 号位")
            GengAction("撤下角色", {
                action("team", buildJsonObject { put("slot", target); put("id", JsonNull) }); spot = null
            }, enabled = enabled && members.getOrNull(target) != null, isPrimary = false)
            GengAction("完成调整", { spot = null }, isPrimary = false)
        }
    }
    GengCard("预设阵容", "可保存三套；套用不会修改预设本身。") {
        (0..2).forEach { idx ->
            val stored = view.presets.getOrNull(idx)
            GengSmall("${idx + 1} 号阵容 · ${stored?.count { it != null }?.let { "$it 位角色" } ?: "未保存"}")
            val args = buildJsonObject { put("slot", idx) }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                GengAction("保存", { action("preset_save", args) }, Modifier.weight(1f), enabled && view.team.any { it != null }, isPrimary = false)
                GengAction("套用", { action("preset_load", args) }, Modifier.weight(1f), enabled && stored != null && stored.none { it != null && it in dispatched }, isPrimary = false)
                GengAction("清空", { action("preset_clear", args) }, Modifier.weight(1f), enabled && stored != null, isPrimary = false)
            }
        }
    }
    GengCard("梗灵图鉴 · ${view.collection.number("count")}/${view.collection.number("total")}", "收集同阵营以及达成图鉴目标可以得到属性加成。") {
        GengMeter(view.collection.number("count"), view.collection.number("total"), Modifier.fillMaxWidth())
        view.collection.rows("bonuses").forEach { GengSmall("${it.number("goal")} 位 · ${it.value("label")}${if (it.flag("unlocked")) "（已解锁）" else ""}") }
        view.collection.rows("factions").forEach { GengSmall("${gengFactions[it.value("id")] ?: it.value("id")} · ${it.number("count")}/${it.number("goal")}") }
        GengAction(if (gallery) "收起已拥有" else "查看已拥有", { gallery = !gallery }, isPrimary = false)
        if (gallery) {
            val ownedById = remember(view.owned) { view.owned.associateBy { it.id } }
            val source = if (showAll && spot == null && catalog.isNotEmpty())
                catalog.map { ownedById[it.id] ?: it } else view.owned
            if (spot == null && catalog.isNotEmpty()) GengChoices(linkedMapOf("owned" to "已拥有", "all" to "全部图鉴"),
                if (showAll) "all" else "owned") { showAll = it == "all"; heroPage = 0 }
            val maxPage = ((source.size - 1).coerceAtLeast(0)) / 10
            val page = heroPage.coerceIn(0, maxPage)
            if (source.isEmpty()) GengSmall("还没有收录角色。")
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 340.dp && LocalDensity.current.fontScale <= 1.15f) 3 else if (maxWidth >= 210.dp && LocalDensity.current.fontScale <= 1.35f) 2 else 1
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    source.drop(page * 10).take(10).chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            row.forEach { hero ->
                                val owned = hero.id in ownedById
                                GengCollectionTile(hero, owned, Modifier.weight(1f), enabled && owned && (spot == null || hero.id !in dispatched),
                                    if (hero.id in dispatched) "远征中" else if (spot != null) "上阵" else "培养") {
                                    val target = spot
                                    if (target != null) {
                                        if (view.team.getOrNull(target) != hero.id) action("team", buildJsonObject { put("slot", target); put("id", hero.id) })
                                        spot = null
                                    } else chosen = hero.id
                                }
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            if (maxPage > 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GengAction("上一页", { heroPage = page - 1 }, Modifier.weight(1f), enabled = page > 0, isPrimary = false)
                GengSmall("${page + 1} / ${maxPage + 1}")
                GengAction("下一页", { heroPage = page + 1 }, Modifier.weight(1f), enabled = page < maxPage, isPrimary = false)
            }
        }
    }
    selected?.let { hero -> GengHeroGrowth(hero, view, enabled, action, onClose = { chosen = null }) }
}

@Composable private fun GengCollectionTile(hero: GengHero, owned: Boolean, modifier: Modifier,
    enabled: Boolean, actionLabel: String, onClick: () -> Unit) {
    val accent = gengRarityAccent(hero.rarity)
    val ink = Color(0xFFF0E6D1)
    Box(modifier.fillMaxWidth().clip(GengPlateShape)
        .background(Brush.verticalGradient(listOf(Color(0xFF29424A), Color(0xFF14252C))))
        .border(1.dp, if (owned) accent.copy(alpha = .78f) else Color(0xFF596D68), GengPlateShape)
        .clickable(enabled = enabled, role = Role.Button, onClickLabel = actionLabel, onClick = onClick)) {
        Column(Modifier.fillMaxWidth().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(hero.rarity, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Black)
                GengMark(if (owned) GengIcon.Star else GengIcon.Shield, Modifier.size(13.dp), accent)
            }
            GengPortrait(hero.id, Modifier.size(72.dp).graphicsLayer { alpha = if (owned) 1f else .48f })
            Text(hero.name, color = ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(gengRoles[hero.role] ?: hero.role, color = Color(0xFFC1D1C8), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            Text(if (owned) "Lv.${hero.level} · ${hero.stars} 星" else "未收录",
                color = if (owned) accent else Color(0xFFC1D1C8), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            if (!owned) Text(hero.skillName.ifBlank { hero.description }, color = Color(0xFFC1D1C8),
                style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            else Text(actionLabel, color = accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable private fun GengHeroGrowth(hero: GengHero, view: GengView, enabled: Boolean, action: GengAct, onClose: () -> Unit) {
    var confirm by remember(hero.id) { mutableStateOf<Pair<String, String>?>(null) }
    fun apply(type: String, slot: String? = null, spirit: JsonElement? = null, levels: Int? = null) = action(type, buildJsonObject {
        put("id", hero.id); if (slot != null) put("slot", slot); if (spirit != null) put("spirit", spirit)
        if (type == "upgrade" && levels == 10) put("count", 10)
    })
    GengDialog(onDismissRequest = onClose) {
        val colors = MaterialTheme.colorScheme
        Box(Modifier.fillMaxWidth().clip(GengPlateShape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF152A32), Color(0xFF35464A))))
            .border(1.dp, gengRarityAccent(hero.rarity), GengPlateShape)) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GengPortrait(hero.id, Modifier.size(92.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(hero.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = Color(0xFFF4EAD7))
                    Text("${hero.rarity} · Lv.${hero.level} · ${hero.stars} 星", color = gengRarityAccent(hero.rarity), fontWeight = FontWeight.Bold)
                    Text("战力 ${hero.power}", color = Color(0xFFE6CE92), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(Triple("生命", hero.hp, GengIcon.Shield), Triple("攻击",hero.attack,GengIcon.Battle), Triple("防御",hero.defense,GengIcon.Gear)).forEach { (label, amount, mark) ->
                GengPlate(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxWidth().padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        GengMark(mark, Modifier.size(18.dp))
                        GengSmall(label)
                        Text(amount.toString(), color = colors.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        GengSmall("${hero.skillName} · ${hero.description}")
        if (hero.upgradeCost.gengPoints().isNotEmpty()) GengSmall("升 1 级：${hero.upgradeCost.gengPoints()}")
        val batch = hero.affordableUpgradeBatch(view.wallet)
        // One server-authoritative batch, never ten independent mutations.
        batch?.let { GengSmall("连升 ${it.count} 级至 Lv.${it.targetLevel} · ${it.cost.gengPoints()}") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GengAction("升 1 级", { apply("upgrade") }, Modifier.weight(1f), enabled = enabled && hero.canUpgrade, isPrimary = false)
            GengAction("连升 10 级", { apply("upgrade", levels = 10) }, Modifier.weight(1.25f),
                enabled = enabled && batch != null)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        GengSmall("专属碎片 ${hero.shards}/${hero.starCost} · 万能碎碎 ${view.wallet.fragments}")
        GengMeter(hero.shards, hero.starCost, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primary)

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GengAction("升星", { apply("star") }, Modifier.weight(1f), enabled && hero.canStar, isPrimary = false)
            GengAction("兑换碎片", { confirm = "shard_exchange" to "用 10 个万能碎碎换成 10 份${hero.name}碎片？" },
                Modifier.weight(1f), enabled && hero.stars < 5 && view.wallet.fragments >= 10, isPrimary = false)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("装备与本命", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        gengSlots.forEach { (slot, label) ->
            if (slot != "signature" || hero.rarity in setOf("SSR", "SP")) {
                val lv = hero.gear?.get(slot) ?: 0
                val cost = hero.gearCosts[slot].gengPoints()
                if (slot == "signature")
                    GengSmall(listOf(hero.signature.value("name"), hero.signature.value("detail"), hero.signature.value("description")).filter(String::isNotBlank).distinct().joinToString(" · "))
                GengAction("$label · " + if (lv > 0) "+$lv" else "未装备", {
                    confirm = (if (lv == 0) "equip" else "gear_upgrade") to slot
                }, enabled = enabled && lv < 15 && (lv > 0 || if (slot == "signature") view.wallet.essence > 0 else view.wallet.gear > 0), isPrimary = false)
                if (lv in 1..14 && cost.isNotBlank()) GengSmall("强化：$cost")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        GengTacticalGear(hero, view, enabled, action)
        Text("鱼灵", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (hero.fishSpiritId != null) GengAction("卸下鱼灵", { apply("fish_equip", spirit = JsonNull) }, enabled = enabled, isPrimary = false)
        view.fish.rows("spirits").filter { it.number("available") > 0 && (!it.flag("spOnly") || hero.rarity == "SP") }.forEach { row ->
            GengAction("${row.value("name")} · 余 ${row.number("available")}", {
                apply("fish_equip", spirit = JsonPrimitive(row.value("id")))
            }, enabled = enabled && hero.fishSpiritId != row.value("id"), isPrimary = false)
        }
        GengAction("关闭培养详情", onClose, isPrimary = false)
    }
    confirm?.let { (type, arg) ->
        val lv = hero.gear?.get(arg) ?: 0
        val message = if (type == "shard_exchange") arg else "${gengSlots[arg]} · " + if (lv == 0) "消耗 1 ${if (arg == "signature") "本命结晶" else "装备件"}。" else hero.gearCosts[arg].gengPoints()
        GengDialog(onDismissRequest = { confirm = null }) {
            Text("确认培养", style = MaterialTheme.typography.titleLarge)
            Text(message)
            GengDialogButton("确认", true, onClick = { if (enabled) apply(type, arg.takeIf { type != "shard_exchange" }); confirm = null })
            GengDialogButton("取消", false, onClick = { confirm = null })
        }
    }
}

@Composable internal fun GengOperationsPage(view: GengView, enabled: Boolean, action: GengAct, refresh: () -> Unit = {}) {
    var page by rememberSaveable { mutableStateOf("daily") }
    fun issue(type: String, id: String) = action(type, buildJsonObject { put("id", id) })
    GengSectionHero("冒险营地", when (page) {
        "expedition" -> "放置远征 · 闲置伙伴自动探索"
        "newbie" -> "七日成长 · 逐步领取养成材料"
        "cosmetics" -> "收藏与外观 · 不影响战力"
        "jars" -> "资源罐 · 已放置 ${view.jars.count { it.flag("placed") }} 个"
        "farm" -> "独立食材与战前料理"
        "fish" -> "今日剩余 ${view.fish.number("left")} 竿"
        "shop" -> "距离补给刷新约 ${(view.shopRefreshSeconds + 59) / 60} 分钟"
        else -> "今日任务 · ${view.daily.rows("objectives").count { it.flag("claimed") }} / ${view.daily.rows("objectives").size}"
    }, when (page) {
        "jars" -> GengIcon.Jar; "farm" -> GengIcon.Food; "fish" -> GengIcon.Fish; "shop" -> GengIcon.Shop; else -> GengIcon.Quest
    }, "CAMP")
    val choices = expansionCampModes(view)
    LaunchedEffect(page) { if (page == "expedition") refresh() }
    GengChoices(choices, page) { page = it }
    when (page) {
        "expedition" -> GengCampPanel(view, enabled, action, refresh)
        "newbie" -> GengNewbiePanel(view, enabled, action)
        "cosmetics" -> GengCosmeticsPanel(view, enabled, action)
        "daily" -> {
            GengCard("每日签到", "本游戏独立签到 · 已累计 ${view.daily.number("checkinCount")} 天") {
                GengAction(if (view.daily.flag("checkedIn")) "今日已签到" else "签到", { action("checkin", buildJsonObject {}) }, enabled = enabled && !view.daily.flag("checkedIn"))
            }
            GengCard("挂机收益", "最多累计 ${view.idle.number("capSeconds") / 3600} 小时。") {
                GengMeter(view.idle.number("seconds"), view.idle.number("capSeconds"), Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(Triple("铜币", view.idle.number("coins"), GengIcon.Coin),
                        Triple("经验", view.idle.number("experience"), GengIcon.Exp),
                        Triple("泡泡", view.idle.number("tickets"), GengIcon.Bubble)).forEach { (label, amount, icon) ->
                        GengPlate(Modifier.weight(1f)) {
                            Column(Modifier.fillMaxWidth().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                GengMark(icon, Modifier.size(21.dp))
                                Text(amount.toString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                                GengSmall(label)
                            }
                        }
                    }
                }
                GengSmall("已累积 ${view.idle.number("seconds") / 60} 分钟")
                GengAction("领取挂机收益", { action("idle_claim", buildJsonObject {}) }, enabled = enabled && view.idle.flag("ready"))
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
                GengAction("领取当前档", { action("weekly_claim", buildJsonObject {}) }, enabled = enabled && view.weekly.flag("ready"))
            }
            GengCard("成就") { view.achievements.forEach { row -> GengReward(row, "name", enabled) { issue("achievement_claim", row.value("id")) } } }
            GengCard("里程碑伙伴") { view.fixed.forEach { row -> GengReward(row, "hero", enabled && !view.offlineAuto.flag("active")) { issue("claim_hero", row.value("id")) } } }
        }
        "jars" -> {
            view.jars.forEach { row ->
                GengCard(row.value("name"), row.value("description")) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        GengCampJar(row)
                        Column(Modifier.weight(1f)) {
                    if (!row.flag("unlocked")) GengSmall("通关第 ${row.number("unlockStage")} 关后解锁")
                    if (row.flag("placed")) GengSmall("已攒 ${row.number("cycles")} 轮" + if (row.flag("full")) " · 已满" else " · 下轮约 ${(row.number("secondsLeft") + 59) / 60} 分钟")
                        }
                    }
                    GengAction(if (row.flag("placed")) "收取 · ${row.field("available").gengPoints()}" else "放置资源罐", {
                        issue(if (row.flag("placed")) "jar_collect" else "jar_place", row.value("id"))
                    }, enabled = enabled && row.flag("unlocked") && (!row.flag("placed") || row.flag("collectReady")))
                }
            }
        }
        "farm" -> {
            GengCard("独立食材篮", "食材与社区菜园分开；每种料理当天第一份免费。") {
                val stock = view.farm.field("ingredients")
                GengSmall("蔬菜 ${stock.number("vegetable")} · 水果 ${stock.number("fruit")} · 鱼食材 ${stock.number("fish")}")
                GengAction("补菜篮", { action("farm_harvest", buildJsonObject {}) }, enabled = enabled && view.farm.flag("harvestReady"))
                if (!view.farm.flag("harvestReady")) GengSmall("约 ${(view.farm.number("harvestSeconds") + 59) / 60} 分钟后可再次领取。")
            }
            GengCard("战前料理", "下场战斗实际开打才消耗；可以不带料理。") {
                view.farm.rows("choices").forEach { row ->
                    val id = row.value("id")
                    val selected = view.farm.value("selected") == id
                    GengSmall(listOf(row.value("detail"), row.value("description"), if (row.flag("free")) "首份免费" else "消耗 1 食材").filter(String::isNotBlank).joinToString(" · "))
                    GengAction(row.value("name") + if (selected) " · 已选" else "", {
                        action("farm", buildJsonObject { put("meal", id) })
                    }, enabled = enabled && row.flag("available") && !selected, isPrimary = false)
                }
                if (view.farm.value("selected").isNotBlank())
                    GengAction("不带料理", { action("farm", buildJsonObject { put("meal", JsonNull) }) }, enabled = enabled, isPrimary = false)
            }
        }
        "fish" -> {
            GengCard("鱼灵池", "每次 1 珍珠，今日剩余 ${view.fish.number("left")} 次 · 珍珠余额 ${view.wallet.pearls}") {
                GengFishingScene()
                GengAction("抛竿", { action("fish", buildJsonObject {}) }, enabled = enabled && view.fish.number("left") > 0 && view.wallet.pearls > 0)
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
                    GengPlate(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                GengMark(GengIcon.Chest, Modifier.size(34.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(row.value("name"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    GengSmall(row.value("detail"))
                                }
                                GengSmall("余 ${row.number("left").coerceAtLeast(0)}")
                            }
                            GengAction(if (row.number("left") <= 0) "已售罄" else "${row.number("cost")} ${row.value("currencyName")} 兑换", {
                                issue("shop_buy", row.value("id"))
                            }, enabled = enabled && row.flag("available"), isPrimary = row.flag("available"))
                        }
                    }
                }
            }
            GengCard("宝箱与脆片", "脆片余额 ${view.wallet.crisps}") {
                view.chests.forEach { row ->
                    GengAction("打开${row.value("name")}（${row.number("count")}）", {
                        action("chest", buildJsonObject { put("kind", row.value("id")) })
                    }, enabled = enabled && row.number("count") > 0, isPrimary = false)
                }
                GengAction("${view.crispsExchange.number("cost")} 脆片换 1 白玉", { action("crisps_exchange", buildJsonObject {}) },
                    enabled = enabled && view.crispsExchange.flag("available"), isPrimary = false)
            }
        }
    }
}

@Composable private fun GengCampJar(row: JsonObject) {
    val c = MaterialTheme.colorScheme
    val fill = if (!row.flag("unlocked")) c.outline else if (row.flag("full")) c.primary else c.secondary
    Box(Modifier.size(70.dp, 84.dp).clip(GengPlateShape).background(c.surfaceVariant),
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(54.dp, 68.dp)) {
            val w = size.width; val h = size.height
            drawRoundRect(fill.copy(alpha = .30f), Offset(w*.20f,h*.20f), androidx.compose.ui.geometry.Size(w*.60f,h*.73f),
                androidx.compose.ui.geometry.CornerRadius(w*.15f))
            drawRoundRect(fill, Offset(w*.23f,h*.36f), androidx.compose.ui.geometry.Size(w*.54f,h*.53f),
                androidx.compose.ui.geometry.CornerRadius(w*.12f))
            drawRoundRect(Color(0xFFB89155), Offset(w*.15f,h*.08f), androidx.compose.ui.geometry.Size(w*.70f,h*.17f),
                androidx.compose.ui.geometry.CornerRadius(w*.06f))
            drawLine(Color.White.copy(alpha=.4f), Offset(w*.29f,h*.28f),Offset(w*.29f,h*.78f),w*.06f,StrokeCap.Round)
        }
        GengMark(if (row.flag("unlocked")) GengIcon.Jar else GengIcon.Shield, Modifier.size(26.dp), c.onSurface)
    }
}

@Composable private fun GengFishingScene() {
    Canvas(Modifier.fillMaxWidth().height(106.dp).clip(GengPlateShape).background(Color(0xFF184046))) {
        val w = size.width; val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF245962), Color(0xFF142F3D))))
        for (i in 0..5) {
            val y = h * (.24f + i * .13f)
            val x = w * (.08f + (i % 2) * .17f)
            drawLine(Color(0xFF8BC8BD).copy(alpha = .33f), Offset(x,y), Offset(x+w*.57f,y), 2.dp.toPx(), StrokeCap.Round)
        }
        drawOval(Color(0xFF496C65), Offset(w*.05f,h*.55f), androidx.compose.ui.geometry.Size(w*.20f,h*.27f))
        drawCircle(Color(0xFFF2D19C), h*.063f, Offset(w*.64f,h*.49f))
        drawCircle(Color(0xFFC64F4A), h*.04f, Offset(w*.64f,h*.45f))
        drawLine(Color(0xFFFFDEAA), Offset(w*.92f,0f), Offset(w*.64f,h*.45f), 1.5.dp.toPx())
    }
}
@Composable private fun GengReward(row: JsonObject, nameKey: String, enabled: Boolean, claim: () -> Unit) {
    val c = MaterialTheme.colorScheme
    GengPlate(Modifier.fillMaxWidth(), highlighted = row.flag("ready") && !row.flag("claimed")) {
        Column(Modifier.fillMaxWidth().padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GengMark(if (row.flag("claimed")) GengIcon.Star else GengIcon.Quest, Modifier.size(21.dp))
                Text(row.value(nameKey), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${row.number("progress")}/${row.number("goal")}", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            }
            GengMeter(row.number("progress"),row.number("goal"), Modifier.fillMaxWidth())
            val detail = listOf(row.value("description"), row.value("rewardText").ifBlank { row.value("reward") }).filter(String::isNotBlank).joinToString(" · ")
            if(detail.isNotBlank()) GengSmall(detail)
            GengAction(if (row.flag("claimed")) "已领取" else "领取", claim, enabled = enabled && row.flag("ready"),
                isPrimary = row.flag("ready") && !row.flag("claimed"))
        }
    }
}

@Composable internal fun GengCommunityPage(ui: GengBrawlUiState, enabled: Boolean, initialMailId: String?, vm: GengBrawlViewModel, active: Boolean) {
    var filter by rememberSaveable { mutableStateOf("story") }
    var code by rememberSaveable(ui.accountId) { mutableStateOf("") }
    LaunchedEffect(ui.accountId, filter, ui.snapshot?.revision, initialMailId, active) {
        if (active && ui.accountId != null) vm.loadSocial(filter, initialMailId)
    }
    GengSectionHero("冒险公会", "游戏邮箱 · 礼包仓库 · 英雄排行榜", GengIcon.Guild, "GUILD")
    if (ui.socialLoading) GengSmall("正在同步社区数据…")
    ui.socialError?.let {
        GengSmall(it)
        GengAction("重试", { vm.loadSocial(filter, initialMailId) }, enabled = !ui.socialLoading, isPrimary = false)
    }
    GengCard("游戏邮箱", "站内通知也可以打开这里；不会自动领取。") {
        val items = ui.mail?.items.orEmpty()
        if (items.isEmpty() && !ui.socialLoading) GengSmall(if (ui.mail == null) "邮件暂未加载。" else "没有可显示的游戏邮件。")
        if (!ui.socialLoading && initialMailId != null && items.none { it.id == initialMailId }) GengSmall("这封邮件无法打开，下面是其余邮件。")
        items.forEach { item ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                GengMark(GengIcon.Mail, Modifier.size(24.dp), if (!item.claimed && !item.expired) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            if (item.body.isNotBlank()) GengSmall(item.body)
            GengSmall(item.materials.entries.joinToString(" · ") { "${gengMaterial(it.key)} ${it.value}" })
            GengAction(when { item.expired -> "已过期"; item.claimed -> "已领取"; else -> "领取邮件奖励" },
                { vm.claimMail(item.id) }, enabled = enabled && !item.claimed && !item.expired)
        }
    }
    GengCard("礼包码", "超级管理员按需发放；没有固定发送时间。") {
        OutlinedTextField(code, { code = it.take(24) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("输入兑换码") })
        GengAction("兑换", { vm.redeem(code) }, enabled = enabled && code.isNotBlank(), isPrimary = false)
    }
    GengCard("社区排行榜", "自愿上榜，可以随时关闭昵称展示。") {
        val on = ui.snapshot?.leaderboardOptIn == true
        GengAction(if (on) "退出公开排名" else "加入公开排名", { vm.setLeaderboardVisibility(!on) }, enabled = enabled, isPrimary = false)
        GengChoices(linkedMapOf("story" to "主线", "tower" to "古塔", "raid" to "首领"), filter) { filter = it }
        val rows = ui.leaderboard?.takeIf { it.mode == filter }?.items
        if (rows != null && rows.isEmpty()) GengSmall("暂时没有公开排名。")
        rows.orEmpty().forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (row.rank in 1..3) GengMark(GengIcon.Crown, Modifier.size(20.dp))
                Text("${row.rank}. ${row.name}", Modifier.weight(1f), fontWeight = if (row.rank in 1..3) FontWeight.Bold else FontWeight.Normal)
                Text(row.score.toString(), fontWeight = FontWeight.Bold)
            }
        }
    }
    GengCard("全站首领") {
        ui.raid?.let { GengSmall("第 ${it.week} 周 · 生命 ${it.remainingHp}/${it.maxHp} · 全站伤害 ${it.damage}"); GengRaidContribution(it) }
    }
}

@Composable internal fun GengHandbook(onDismiss: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val pages = listOf(
        "开战" to "先在阵容排出 2 个前排、3 个后排。前排保护队伍，后排可以输出或治疗。进入主线后逐回合显示双方血量与战报；连续推图最多 20 关，可选观战或只看结果；普通胜利使用摘要，首领与战败完整展示。战败、异常或退出时停止。",
        "招募与成长" to "单抽 1 泡泡，十连 10 泡泡。重复角色变成碎片，传奇 60 抽保底，焦点角色 120 抽保底。升级消耗铜币与经验，可按云端预估连升最多 10 级；升星消耗专属碎片，装备和鱼灵改变战斗属性。手机摇一摇仅在开启并停留在招募页时生效。",
        "塔与首领" to "古塔逐层推进，通关后可以扫荡。无尽梗塔每周换词缀、每周试炼限制阵容、遗迹探险随机增益；根据云端解锁条件开放。全站首领共享生命且有个人贡献上限。已解锁的主线首领也可以演练，演练不结算奖励。",
        "经营" to "挂机收益、每日任务、资源罐、补给和轮换活动分别领取。放置远征可派未上阵、未出征的伙伴离线探险；七日目标和纪念收藏独立领取。离线自动推图每30秒积累一场，返回后结算，连续两次失败即停止。",
        "社区与存档" to "安卓与网页用同一社区账号和云存档。邮箱奖励需要主动领取，排行榜可以退出。只用局内资源，操作遇到网络错误时可核对原请求，不需要重复购买。"
    )
    val motion = rememberThemeMotionAllowed()
    GengDialog(onDismissRequest = onDismiss) {
        Text("摸鱼手册", style = MaterialTheme.typography.titleLarge)
        Crossfade(page, animationSpec = tween(if (motion) 170 else 0), label = "handbook page") { i ->
            Column(Modifier.fillMaxWidth().heightIn(min = 200.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("${pages[i].first} · ${i + 1}/${pages.size}", style = MaterialTheme.typography.titleSmall)
                Text(pages[i].second, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GengAction("上一页", { page-- }, Modifier.weight(1f), enabled = page > 0, isPrimary = false)
            GengAction(if (page < pages.lastIndex) "下一页" else "合上手册",
                { if (page < pages.lastIndex) page++ else onDismiss() }, Modifier.weight(1f))
        }
    }
}
