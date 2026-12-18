package top.deepcommunity.app.ui.expedition

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as listItemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material3.*
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.GlyphOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.LiquidDialog
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis
import java.text.NumberFormat
import java.util.Locale

private data class SupplyQuote(val count: Int, val total: Int)

private fun coinsText(value: Number): String = NumberFormat.getIntegerInstance(Locale.SIMPLIFIED_CHINESE).format(value)
private const val PACK_FIRST_DELAY = 250L
private const val PACK_CARD_DELAY = 145L
private const val PACK_FLIP_DURATION = 380

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExpeditionPacks(
    vm: ExpeditionViewModel,
    ui: ExpeditionUiState,
    isText: Boolean,
    shakeRequest: Int,
    shakeEnabled: Boolean,
    onShakeEnabledChange: (Boolean) -> Unit,
    reduceMotion: Boolean = false,
    shakeAvailable: Boolean = true,
    active: Boolean = true,
    acceptedShakePrice: Int = 0
) {
    val profile = ui.profile ?: return
    val draw = profile.draw
    val catalog = remember(profile.cards) { profile.cards.associateBy { it.id } }
    var selectedCount by rememberSaveable { mutableIntStateOf(0) }
    var selectedTotal by rememberSaveable { mutableIntStateOf(0) }
    var seenShake by remember { mutableIntStateOf(shakeRequest) }
    var shakeConsentPrice by rememberSaveable { mutableIntStateOf(0) }
    var selectedPool by rememberSaveable { mutableStateOf<String?>(null) }
    var quotedShards by rememberSaveable { mutableIntStateOf(0) }
    val receipt = ui.receipt?.takeIf { it.type == "draw" && it.drawItems().isNotEmpty() }
    val quote = if (selectedCount > 0) SupplyQuote(selectedCount, selectedTotal) else null
    fun clearQuote() { selectedCount = 0; selectedTotal = 0 }
    fun openQuote(count: Int): Boolean {
        val total = expeditionQuote(draw.cost, count) ?: return false
        if (ui.busy || ui.receipt != null || quote != null || selectedPool != null || shakeConsentPrice > 0 ||
            ui.pendingDrawCount?.let { it != count } == true ||
            (profile.coins < total && ui.pendingDrawCount != count)) return false
        vm.clearError()
        selectedTotal = total
        selectedCount = count
        return true
    }
    LaunchedEffect(receipt) { if (receipt != null) clearQuote() }
    LaunchedEffect(shakeRequest) {
        if (shakeRequest != seenShake) {
            seenShake = shakeRequest
            if (active && shakeAvailable && shakeEnabled && acceptedShakePrice == draw.cost &&
                quote == null && selectedPool == null && shakeConsentPrice == 0 &&
                ui.receipt == null && !ui.loading && !ui.busy && ui.error == null &&
                ui.pendingDrawCount == null && profile.coins >= acceptedShakePrice) {
                vm.shakeDraw(acceptedShakePrice)
            }
        }
    }
    val until = (draw.guarantee - profile.pity).coerceAtLeast(1)
    val worst = draw.cost.toLong() * until
    FeatheredLazyColumn(
        modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item("pack") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = .32f))
            ) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("补给站", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                    Text("四季补给包", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("用菜园金币收集卡牌。抽到重复卡会转成碎片，可兑换随机卡牌。")
                    Text("余额 ${coinsText(profile.coins)} 金币 · ${coinsText(profile.shards)} 碎片",
                        style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 10).forEach { count ->
                            val total = expeditionQuote(draw.cost, count)
                            if (total != null) {
                                val retry = ui.pendingDrawCount == count
                                val enabled = !ui.busy && (retry || (ui.pendingDrawCount == null && profile.coins >= total))
                                val label = if (retry) "确认上次${if (count == 10) "十连" else "单抽"}结果"
                                    else "${if (count == 10) "十连抽" else "单抽"} · ${coinsText(total)}"
                                if (count == 10) Button(onClick = { openQuote(count) }, enabled = enabled) { Text(label) }
                                else OutlinedButton(onClick = { openQuote(count) }, enabled = enabled) { Text(label) }
                            }
                        }
                    }
                    listOf(1, 10).forEach { count ->
                        val total = expeditionQuote(draw.cost, count)
                        if (ui.pendingDrawCount == null && total != null && total > profile.coins) Text(
                            "${if (count == 10) "十连" else "单抽"}还差 ${coinsText(total - profile.coins)} 金币",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (profile.gradeOdds.isNotEmpty()) Text(
                        "品级（独立于稀有度）：" + profile.gradeOdds.entries.joinToString(" · ") { "${it.key} ${it.value}%" },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text("卡牌和碎片仅限当前账号，不支持交易或提现。抽卡只收菜园金币，不接入充值。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item("pity") {
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("至尊保底 · ${profile.pity} / ${draw.guarantee}", style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(
                        progress = { if (draw.guarantee > 0) (profile.pity.toFloat() / draw.guarantee).coerceIn(0f, 1f) else 0f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("最多再抽 $until 次可得至尊，按现价需要 ${coinsText(worst)} 金币。不保证是尚未拥有的卡。")
                    Text("单抽、十连共用保底；抽到至尊后重新累计，没有额外十连保底。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val odds = listOf("common", "rare", "collector").mapNotNull { key -> draw.odds[key]?.let { "${expeditionRarityName(key)} $it%" } }
                    if (odds.isNotEmpty()) Text("基础概率：${odds.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall)
                    val shards = listOf("common", "rare", "collector").mapNotNull { key ->
                        draw.duplicateShards[key]?.let { "${expeditionRarityName(key)} +$it" }
                    }
                    if (shards.isNotEmpty()) Text("重复转碎片：${shards.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (profile.redeemPools.isNotEmpty() || profile.supplyShop != null) item("supplies") {
            ExpeditionSupplyDirectory(profile, ui.pendingPool, ui.busy) { pool, price ->
                selectedPool = pool
                quotedShards = price
            }
        }
        item("shake") {
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("摇一摇直接单抽", style = MaterialTheme.typography.titleSmall)
                        Text(if (shakeAvailable) "只在前台补给站生效。开启后，每次有效晃动直接花费 ${coinsText(draw.cost)} 菜园金币抽 1 张，不再弹确认。" else "这台设备未提供摇动传感器，仍可点按钮抽卡。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = shakeAvailable && shakeEnabled, enabled = shakeAvailable,
                        onCheckedChange = { enabled ->
                            if (enabled && draw.cost > 0) shakeConsentPrice = draw.cost
                            else onShakeEnabledChange(false)
                        })
                }
            }
        }
    }
    if (shakeConsentPrice > 0 && ui.receipt == null) {
        val same = shakeConsentPrice == draw.cost
        GlassAlertDialog(
            onDismissRequest = { shakeConsentPrice = 0 },
            title = { Text("开启摇一摇直接单抽？") },
            text = { Text(if (same) "每次有效晃动直接扣 ${coinsText(shakeConsentPrice)} 菜园金币，不再询问。只在前台补给站生效，可随时关闭。"
                else "价格已变动，请关闭后重新开启。") },
            confirmButton = { Button(enabled = same && !ui.busy, onClick = {
                onShakeEnabledChange(true); shakeConsentPrice = 0
            }) { Text("开启直接单抽") } },
            dismissButton = { TextButton(onClick = { shakeConsentPrice = 0 }) { Text("取消") } },
            emphasis = ModalGlassEmphasis.Reading
        )
    }
    val pool = selectedPool
    val redeemed = ui.receipt?.takeIf { it.type == "redeem" && it.cardId != null }
    if (pool != null && redeemed == null && quote == null && receipt == null) ExpeditionPoolQuote(
        pool, quotedShards, profile, ui.pendingPool, ui.busy, ui.error,
        close = { selectedPool = null; vm.clearError() }, confirm = { vm.redeemPool(pool, quotedShards) }
    )
    if (redeemed != null) key(redeemed) {
        LaunchedEffect(redeemed) { selectedPool = null }
        ExpeditionDrawResult(redeemed, catalog, isText, reduceMotion, vm::clearReceipt)
    }
    if (quote != null && receipt == null && redeemed == null) {
        val current = expeditionQuote(draw.cost, quote.count)
        val retry = ui.pendingDrawCount == quote.count
        val changed = current != quote.total
        GlassAlertDialog(
            onDismissRequest = { if (!ui.busy) clearQuote() },
            title = { Text(if (retry) "确认上次抽卡结果？" else if (quote.count == 10) "确认十连抽？" else "开启四季补给包？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (retry) "将核对上一笔请求。已完成的不会重复扣费；尚未完成的，按这次确认的 ${coinsText(quote.total)} 金币处理。"
                        else "将花费 ${coinsText(quote.total)} 金币，抽取 ${quote.count} 张卡。")
                    Text("当前余额：${coinsText(profile.coins)} 金币。")
                    if (changed) Text("价格已变化，请关闭后重新确认。", color = MaterialTheme.colorScheme.error)
                    ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                }
            },
            confirmButton = {
                Button(enabled = !ui.busy && !changed && (retry || (ui.pendingDrawCount == null && profile.coins >= quote.total)), onClick = {
                    vm.draw(quote.count, quote.total)
                }) { Text(if (ui.busy) "正在核对…" else if (retry) "核对结果" else "确认花费 ${coinsText(quote.total)} 金币") }
            },
            dismissButton = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(enabled = !ui.busy, onClick = { clearQuote(); vm.clearError() }) { Text("取消") }
                    if (ui.error != null || changed) TextButton(enabled = !ui.busy, onClick = { clearQuote(); vm.refresh() }) { Text("刷新报价") }
                }
            },
            properties = DialogProperties(dismissOnBackPress = !ui.busy, dismissOnClickOutside = !ui.busy, usePlatformDefaultWidth = false),
            emphasis = ModalGlassEmphasis.Reading
        )
    }
    if (receipt != null) key(receipt) {
        ExpeditionDrawResult(receipt, catalog, isText, reduceMotion, vm::clearReceipt)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpeditionDrawResult(
    receipt: ExpeditionReceipt,
    catalog: Map<String, ExpeditionCard>,
    isText: Boolean,
    reduceMotion: Boolean,
    finish: () -> Unit
) {
    val results = remember(receipt) { receipt.drawItems() }
    val canAnimate = !isText && !reduceMotion
    var settled by remember { mutableStateOf(!canAnimate) }
    val playing = canAnimate && !settled
    val flips = remember(results) { List(results.size) { Animatable(0f) } }
    val flares = remember(results) { List(results.size) { Animatable(0f) } }
    val crest = remember(results) { Animatable(0f) }
    val hasCollector = results.any { it.rarity == "collector" }
    val feedback = LocalHapticFeedback.current
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        coroutineScope {
            launch { crest.animateTo(1f, tween(720, easing = LinearEasing)) }
            flips.forEachIndexed { index, angle ->
                launch {
                    val premium = results[index].rarity == "collector"
                    delay(PACK_FIRST_DELAY + PACK_CARD_DELAY * index)
                    angle.animateTo(-12f, tween(105, easing = FastOutSlowInEasing))
                    coroutineScope {
                        launch {
                            delay(210)
                            flares[index].animateTo(1f, tween(if (premium) 560 else 350, easing = LinearEasing))
                        }
                        angle.animateTo(188f, tween(PACK_FLIP_DURATION, easing = FastOutSlowInEasing))
                        angle.animateTo(180f, tween(150, easing = FastOutSlowInEasing))
                    }
                }
            }
        }
        settled = true
        feedback.givePulse(Pulse.Confirm)
    }
    val heading = if (receipt.type == "redeem") "碎片兑换结果" else if (results.size > 1) "十连抽结果"
        else if (results.any { it.guaranteed }) "至尊保底达成" else "补给已开启"
    val priceLabel = if (receipt.type == "redeem") receipt.shardsSpent?.let { "花费 ${coinsText(it)} 碎片" }
        ?: "碎片兑换" else "花费 ${coinsText(receipt.coinsSpent)} 金币"
    val details = "$priceLabel · ${results.count { !it.duplicate }} 张新卡 · +${results.sumOf { it.shardsAdded }} 碎片"
    val content: @Composable ColumnScope.() -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            if (canAnimate) ExpeditionRevealCrest({ if (playing) crest.value else 1f }, hasCollector, Modifier.size(43.dp))
            Column(Modifier.weight(1f)) {
                Text(heading, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(if (playing) "依次揭晓" else "补给明细", style = MaterialTheme.typography.labelMedium,
                    maxLines = 1, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        Text(details, style = MaterialTheme.typography.bodySmall, modifier = if (playing) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            if (canAnimate) OutlinedButton(onClick = { settled = true }, enabled = playing,
                modifier = if (playing) Modifier else Modifier.alpha(0f).clearAndSetSemantics {}) { Text("跳过动画") }
            Button(onClick = finish) { Text("完成") }
        }
        if (isText) {
            FeatheredLazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listItemsIndexed(results, key = { index, _ -> index }) { index, item ->
                    val title = catalog[item.cardId]?.name ?: "卡牌 ${item.cardId}"
                    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Text("${index + 1}. $title", style = MaterialTheme.typography.titleSmall)
                        Text("${expeditionRarityName(item.rarity)} · ${resultLabel(item)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider()
                }
            }
        } else {
            BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                val columns = if (results.size == 1) 1 else if (maxWidth >= 760.dp) 5 else if (maxWidth >= 520.dp) 3 else 2
                FeatheredLazyVerticalGrid(columns = GridCells.Fixed(columns), modifier = if (results.size == 1)
                    Modifier.widthIn(max = 275.dp).fillMaxWidth().align(Alignment.Center)
                    else Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    gridItemsIndexed(results, key = { index, _ -> index }) { index, item ->
                        ExpeditionFlipCard(
                            item, catalog[item.cardId], index, playing,
                            angle = { if (playing) flips[index].value else 180f },
                            flare = { if (playing) flares[index].value else 1f }
                        )
                    }
                }
            }
        }
    }
    if (!isText && !reduceMotion) {
        LiquidDialog(onDismissRequest = finish, emphasis = ModalGlassEmphasis.Reading, content = content)
    } else {
        Dialog(onDismissRequest = finish, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            val view = LocalView.current
            DisposableEffect(view) {
                val window = (view.parent as? DialogWindowProvider)?.window
                val before = window?.attributes?.windowAnimations
                window?.setWindowAnimations(0)
                onDispose { if (before != null) window?.setWindowAnimations(before) }
            }
            Surface(
                modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 620.dp).fillMaxWidth(),
                shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(Modifier.padding(14.dp).heightIn(max = 600.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
            }
        }
    }
}

private fun resultLabel(item: ExpeditionDrawItem): String = buildList {
    if (item.guaranteed) add("保底")
    item.grade.expeditionGrade()?.let { add("品级 $it") }
    add(if (item.duplicate) { if (item.shardsAdded > 0) "重复 · +${item.shardsAdded} 碎片" else "重复" } else "新卡")
    if (item.upgraded) item.bestGrade.expeditionGrade()?.let { add("提升至 $it") }
}.joinToString(" · ")

@Composable
private fun ExpeditionFlipCard(
    item: ExpeditionDrawItem, card: ExpeditionCard?, index: Int, playing: Boolean,
    angle: () -> Float, flare: () -> Float
) {
    val density = LocalDensity.current
    val isFront by remember(playing, angle) { derivedStateOf { !playing || angle() >= 90f } }
    val premium = item.rarity == "collector"
    // Drawing-layer transforms never remeasure the grid or the surrounding glass dialog.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val height = (maxWidth + 110.dp * density.fontScale.coerceIn(1f, 2f)).coerceAtLeast(132.dp)
        Box(Modifier.fillMaxWidth().height(height).graphicsLayer {
            val a = angle()
            val glow = flare()
            val lift = if (glow > .01f && glow < .99f) (1f - glow) * (glow * 7f).coerceAtMost(1f) else 0f
            rotationY = if (a < 90f) a else a - 180f
            translationY = with(density) { (-3.dp).toPx() } * lift
            scaleX = 1f + lift * if (premium) .045f else .022f
            scaleY = scaleX
            cameraDistance = with(density) { 52.dp.toPx() }
        }) {
            if (!isFront) ExpeditionPackBack(index + 1)
            else if (card != null) ExpeditionCardFace(card, isText = false, modifier = Modifier.fillMaxSize(),
                label = resultLabel(item), showEffects = false, grade = item.grade, celebrate = playing)
            else Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(14.dp)) {
                Text("卡牌 ${item.cardId} · ${resultLabel(item)}", Modifier.padding(12.dp))
            }
            if (playing && isFront) ExpeditionRevealFlare(flare, premium, Modifier.matchParentSize().clipToBounds())
        }
    }
}

@Composable
private fun ExpeditionPackBack(index: Int) {
    val shape = RoundedCornerShape(14.dp)
    val gold = Color(0xFFD7AC71)
    Box(
        Modifier.fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF252345), Color(0xFF3C3153), Color(0xFF22253B))), shape)
            .border(1.dp, gold.copy(alpha = .68f), shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val w = size.width
            val h = size.height
            val d = minOf(w, h) * .24f
            val mid = center
            val points = listOf(mid + Offset(0f, -d), mid + Offset(d, 0f), mid + Offset(0f, d), mid + Offset(-d, 0f))
            points.indices.forEach { i -> drawLine(gold.copy(alpha = .6f), points[i], points[(i + 1) % 4], 1.dp.toPx()) }
            drawCircle(gold.copy(alpha = .25f), radius = d * 1.35f, center = mid, style = Stroke(1.dp.toPx()))
            listOf(Offset(0f, 0f), Offset(w, 0f), Offset(0f, h), Offset(w, h)).forEach {
                drawCircle(gold, radius = 1.7.dp.toPx(), center = it)
            }
        }
        Icon(Icons.Default.LocalFlorist, null, Modifier.size(23.dp), tint = Color(0xFFF9D38E))
        Row(Modifier.align(Alignment.BottomCenter).padding(9.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Default.AutoAwesome, null, Modifier.size(10.dp), tint = gold)
            Text("%02d".format(Locale.ROOT, index), style = MaterialTheme.typography.labelSmall, color = gold)
        }
    }
}
