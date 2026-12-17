package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import top.deepcommunity.app.core.designsystem.component.LiquidDialogButton
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.FarmMarketPoint
import top.deepcommunity.app.data.model.FarmMarketQuote
import top.deepcommunity.app.data.model.marketTimeline

private val beijingTime = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneOffset.ofHours(8))

@Composable
internal fun FarmMarketTrendButton(
    api: FarmApi,
    itemId: String,
    itemName: String,
    modifier: Modifier = Modifier,
) {
    var open by remember(itemId) { mutableStateOf(false) }
    GlyphTextButton(onClick = { open = true },
        modifier = modifier.semantics { contentDescription = "$itemName 价格走势" }) { Text("看走势") }
    if (open) FarmMarketTrendDialog(api, itemId, itemName, onDismiss = { open = false })
}

@Composable
internal fun FarmMarketTrendDialog(
    api: FarmApi,
    itemId: String,
    itemName: String,
    onDismiss: () -> Unit,
) {
    var attempt by remember(api, itemId) { mutableIntStateOf(0) }
    var result by remember(api, itemId) { mutableStateOf<FarmMarketQuote?>(null) }
    var loading by remember(api, itemId) { mutableStateOf(true) }
    var error by remember(api, itemId) { mutableStateOf<String?>(null) }

    LaunchedEffect(api, itemId, attempt) {
        loading = true
        error = null
        try {
            val quote = farmBody(api.marketQuote(itemId))
            require(quote.price > 0)
            result = quote
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = farmFeedback(failure)
        } finally {
            loading = false
        }
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$itemName · 今日行情") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (loading) {
                    Text(if (result == null) "正在读取今日行情…" else "正在刷新，暂显示上次报价。",
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                error?.let { message ->
                    Text(if (result == null) "无法加载行情：$message" else "刷新失败，以下是上次报价。$message",
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error)
                }
                result?.let { FarmMarketQuoteContent(it) }
            }
        },
        dismissButton = {
            GlyphTextButton(onClick = { attempt++ }, enabled = !loading) {
                Text(if (error != null) "重试" else "刷新")
            }
        },
        confirmButton = { LiquidDialogButton("关闭", true, onDismiss) },
        emphasis = ModalGlassEmphasis.Reading,
    )
}

