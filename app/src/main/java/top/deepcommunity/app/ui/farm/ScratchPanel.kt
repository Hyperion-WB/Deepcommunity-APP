package top.deepcommunity.app.ui.farm

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.deepcommunity.app.R
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlyphButton
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import top.deepcommunity.app.core.designsystem.component.controlMotionAllowed
import kotlin.math.ceil

private val themes = mapOf(
    200 to ("青禾小福" to R.drawable.scratch_jade),
    500 to ("柚光花笺" to R.drawable.scratch_peach),
    2000 to ("星夜寻宝" to R.drawable.scratch_indigo),
    3000 to ("锦鲤映霞" to R.drawable.scratch_ruby),
    5000 to ("鎏金福签" to R.drawable.scratch_gold)
)

@Composable
internal fun ScratchPanel(controller: ScratchController) {
    val state by controller.state.collectAsState()
    LaunchedEffect(controller) { controller.refresh() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(controller, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            controller.refreshIfDayChanged()
            // Sleep until the actual Beijing day boundary. Never poll while
            // the panel is off-screen or the activity is in the background.
            while (isActive) {
                delay(scratchMidnightDelay(System.currentTimeMillis()))
                controller.refreshIfDayChanged()
            }
        }
    }
    var choice by rememberSaveable { mutableIntStateOf(200) }
    var confirming by remember { mutableStateOf(false) }
    val data = state.status
    val receipt = data?.pending ?: data?.ticket
    val canPurchase = state.quotaFresh && data?.let { it.canBuy(it.pending?.price ?: choice) } == true
    LaunchedEffect(state.quotaFresh) { if (!state.quotaFresh) confirming = false }
    LaunchedEffect(data?.pending?.id) { data?.pending?.let { choice = it.price } }
    val price = data?.pending?.price ?: choice
    val tier = data?.tiers?.find { it.price == price }
    val feedback = LocalHapticFeedback.current
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("仅使用站内农场金币，不可转让或提现。购买时结算，刮开只展示结果。", style = MaterialTheme.typography.bodySmall)
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (data == null || state.uncertain != null) {
                GlyphTextButton(enabled = !state.busy, onClick = controller::refresh) { Text("刷新记录") }
                state.uncertain?.let { order ->
                    GlyphButton(enabled = !state.busy, onClick = controller::retryOrder) {
                        Text("重试原订单 · ${order.price} 金币")
                    }
                }
                return@Column
            }
            Text("余额 ${data.balance}   ·   今日已用 ${data.spent} / ${data.daily_cap}", style = MaterialTheme.typography.titleSmall)
            if (data.pending == null) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (amount in scratchPrices) FilterChip(selected = choice == amount, enabled = !state.busy,
                    onClick = { choice = amount; feedback.givePulse(Pulse.Selection) }, label = { Text("$amount") })
            }
            themes[price]?.let { (title, image) ->
                Image(painterResource(image), "$title · D 小妹", contentScale = ContentScale.Crop,
                    modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 340.dp)
                        .fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(18.dp)))
                Text("$title · 今日剩余 ${data.remaining(price)} 张", style = MaterialTheme.typography.titleMedium)
            }
            if (data.pending != null) {
                ScratchBoard(data.pending, state.busy, controller::reveal,
                    initialMasks = controller.masksFor(data.pending),
                    saveMasks = { controller.keepMasks(data.pending, it) })
                if (state.error != null) GlyphTextButton(onClick = controller::refresh, enabled = !state.busy) { Text("核对福签记录") }
            } else {
                if (receipt?.revealed == true && receipt.price == price) {
                    Text("命中 ${receipt.matches} 格 · 已入账 ${receipt.net} 金币", color = MaterialTheme.colorScheme.primary)
                    ScratchBoard(receipt, true, {})
                }
                if (tier != null) Text("最高 ${tier.maximum} 金币 · 理论返还率 ${tier.return_bps / 100.0}% · 至少保留 ${data.minimum_balance} 金币",
                    style = MaterialTheme.typography.bodySmall)
                GlyphButton(enabled = canPurchase && !state.busy, modifier = Modifier.fillMaxWidth(),
                    onClick = { confirming = true }) { Text("购买一张 · $price 金币") }
                if (!state.quotaFresh) Text("额度尚未确认，请刷新后核对。")
                else if (!data.canBuy(price)) Text("额度、余额或规则已变化，请刷新后核对。")
                GlyphTextButton(onClick = controller::refresh, enabled = !state.busy) { Text("刷新余额与记录") }
                data.history.take(5).forEach {
                    Text("${themes[it.price]?.first.orEmpty()} · ${it.price} 金币 · 入账 ${it.net}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    if (confirming && data != null && canPurchase) GlassAlertDialog(
        onDismissRequest = { confirming = false }, title = { Text("确认购买福签？") },
        text = { Text("将花费 $price 农场金币，今日该档还可购买 ${data.remaining(price)} 张。可能未中奖，确认后无法撤销。") },
        confirmButton = { GlyphTextButton(onClick = { confirming = false; controller.buy(price) }) { Text("确认购买") } },
        dismissButton = { GlyphTextButton(onClick = { confirming = false }) { Text("取消") } })
}

@Composable
internal fun ScratchBoard(ticket: ScratchTicket, busy: Boolean, reveal: (String) -> Unit,
    initialMasks: LongArray = longArrayOf(), saveMasks: (LongArray) -> Unit = {}) {
    val haptic = LocalHapticFeedback.current
    val motion = controlMotionAllowed()
    val ringColor = MaterialTheme.colorScheme.primary
    val cells = ticket.cells
    val masks = remember(ticket.id) { mutableStateMapOf<Int, Long>().apply {
        scratchMasks(ticket.cells.size, initialMasks).forEachIndexed { index, bits -> if (bits != 0L) put(index, bits) }
    } }
    val persist by rememberUpdatedState(saveMasks)
    val uncovered = masks.count { it.value.countOneBits() >= 16 }
    val submit by rememberUpdatedState(reveal)
    val cols = if (cells.size % 4 == 0) 4 else 3
    val rows = (cells.size + cols - 1) / cols
    if (rows == 0) return
    Text("幸运号码  " + ticket.winning_numbers.joinToString("   "), style = MaterialTheme.typography.titleSmall)
    val coat = remember { Brush.linearGradient(listOf(Color(0xff8398a2), Color(0xffdce6e6), Color(0xff9baeb6))) }
    Column(Modifier.fillMaxWidth().testTag("scratch-grid").pointerInput(ticket.id, busy, ticket.revealed) {
        if (busy || ticket.revealed) return@pointerInput
        fun scratch(point: Offset) {
            if (point.x < 0 || point.y < 0 || point.x >= size.width || point.y >= size.height) return
            val x = (point.x / size.width * cols * 8).toInt()
            val y = (point.y / size.height * rows * 4).toInt()
            val i = y / 4 * cols + x / 8
            if (i !in cells.indices) return
            var bits = masks[i] ?: 0L
            if (bits.countOneBits() >= 16) return
            for (v in (y % 4 - 1)..(y % 4 + 1)) for (u in (x % 8 - 1)..(x % 8 + 1))
                if (u in 0..7 && v in 0..3) bits = bits or (1L shl (v * 8 + u))
            masks[i] = bits
            if (bits.countOneBits() >= 16) haptic.givePulse(Pulse.Tick)
        }
        awaitEachGesture {
            val down = awaitFirstDown()
            val wasComplete = masks.count { it.value.countOneBits() >= 16 } == cells.size
            var last = down.position
            try {
                scratch(last)
                do {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    val step = change.position - last
                    val count = ceil(step.getDistance() / 6.dp.toPx()).toInt().coerceIn(1, 100)
                    for (k in 1..count) scratch(last + step * (k.toFloat() / count))
                    last = change.position
                    change.consume()
                } while (change.pressed)
            } finally {
                // Commit progress once per gesture, including cancellation.
                persist(LongArray(cells.size) { masks[it] ?: 0L })
            }
            if (!wasComplete && masks.count { it.value.countOneBits() >= 16 } == cells.size)
                submit(ticket.id)
        }
    }) {
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth()) {
                repeat(cols) { col ->
                    val i = row * cols + col
                    val cell = cells.getOrNull(i)
                    val bits = masks[i] ?: 0L
                    val open = ticket.revealed || bits.countOneBits() >= 16
                    val win = open && cell?.number in ticket.winning_numbers
                    val shape = RoundedCornerShape(14.dp)
                    val ring = remember(ticket.id, i) { Animatable(0f) }
                    LaunchedEffect(win, motion) {
                        if (win && motion) ring.animateTo(1f, tween(260))
                        else ring.snapTo(if (win) 1f else 0f)
                    }
                    Box(Modifier.weight(1f).height(64.dp).padding(2.dp).clip(shape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .then(if (open) Modifier else Modifier.clearAndSetSemantics { contentDescription = "未刮开" })
                        .drawWithContent {
                            drawContent()
                            if (!open) {
                                val dx = size.width / 8
                                val dy = size.height / 4
                                for (j in 0..31) if (bits and (1L shl j) == 0L)
                                    drawRect(coat, Offset(j % 8 * dx, j / 8 * dy), Size(dx + 1, dy + 1))
                            } else if (win && ring.value > 0f) {
                                // Ink traces the matched number; all prize values remain legible.
                                val stroke = 2.dp.toPx()
                                val dx = 5.dp.toPx()
                                val dy = 4.dp.toPx()
                                drawArc(ringColor, startAngle = -84f, sweepAngle = 360f * ring.value,
                                    useCenter = false, topLeft = Offset(dx, dy),
                                    size = Size((size.width - 2 * dx).coerceAtLeast(1f),
                                        (size.height - 2 * dy).coerceAtLeast(1f)),
                                    style = Stroke(width = stroke, cap = StrokeCap.Round))
                            }
                        }, contentAlignment = Alignment.Center) {
                        if (cell != null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(cell.number.toString(), style = MaterialTheme.typography.titleMedium)
                            Text(cell.prize.toString(), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
    if (!ticket.revealed) {
        GlyphButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
            haptic.givePulse(Pulse.Confirm)
            persist(LongArray(cells.size) { masks[it] ?: 0L })
            submit(ticket.id)
        }) { Text("一键刮开 · $uncovered / ${cells.size}") }
    }
}
