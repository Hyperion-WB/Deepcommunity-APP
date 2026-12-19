package top.deepcommunity.app.ui.geng

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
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
            Text("梗梗大作战", style = MaterialTheme.typography.titleMedium)
            Text("手机招募 · 手机和网页共用一个存档", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            DeepButton("进入游戏", onOpen)
        }
    }
}

@Composable
internal fun GengBrawlScreen(
    active: Boolean,
    onBack: () -> Unit,
    onWeb: () -> Unit,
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
    val view = ui.snapshot?.view
    val canAct = active && owner != null && view != null && !ui.loading && !ui.busy && !ui.pending
    LaunchedEffect(active) { if (active) vm.refresh(force = false) }
    val sensor = rememberExpeditionShake(
        active && armed && canAct && !consent && !insufficient && ui.error == null
    ) {
        val now = SystemClock.elapsedRealtime()
        when (decideGengShake(armed, active, canAct, now, lastShake, view?.wallet?.tickets, view?.pity?.single == true)) {
            GengShakeResult.RecruitOnce -> { lastShake = now; vm.recruit(1) }
            GengShakeResult.NotEnoughBubbles -> { lastShake = now; insufficient = true }
            GengShakeResult.Ignore -> Unit
        }
    }

    ToolboxPageScaffold(title = "梗梗大作战", onBackClick = onBack) {
        Column(Modifier.fillMaxSize().featheredVerticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("泡泡招募", style = MaterialTheme.typography.titleLarge)
                        if (view != null) Text("泡泡余额 · ${view.wallet.tickets}", style = MaterialTheme.typography.titleMedium)
                        else if (ui.loading) QuietActivityDots(true)
                        if (view != null) Text(
                            "已收集 ${view.owned.size} 位 · 距传奇保底 ${view.pity.remainingLegendary} 抽",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("单抽 1 泡泡，十连 10 泡泡。结果与网页同一账本。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DeepButton("招募 1 次", { vm.recruit(1) }, Modifier.weight(1f),
                                enabled = canAct && view?.pity?.single == true)
                            DeepButton("招募 10 次", { vm.recruit(10) }, Modifier.weight(1f),
                                enabled = canAct && view?.pity?.ten == true)
                        }
                        if (view != null && view.wallet.tickets < 1)
                            Text("泡泡不足。可在完整游戏里查看获取途径。", style = MaterialTheme.typography.bodySmall)
                        if (ui.busy) Row(verticalAlignment = Alignment.CenterVertically) {
                            QuietActivityDots(true)
                            Text("招募结果正在同步…", style = MaterialTheme.typography.bodySmall)
                        }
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
                        }, enabled = sensor && owner != null, modifier = Modifier.semantics { contentDescription = "摇一摇招募" })
                    }
                }
                ui.error?.let { error ->
                    Text(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                    if (ui.pending) DeepButton("核对上次招募", vm::retryPending, enabled = !ui.busy)
                    else DeepButton("刷新游戏账本", { vm.refresh() }, enabled = !ui.loading && !ui.busy, isPrimary = false)
                }
                ui.message?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium) }
                val motion = rememberThemeMotionAllowed()
                val results = ui.receipt.orEmpty()
                val showReceipt = remember(ui.receipt) {
                    MutableTransitionState(false).apply { targetState = results.isNotEmpty() }
                }
                AnimatedVisibility(visibleState = showReceipt,
                    enter = fadeIn(tween(if (motion) 230 else 0)) + slideInVertically(tween(if (motion) 250 else 0)) { if (motion) it / 4 else 0 }) {
                    GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("本次招募结果", style = MaterialTheme.typography.titleMedium)
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val columns = if (maxWidth >= 320.dp && LocalDensity.current.fontScale <= 1.18f) 2 else 1
                                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    results.chunked(columns).forEach { row ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                            row.forEach { result ->
                                                GengRecruitCard(result, Modifier.weight(1f))
                                            }
                                            if (row.size < columns) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            DeepButton("收起结果", vm::dismissReceipt, isPrimary = false)
                        }
                    }
                }
                DeepButton("打开完整游戏", onWeb)
                Text("剧情、组队、收集、市场及对战等在站内完整界面继续。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
            }
        }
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
        Text("没有消耗泡泡。去完整游戏查看获取途径。")
        LiquidDialogButton("打开完整游戏", true, onClick = { insufficient = false; onWeb() })
        LiquidDialogButton("知道了", false, onClick = { insufficient = false })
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
            Modifier.fillMaxWidth().heightIn(min = 122.dp).padding(9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(result.rarity, color = accent, style = MaterialTheme.typography.labelMedium)
            GengPortrait(heroId = result.id, modifier = Modifier.size(43.dp))
            Text(result.name ?: result.id, style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (result.isNew) "新伙伴" else "碎片 +${result.shards}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
