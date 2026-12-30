package top.deepcommunity.app.ui.geng

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import top.deepcommunity.app.ui.navigation.LocalTabletWindow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.TabletStageMotion
import top.deepcommunity.app.core.designsystem.component.GlassSwitch
import top.deepcommunity.app.core.designsystem.component.QuietActivityDots
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.ui.expedition.rememberExpeditionShake

@Composable
internal fun GengBrawlFarmEntry(onOpen: () -> Unit) {
    GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("摸鱼大作战", style = MaterialTheme.typography.titleMedium)
            Text("原生战斗、招募、排行 · 与网页共用云存档", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            GengAction("进入游戏", onOpen)
        }
    }
}

/** Retained only by the navigation ViewModel. No account data or game progress is saved here. */
internal class GengWorkspaceUi {
    val sessionKey = java.util.UUID.randomUUID().toString()
    var page by mutableStateOf<String?>(null)
    var handbook by mutableStateOf(false)
    private val scroll = mutableMapOf<String, ScrollState>()
    fun position(page: String): ScrollState = scroll.getOrPut(page) { ScrollState(0) }
}

@Composable
internal fun GengBrawlScreen(
    active: Boolean,
    onBack: () -> Unit,
    initialMailId: String? = null,
    opensInbox: Boolean = false,
    vm: GengBrawlViewModel = hiltViewModel(),
) {
    GengGameTheme {
    val ui by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { context.getSharedPreferences("geng-native-shake", 0) }
    val owner = ui.accountId
    val preferenceKey = owner?.let { "bubble-cost-1:$it" }
    var armed by remember(preferenceKey) { mutableStateOf(preferenceKey?.let { prefs.getBoolean(it, false) } == true) }
    var consent by remember(preferenceKey) { mutableStateOf(false) }
    var insufficient by remember(preferenceKey) { mutableStateOf(false) }
    var lastShake by remember(preferenceKey) { mutableStateOf<Long?>(null) }
    val workspace = vm.workspace
    val page = workspace.page ?: if (opensInbox || initialMailId != null) "community" else "campaign"
    val handbook = workspace.handbook
    var settlementPrompt by remember(owner) { mutableStateOf(false) }
    val offerSettlement = active && owner != null && ui.pending && !ui.busy && !ui.loading &&
        !ui.requiresSignIn && !handbook && !consent && !insufficient
    LaunchedEffect(owner, offerSettlement) { settlementPrompt = offerSettlement }
    val view = ui.snapshot?.view
    val canAct = active && owner != null && view != null && !ui.loading && !ui.busy && !ui.pending && !ui.requiresSignIn
    LaunchedEffect(active) { if (active) vm.refresh(force = false) }
    val offlineActive = view?.offlineAuto.flag("active")
    val sensor = rememberExpeditionShake(
        active && page == "recruit" && armed && canAct && !offlineActive && !consent && !insufficient && !handbook && ui.error == null
    ) {
        val now = SystemClock.elapsedRealtime()
        when (decideGengShake(armed, active && page == "recruit", canAct && !offlineActive, now, lastShake, view?.wallet?.tickets, view?.pity?.single == true)) {
            GengShakeResult.RecruitOnce -> { lastShake = now; vm.recruit(1) }
            GengShakeResult.NotEnoughBubbles -> { lastShake = now; insufficient = true }
            GengShakeResult.Ignore -> Unit
        }
    }

    val motion = rememberThemeMotionAllowed()
    val tablet = LocalTabletWindow.current
    val tabs = key(workspace.sessionKey) { rememberSaveableStateHolder() }
    GengGameScaffold(
        page = page,
        view = view,
        onBack = onBack,
        onGuide = { workspace.handbook = true },
        onPage = { workspace.page = it },
    ) {
            val scene: @Composable (String) -> Unit = { current ->
                tabs.SaveableStateProvider(current) {
                    Column(Modifier.fillMaxSize().featheredVerticalScroll(workspace.position(current)).padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Column(Modifier.widthIn(max = if (tablet.gameWorkspace) 960.dp else 700.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (view != null) {
                                val colors = MaterialTheme.colorScheme
                                // One stable, compact network HUD. The retry control remains visible after dismissing the prompt.
                                Row(Modifier.fillMaxWidth().heightIn(min = 36.dp).clip(RoundedCornerShape(8.dp))
                                    .background(if (ui.pending) colors.errorContainer else colors.surfaceVariant.copy(alpha = .4f))
                                    .padding(start = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (ui.loading || ui.busy) QuietActivityDots(true)
                                    Text(when {
                                        ui.busy -> "同步操作结果…"
                                        ui.loading -> "读取云存档…"
                                        ui.pending -> "操作待核对"
                                        else -> ui.message ?: "云存档已连接"
                                    }, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                                        color = if (ui.pending) colors.onErrorContainer else colors.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall, minLines = 1, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (ui.pending) androidx.compose.foundation.layout.Box(
                                        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(6.dp))
                                            .clickable(enabled = offerSettlement, role = Role.Button) { settlementPrompt = true }
                                            .padding(horizontal = 8.dp).testTag("geng-reconcile"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("立即核对", fontWeight = FontWeight.Bold, color = colors.onErrorContainer)
                                    }
                                }
                            }
                            if (view != null) ui.error?.let { error ->
                                Text(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                                if (!ui.pending) GengAction("刷新游戏账本", { vm.refresh() }, enabled = !ui.loading && !ui.busy, isPrimary = false)
                            }
                            val edit = canAct && current == page
                            when {
                                view == null -> GengGameEntry(
                                    ui,
                                    onRetry = { if (ui.pending && !ui.requiresSignIn) settlementPrompt = true else vm.refresh() },
                                    onBack = onBack,
                                )
                                current == "campaign" -> GengCampaignPage(ui, view, active && current == page && !handbook, edit, vm)
                                current == "team" -> GengTeamPage(view, edit && !offlineActive, vm::action)
                                current == "operations" -> GengOperationsPage(view, edit, vm::action, refresh = { vm.refresh() })
                                current == "community" -> GengCommunityPage(ui, edit, initialMailId, vm, active && current == page)
                                current == "recruit" -> {
                                    if (offlineActive) GengSmall("离线推图期间暂停招募与阵容变化，请在战斗页结算或停止。")
                                    GengPlate(Modifier.fillMaxWidth(), highlighted = true) {
                                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            GengRecruitShrine(view)
                                            Text("泡泡余额 · ${view.wallet.tickets}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                "已收集 ${view.owned.size} 位 · 距传奇保底 ${view.pity.remainingLegendary} 抽",
                                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            GengMeter(60 - view.pity.remainingLegendary, 60, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primary)
                                            Text("单抽 1 泡泡，十连 10 泡泡。结果与网页同一账本。",
                                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                GengAction("招募 1 次", { vm.recruit(1) }, Modifier.weight(1f),
                                                    enabled = edit && !offlineActive && view.pity.single)
                                                GengAction("招募 10 次", { vm.recruit(10) }, Modifier.weight(1f),
                                                    enabled = edit && !offlineActive && view.pity.ten)
                                            }
                                            if (view.wallet.tickets < 1)
                                                Text("泡泡不足。可完成主线、每日任务或挂机领奖补充。", style = MaterialTheme.typography.bodySmall)
                        
                                        }
                                    }
                                    GengPlate(Modifier.fillMaxWidth()) {
                                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text("摇一摇招募", style = MaterialTheme.typography.titleSmall)
                                                Text(if (sensor) "仅在此页显示时生效，每次摇动单抽 1 泡泡。" else "此设备没有可用的摇动传感器，可手动招募。",
                                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            GlassSwitch(armed, onCheckedChange = { on ->
                                                if (on) consent = true else {
                                                    armed = false
                                                    preferenceKey?.let { prefs.edit().remove(it).apply() }
                                                }
                                            }, enabled = sensor && edit, modifier = Modifier.semantics { contentDescription = "摇一摇招募" })
                                        }
                                    }
                                    val results = ui.receipt.orEmpty()
                                    var revealed by remember(ui.receipt, motion) { mutableStateOf(if (motion) 0 else results.size) }
                                    LaunchedEffect(ui.receipt, motion, current == page) {
                                        if (motion && current == page) while (revealed < results.size) {
                                            delay(if (revealed == 0) 50 else 128)
                                            revealed++
                                        }
                                    }
                                    if (results.isNotEmpty()) {
                                        GengCard("本次招募结果", "已写入云存档 · ${results.size} 张") {
                                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                                val columns = if (maxWidth >= 320.dp && LocalDensity.current.fontScale <= 1.18f) 2 else 1
                                                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                                    results.chunked(columns).forEachIndexed { rowIndex, row ->
                                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                                            row.forEachIndexed { colIndex, result ->
                                                                GengRevealCard(result, revealed > rowIndex * columns + colIndex, motion, Modifier.weight(1f))
                                                            }
                                                            if (row.size < columns) Spacer(Modifier.weight(1f))
                                                        }
                                }
                            }
                        }
                        if (revealed < results.size) GengAction("跳过翻牌", { revealed = results.size }, isPrimary = false)
                        GengAction("收起结果", vm::dismissReceipt, isPrimary = false)
                    }
                }
                GengCard("当期伙伴及概率", "只用游戏内招募泡泡，不会消耗社区菜园金币。") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        view.pity.featuredId?.let { GengPortrait(it, Modifier.size(52.dp)) }
                        GengSmall("当期伙伴：${view.pity.featuredName ?: "暂未公开"} · 还差 ${view.pity.remainingFeatured} 抽保底")
                    }
                    GengSmall(view.pity.probabilities.entries.joinToString(" · ") { "${it.key} ${it.value}%" })
                }
                                }
                            }
                            if (view != null && ui.error == null) GengAction("同步云存档", { vm.refresh() },
                                enabled = !ui.loading && !ui.busy, isPrimary = false)
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
            if (tablet.gameWorkspace || tablet.landscapeGameWorkspace) {
                TabletStageMotion(page, Modifier.weight(1f).fillMaxWidth(), content = scene)
            } else Crossfade(page, Modifier.weight(1f).fillMaxWidth(),
                animationSpec = tween(if (motion) 245 else 0, easing = top.deepcommunity.app.core.designsystem.theme.DeepMotion.glide),
                label = "game page", content = scene)
    }
    if (handbook) GengHandbook { workspace.handbook = false }
    if (offerSettlement && settlementPrompt) GengDialog(onDismissRequest = { settlementPrompt = false; vm.deferRecovery() }) {
        Text("提交结果待核对", style = MaterialTheme.typography.titleLarge)
        Text(if (ui.pendingReconcile)
            "可能是网络中断或结算响应丢失。先核对服务器账本，只查询结算结果并封存未执行请求，不会再次发起战斗、招募或升级。"
        else "上次是补给领取或设置操作。核对时会沿用原请求编号，服务器按编号避免重复领取。")
        Text("核对完成前暂不能继续消耗资源。")
        GengDialogButton(if (ui.pendingReconcile) "核对提交结果" else "原请求重连", true, onClick = {
            settlementPrompt = false
            vm.retryPending()
        })
        GengDialogButton("稍后核对", false, onClick = { settlementPrompt = false; vm.deferRecovery() })
    }
    if (consent && active) GengDialog(onDismissRequest = { consent = false }) {
        Text("开启摇一摇招募？", style = MaterialTheme.typography.titleLarge)
        Text("只在这页使用。每次有效摇动直接消耗 1 泡泡并招募一次，不再逐次确认。可随时关闭。")
        GengDialogButton("开启", true, onClick = {
            preferenceKey?.let { prefs.edit().putBoolean(it, true).apply(); armed = true }
            consent = false
        })
        GengDialogButton("暂不开启", false, onClick = { consent = false })
    }
    if (insufficient && active) GengDialog(onDismissRequest = { insufficient = false }) {
        Text("泡泡不足", style = MaterialTheme.typography.titleLarge)
        Text("没有消耗泡泡。可以完成每日任务、签到或领取挂机收益。")
        GengDialogButton("查看每日任务", true, onClick = { insufficient = false; workspace.page = "operations" })
        GengDialogButton("知道了", false, onClick = { insufficient = false })
    }
    }
}

/** Shared by the route and the emulator layout smoke test: no network or ViewModel dependencies. */
@Composable
internal fun GengGameScaffold(
    page: String,
    view: GengView?,
    onBack: () -> Unit,
    onGuide: () -> Unit,
    onPage: (String) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    GengGameTheme {
        val c = MaterialTheme.colorScheme
        val destination = gengDestinations.firstOrNull { it.key == page } ?: gengDestinations.first()
        val window = LocalTabletWindow.current
        val landscape = window.compactLandscape
        val wide = window.gameWorkspace || window.landscapeGameWorkspace
        Column(Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.surfaceVariant, c.background, c.background)))
            .statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.widthIn(max = if (wide) 1160.dp else 720.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GengPlate(Modifier.size(46.dp).clickable(role = Role.Button, onClickLabel = "返回社区", onClick = onBack)) {
                    GengMark(GengIcon.Back, Modifier.align(Alignment.Center).size(23.dp), c.onSurface)
                }
                Column(Modifier.weight(1f)) {
                    Text("摸鱼大作战", style = MaterialTheme.typography.titleLarge, maxLines = 1,
                        fontWeight = FontWeight.Black, overflow = TextOverflow.Ellipsis,
                        color = c.onSurface)
                    Text(destination.chapter, style = MaterialTheme.typography.labelSmall, color = c.secondary,
                        fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                GengPlate(Modifier.widthIn(min = 54.dp).heightIn(min = 46.dp)
                    .testTag("geng-guide").clickable(role = Role.Button, onClick = onGuide)) {
                    Row(Modifier.align(Alignment.Center).padding(5.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        GengMark(GengIcon.Book, Modifier.size(17.dp))
                        Text("手册", fontSize = 12.sp, color = c.onSurface, maxLines = 1)
                    }
                }
            }
            if (view != null) Column(Modifier.widthIn(max = if (wide) 1160.dp else 720.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                GengWalletBar(view, compact = landscape)
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (wide) {
                    Column(Modifier.width(if (landscape) 112.dp else 156.dp).fillMaxHeight().background(c.surface)
                        .verticalScroll(rememberScrollState()).padding(horizontal = if (landscape) 5.dp else 9.dp, vertical = if (landscape) 4.dp else 10.dp)
                         .testTag("geng-tabs"), verticalArrangement = Arrangement.spacedBy(if (landscape) 5.dp else 10.dp)) {
                        if (!landscape) Text("作战指挥台", color = c.secondary, style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold, modifier = Modifier.padding(4.dp))
                        gengDestinations.forEach { item ->
                            val label = when (item.key) {
                                "campaign" -> "主线作战"
                                "team" -> "队伍养成"
                                "operations" -> "日常作业"
                                "recruit" -> "招募伙伴"
                                "community" -> "社区与邮件"
                                else -> item.chapter
                            }
                            val shortLabel = if (!landscape) label else when (item.key) {
                                "campaign" -> "作战"
                                "team" -> "阵容"
                                "operations" -> "日常"
                                "recruit" -> "招募"
                                "community" -> "社区"
                                else -> label
                            }
                            GengAction(shortLabel, { onPage(item.key) }, Modifier.fillMaxWidth(), isPrimary = item.key == page)
                        }
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight().testTag("geng-content"),
                    horizontalAlignment = Alignment.CenterHorizontally) { content() }
            }
            if (!wide) Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().background(c.surface)
                .padding(horizontal = 7.dp, vertical = 5.dp).testTag("geng-tabs")) {
                GengNavigation(page, onPage)
            }
        }
    }
}


@Composable
private fun GengRecruitCard(result: GengRecruitResult, modifier: Modifier = Modifier) {
    val accent = gengRarityAccent(result.rarity)
    Box(modifier.fillMaxWidth().clip(GengPlateShape)
        .background(Brush.verticalGradient(listOf(Color(0xFF20333A), Color(0xFF14232C))))
        .border(1.dp, accent.copy(alpha = .86f), GengPlateShape)) {
        Column(Modifier.fillMaxWidth().heightIn(min = 164.dp).padding(9.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(result.rarity, color = accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black)
            GengPortrait(result.id, Modifier.size(78.dp))
            Text(result.name ?: result.id, color = Color(0xFFF4EAD4), style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (result.isNew) "新伙伴" else "碎片 +${result.shards}", style = MaterialTheme.typography.bodySmall,
                color = if (result.isNew) accent else Color(0xFFB7C8C5), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GengRevealCard(result: GengRecruitResult, reveal: Boolean, motion: Boolean, modifier: Modifier = Modifier) {
    val turn by animateFloatAsState(if (reveal) 1f else 0f, tween(if (motion) 340 else 0, easing = top.deepcommunity.app.core.designsystem.theme.DeepMotion.modalLift), label = "recruit reveal")
    val tile = modifier.graphicsLayer {
        rotationY = if (turn < .5f) turn * 180f else (turn - 1f) * 180f
        cameraDistance = 12f * density
    }
    if (turn >= .5f) GengRecruitCard(result, tile)
    else GengPlate(tile, highlighted = true) {
        Column(Modifier.fillMaxWidth().heightIn(min = 164.dp).padding(9.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            GengMark(GengIcon.Recruit, Modifier.size(38.dp))
            GengSmall("招募卡")
        }
    }
}
