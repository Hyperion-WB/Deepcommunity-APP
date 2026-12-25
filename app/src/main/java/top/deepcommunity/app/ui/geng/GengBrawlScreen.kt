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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassSwitch
import top.deepcommunity.app.core.designsystem.component.LiquidDialog
import top.deepcommunity.app.core.designsystem.component.LiquidDialogButton
import top.deepcommunity.app.core.designsystem.component.QuietActivityDots
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.ui.expedition.rememberExpeditionShake
import top.deepcommunity.app.ui.toolbox.ToolboxPageScaffold

@Composable
internal fun GengBrawlFarmEntry(onOpen: () -> Unit) {
    GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("摸鱼大作战", style = MaterialTheme.typography.titleMedium)
            Text("原生战斗、招募、排行 · 与网页共用云存档", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            DeepButton("进入游戏", onOpen)
        }
    }
}

@Composable
internal fun GengBrawlScreen(
    active: Boolean,
    onBack: () -> Unit,
    initialMailId: String? = null,
    opensInbox: Boolean = false,
    vm: GengBrawlViewModel = hiltViewModel(),
) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { context.getSharedPreferences("geng-native-shake", 0) }
    val owner = ui.accountId
    val preferenceKey = owner?.let { "bubble-cost-1:$it" }
    var armed by remember(preferenceKey) { mutableStateOf(preferenceKey?.let { prefs.getBoolean(it, false) } == true) }
    var consent by remember(preferenceKey) { mutableStateOf(false) }
    var insufficient by remember(preferenceKey) { mutableStateOf(false) }
    var lastShake by remember(preferenceKey) { mutableStateOf<Long?>(null) }
    var page by rememberSaveable(initialMailId, opensInbox) { mutableStateOf(if (opensInbox || initialMailId != null) "community" else "campaign") }
    var handbook by rememberSaveable { mutableStateOf(false) }
    var settlementPrompt by remember(owner) { mutableStateOf(false) }
    val offerSettlement = active && owner != null && ui.pending && !ui.busy && !ui.loading &&
        !ui.requiresSignIn && !handbook && !consent && !insufficient
    LaunchedEffect(owner, offerSettlement) { settlementPrompt = offerSettlement }
    val view = ui.snapshot?.view
    val canAct = active && owner != null && view != null && !ui.loading && !ui.busy && !ui.pending && !ui.requiresSignIn
    LaunchedEffect(active) { if (active) vm.refresh(force = false) }
    val sensor = rememberExpeditionShake(
        active && page == "recruit" && armed && canAct && !consent && !insufficient && !handbook && ui.error == null
    ) {
        val now = SystemClock.elapsedRealtime()
        when (decideGengShake(armed, active && page == "recruit", canAct, now, lastShake, view?.wallet?.tickets, view?.pity?.single == true)) {
            GengShakeResult.RecruitOnce -> { lastShake = now; vm.recruit(1) }
            GengShakeResult.NotEnoughBubbles -> { lastShake = now; insufficient = true }
            GengShakeResult.Ignore -> Unit
        }
    }

    val motion = rememberThemeMotionAllowed()
    val tabs = rememberSaveableStateHolder()
    GengGameScaffold(
        page = page,
        view = view,
        onBack = onBack,
        onGuide = { handbook = true },
        onPage = { page = it },
    ) {
            Crossfade(page, Modifier.weight(1f).fillMaxWidth(),
                animationSpec = tween(if (motion) 180 else 0), label = "game page") { current ->
                tabs.SaveableStateProvider("$current:${owner ?: "guest"}") {
                    Column(Modifier.fillMaxSize().featheredVerticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Column(Modifier.widthIn(max = 700.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                if (!ui.pending) DeepButton("刷新游戏账本", { vm.refresh() }, enabled = !ui.loading && !ui.busy, isPrimary = false)
                            }
                            val edit = canAct && current == page
                            when {
                                view == null -> GengGameEntry(
                                    ui,
                                    onRetry = { if (ui.pending && !ui.requiresSignIn) settlementPrompt = true else vm.refresh() },
                                    onBack = onBack,
                                )
                                current == "campaign" -> GengCampaignPage(ui, view, active && current == page && !handbook, edit, vm)
                                current == "team" -> GengTeamPage(view, edit, vm::action)
                                current == "operations" -> GengOperationsPage(view, edit, vm::action)
                                current == "community" -> GengCommunityPage(ui, edit, initialMailId, vm, active && current == page)
                                current == "recruit" -> {
                                    GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
                                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                            Text("泡泡招募", style = MaterialTheme.typography.titleLarge)
                                            Text("泡泡余额 · ${view.wallet.tickets}", style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "已收集 ${view.owned.size} 位 · 距传奇保底 ${view.pity.remainingLegendary} 抽",
                                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("单抽 1 泡泡，十连 10 泡泡。结果与网页同一账本。",
                                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                DeepButton("招募 1 次", { vm.recruit(1) }, Modifier.weight(1f),
                                                    enabled = edit && view.pity.single)
                                                DeepButton("招募 10 次", { vm.recruit(10) }, Modifier.weight(1f),
                                                    enabled = edit && view.pity.ten)
                                            }
                                            if (view.wallet.tickets < 1)
                                                Text("泡泡不足。可完成主线、每日任务或挂机领奖补充。", style = MaterialTheme.typography.bodySmall)
                        
                                        }
                                    }
                                    GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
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
                        if (revealed < results.size) DeepButton("跳过翻牌", { revealed = results.size }, isPrimary = false)
                        DeepButton("收起结果", vm::dismissReceipt, isPrimary = false)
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
                            if (view != null && ui.error == null) DeepButton("同步云存档", { vm.refresh() },
                                enabled = !ui.loading && !ui.busy, isPrimary = false)
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
    }
    if (handbook) GengHandbook { handbook = false }
    if (offerSettlement && settlementPrompt) LiquidDialog(onDismissRequest = { settlementPrompt = false }) {
        Text("提交结果待核对", style = MaterialTheme.typography.titleLarge)
        Text(if (ui.pendingReconcile)
            "可能是网络中断或结算响应丢失。先核对服务器账本，只查询结算结果并封存未执行请求，不会再次发起战斗、招募或升级。"
        else "上次是补给领取或设置操作。核对时会沿用原请求编号，服务器按编号避免重复领取。")
        Text("核对完成前暂不能继续消耗资源。")
        LiquidDialogButton(if (ui.pendingReconcile) "核对提交结果" else "原请求重连", true, onClick = {
            settlementPrompt = false
            vm.retryPending()
        })
        LiquidDialogButton("稍后核对", false, onClick = { settlementPrompt = false })
    }
    if (consent && active) LiquidDialog(onDismissRequest = { consent = false }) {
        Text("开启摇一摇招募？", style = MaterialTheme.typography.titleLarge)
        Text("只在这页使用。每次有效摇动直接消耗 1 泡泡并招募一次，不再逐次确认。可随时关闭。")
        LiquidDialogButton("开启", true, onClick = {
            preferenceKey?.let { prefs.edit().putBoolean(it, true).apply(); armed = true }
            consent = false
        })
        LiquidDialogButton("暂不开启", false, onClick = { consent = false })
    }
    if (insufficient && active) LiquidDialog(onDismissRequest = { insufficient = false }) {
        Text("泡泡不足", style = MaterialTheme.typography.titleLarge)
        Text("没有消耗泡泡。可以完成每日任务、签到或领取挂机收益。")
        LiquidDialogButton("查看每日任务", true, onClick = { insufficient = false; page = "operations" })
        LiquidDialogButton("知道了", false, onClick = { insufficient = false })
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
    ToolboxPageScaffold(
        title = "摸鱼大作战",
        onBackClick = onBack,
        trailingAction = {
            // DeepButton fills its incoming width; a wrapping control keeps the route title visible.
            TextButton(onClick = onGuide, modifier = Modifier.testTag("geng-guide"),
                contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("手册", fontSize = 14.sp, maxLines = 1)
            }
        },
    ) {
        Column(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding().testTag("geng-content"),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp).testTag("geng-tabs"),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (view != null) GengWalletBar(view)
                GengNavigation(page, onPage)
            }
            content()
        }
    }
}


@Composable
private fun GengRecruitCard(result: GengRecruitResult, modifier: Modifier = Modifier) {
    val rare = result.rarity == "SSR" || result.rarity == "SP"
    val accent = if (!rare) MaterialTheme.colorScheme.primary
        else if (top.deepcommunity.app.core.designsystem.theme.DeepTheme.extended.dark) Color(0xFFFFA6B9)
        else Color(0xFF90234A)
    GlassBox(modifier, shape = DeepCorners.Media) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 148.dp).padding(9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(result.rarity, color = accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black)
            GengPortrait(heroId = result.id, modifier = Modifier.size(63.dp))
            Text(result.name ?: result.id, style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (result.isNew) "新伙伴" else "碎片 +${result.shards}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GengRevealCard(result: GengRecruitResult, reveal: Boolean, motion: Boolean, modifier: Modifier = Modifier) {
    val turn by animateFloatAsState(if (reveal) 1f else 0f, tween(if (motion) 265 else 0), label = "recruit reveal")
    val tile = modifier.graphicsLayer {
        rotationY = if (turn < .5f) turn * 180f else (turn - 1f) * 180f
        cameraDistance = 12f * density
    }
    if (turn >= .5f) GengRecruitCard(result, tile)
    else GlassBox(tile, shape = DeepCorners.Media) {
        Column(Modifier.fillMaxWidth().heightIn(min = 148.dp).padding(9.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("✦", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            GengSmall("招募卡")
        }
    }
}
