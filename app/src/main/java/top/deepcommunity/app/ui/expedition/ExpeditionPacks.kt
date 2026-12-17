package top.deepcommunity.app.ui.expedition

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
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
private const val PACK_FIRST_DELAY = 110L
private const val PACK_CARD_DELAY = 145L
private const val PACK_FLIP_DURATION = 475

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
    shakeAvailable: Boolean = true
) {
    val profile = ui.profile ?: return
    val draw = profile.draw
    val catalog = remember(profile.cards) { profile.cards.associateBy { it.id } }
    var selectedCount by rememberSaveable { mutableIntStateOf(0) }
    var selectedTotal by rememberSaveable { mutableIntStateOf(0) }
    var seenShake by remember { mutableIntStateOf(shakeRequest) }
    val receipt = ui.receipt?.takeIf { it.type == "draw" && it.drawItems().isNotEmpty() }
    val quote = if (selectedCount > 0) SupplyQuote(selectedCount, selectedTotal) else null
    fun clearQuote() { selectedCount = 0; selectedTotal = 0 }
    val feedback = LocalHapticFeedback.current
    fun openQuote(count: Int): Boolean {
        val total = expeditionQuote(draw.cost, count) ?: return false
        if (ui.busy || receipt != null || quote != null ||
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
            if (shakeAvailable && shakeEnabled && openQuote(1)) feedback.givePulse(Pulse.Selection)
        }
    }
    val until = (draw.guarantee - profile.pity).coerceAtLeast(1)
    val worst = draw.cost.toLong() * until
    LazyColumn(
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
                    Text("用菜园金币收集卡牌。抽到重复卡会转成碎片，可兑换指定卡牌。")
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
                    Text("卡牌和碎片仅限当前账号，不支持交易或提现。抽卡只收菜园金币，不接入充值。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item("pity") {
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("典藏保底 · ${profile.pity} / ${draw.guarantee}", style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(
                        progress = { if (draw.guarantee > 0) (profile.pity.toFloat() / draw.guarantee).coerceIn(0f, 1f) else 0f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("最多再抽 $until 次可得典藏，按现价需要 ${coinsText(worst)} 金币。不保证是尚未拥有的卡。")
                    Text("单抽、十连共用保底；抽到典藏后重新累计，没有额外十连保底。",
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
        item("shake") {
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("摇一摇打开单抽确认", style = MaterialTheme.typography.titleSmall)
                        Text(if (shakeAvailable) "只在补给包页生效，摇动不会直接扣金币。" else "这台设备未提供摇动传感器，仍可点按钮抽卡。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = shakeAvailable && shakeEnabled, enabled = shakeAvailable,
                        onCheckedChange = onShakeEnabledChange)
                }
            }
        }
    }
    if (quote != null && receipt == null) {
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
    val feedback = LocalHapticFeedback.current
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        coroutineScope {
            flips.forEachIndexed { index, angle ->
                launch {
                    delay(PACK_FIRST_DELAY + PACK_CARD_DELAY * index)
                    angle.animateTo(180f, tween(PACK_FLIP_DURATION, easing = FastOutSlowInEasing))
                }
            }
        }
        settled = true
        feedback.givePulse(Pulse.Confirm)
    }
    val heading = if (results.size > 1) "十连抽结果" else if (results.any { it.guaranteed }) "典藏保底达成" else "补给已开启"
    val details = "花费 ${coinsText(receipt.coinsSpent)} 金币 · ${results.count { !it.duplicate }} 张新卡 · +${results.sumOf { it.shardsAdded }} 碎片"
    val content: @Composable ColumnScope.() -> Unit = {
        Text(heading, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(if (playing) "正在依次翻牌" else details, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            if (playing) OutlinedButton(onClick = { settled = true }) { Text("跳过翻牌") }
            Button(onClick = finish) { Text("完成") }
        }
        if (isText) {
            LazyColumn(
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
                LazyVerticalGrid(columns = GridCells.Fixed(columns), modifier = if (results.size == 1)
                    Modifier.widthIn(max = 275.dp).fillMaxWidth().align(Alignment.Center)
                    else Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    gridItemsIndexed(results, key = { index, _ -> index }) { index, item ->
                        ExpeditionFlipCard(
                            item, catalog[item.cardId], index, playing,
                            if (playing) flips[index].value else 180f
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
    add(if (item.duplicate) "重复 · +${item.shardsAdded} 碎片" else "新卡")
}.joinToString(" · ")

@Composable
private fun ExpeditionFlipCard(item: ExpeditionDrawItem, card: ExpeditionCard?, index: Int, playing: Boolean, angle: Float) {
    val density = LocalDensity.current
    // A stable measured face/back footprint keeps the next card from jumping during flips.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val height = (maxWidth + 82.dp * density.fontScale.coerceIn(1f, 2f)).coerceAtLeast(132.dp)
        Box(Modifier.fillMaxWidth().height(height).graphicsLayer {
            rotationY = if (!playing) 0f else if (angle < 90f) angle else angle - 180f
            cameraDistance = with(density) { 32.dp.toPx() }
        }) {
            if (playing && angle < 90f) ExpeditionPackBack(index + 1)
            else if (card != null) ExpeditionCardFace(card, isText = false, modifier = Modifier.fillMaxSize(),
                label = resultLabel(item), showEffects = false)
            else Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(14.dp)) {
                Text("卡牌 ${item.cardId} · ${resultLabel(item)}", Modifier.padding(12.dp))
            }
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