@Composable
private fun FarmMarketQuoteContent(quote: FarmMarketQuote) {
    val points = remember(quote.series) { quote.series.marketTimeline() }
    val nextAt = quote.nextAt?.takeIf { it in 1..4102444800L }
    val nextTime = nextAt?.let { beijingTime.format(Instant.ofEpochSecond(it)) }
    // Retain the selected timestamp on an in-day refresh. Date rollover or missing point returns to latest.
    val dayKey = nextAt?.let { Math.floorDiv(it + 28_800L - 600L, 86_400L) }
    var selectedMinute by remember(dayKey) { mutableStateOf<Int?>(null) }
    val foundIndex = points.indexOfFirst { it.minuteOfDay == selectedMinute }
    val index = if (foundIndex >= 0) foundIndex else points.lastIndex
    val selected = points.getOrNull(index)
    val priceLabel = when (quote.side) { "buy" -> "集市报价"; "sell" -> "收购报价"; else -> "当前报价" }
    Text("$priceLabel ${quote.price} 金币 / 份", style = MaterialTheme.typography.titleMedium)
    Text("北京时间" + (nextTime?.let { " · 下档 $it" } ?: ""),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    when (points.size) {
        0 -> Text("今日暂无可绘制的价格记录。")
        1 -> Text("目前仅有 ${selected?.timeText} · ${selected?.price} 金币一条记录，等下一档报价后即可查看走势。")
        else -> {
            // Only server-delivered observations participate in min/max or the chart.
            val minimum = points.minOf { it.price }
            val maximum = points.maxOf { it.price }
            val difference = points.last().price.toLong() - points.first().price
            val change = if (difference == 0L) "较首档持平" else "较首档 ${if (difference > 0) "+" else ""}$difference"
            Text("最低 $minimum · 最高 $maximum 金币 · $change", style = MaterialTheme.typography.bodySmall)
            FarmPriceLine(points, index, minimum, maximum)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(points.first().timeText, style = MaterialTheme.typography.labelSmall)
                Text(points.last().timeText, style = MaterialTheme.typography.labelSmall)
            }
            if (selected != null) {
                val marker = "${selected.timeText} · ${selected.price} 金币"
                Text(marker, style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = index.toFloat(),
                    onValueChange = { selectedMinute = points[it.roundToInt().coerceIn(0, points.lastIndex)].minuteOfDay },
                    valueRange = 0f..points.lastIndex.toFloat(),
                    modifier = Modifier.fillMaxWidth().semantics {
                        contentDescription = "查看每档行情，北京时间"
                        stateDescription = marker
                    },
                )
            }
        }
    }
    if (quote.floor != null && quote.ceiling != null && quote.floor > 0 && quote.ceiling >= quote.floor) {
        Text("保底 ${quote.floor} · 封顶 ${quote.ceiling} 金币", style = MaterialTheme.typography.bodySmall)
    }
    val factors = buildList {
        quote.sellers?.takeIf { it >= 0 }?.let {
            val traders = when (quote.side) { "buy" -> "买家"; "sell" -> "卖家"; else -> "交易者" }
            add("计入行情的$traders $it 人")
        }
        quote.seasonPercent?.takeIf { it != 0 }?.let { add("季节 ${if (it > 0) "+" else ""}$it%") }
        quote.weatherPercent?.takeIf { it != 0 }?.let { add("天气 ${if (it > 0) "+" else ""}$it%") }
    }
    if (factors.isNotEmpty()) Text(factors.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
    Text("行情为参考，实际成交以购买或出售确认页为准。",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun FarmPriceLine(points: List<FarmMarketPoint>, selectedIndex: Int, minimum: Int, maximum: Int) {
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(108.dp)) {
        val inset = 6.dp.toPx()
        val width = (size.width - inset * 2).coerceAtLeast(1f)
        val height = (size.height - inset * 2).coerceAtLeast(1f)
        val duration = (points.last().minuteOfDay - points.first().minuteOfDay).coerceAtLeast(1)
        val spread = (maximum.toLong() - minimum).coerceAtLeast(1L).toFloat()
        for (i in 0..2) {
            val y = inset + i * height / 2
            drawLine(colors.outlineVariant.copy(alpha = .7f), Offset(inset, y), Offset(inset + width, y), strokeWidth = 1.dp.toPx())
        }
        fun offset(point: FarmMarketPoint): Offset = Offset(
            x = inset + (point.minuteOfDay - points.first().minuteOfDay).toFloat() / duration * width,
            y = inset + if (minimum == maximum) height / 2 else height * (1 - (point.price - minimum).toFloat() / spread),
        )
        val line = Path()
        // The old server gives hourly points, the current server uses ten-minute slots.
        val interval = if (points.all { it.minute == 0 }) 60 else 10
        points.forEachIndexed { i, point ->
            val vector = offset(point)
            val before = points.getOrNull(i - 1)?.let { point.minuteOfDay - it.minuteOfDay == interval } == true
            val after = points.getOrNull(i + 1)?.let { it.minuteOfDay - point.minuteOfDay == interval } == true
            if (before) line.lineTo(vector.x, vector.y) else line.moveTo(vector.x, vector.y)
            if (!before && !after) drawCircle(colors.primary, radius = 2.25.dp.toPx(), center = vector)
        }
        drawPath(line, colors.primary, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        val marker = offset(points[selectedIndex.coerceIn(0, points.lastIndex)])
        drawLine(colors.primary.copy(alpha = .34f), Offset(marker.x, inset), Offset(marker.x, inset + height), strokeWidth = 1.dp.toPx())
        drawCircle(colors.surface, radius = 5.dp.toPx(), center = marker)
        drawCircle(colors.primary, radius = 3.5.dp.toPx(), center = marker)
    }
}
