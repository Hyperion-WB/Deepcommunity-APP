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
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import top.deepcommunity.app.R
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlyphButton
import top.deepcommunity.app.core.designsystem.component.GlyphOutlinedButton
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import top.deepcommunity.app.core.designsystem.component.controlMotionAllowed
import top.deepcommunity.app.data.model.GroupRoomDto
import kotlin.math.ceil

private val themes = mapOf(
    200 to ("青禾小福" to R.drawable.scratch_jade),
    500 to ("柚光花笺" to R.drawable.scratch_peach),
    2000 to ("星夜寻宝" to R.drawable.scratch_indigo),
    3000 to ("锦鲤映霞" to R.drawable.scratch_ruby),
    5000 to ("鎏金福签" to R.drawable.scratch_gold),
    20000 to ("御霄福签" to R.drawable.scratch_celestial)
)

private fun scratchName(price: Int) = themes[price]?.first ?: "福签"
private fun coins(value: Long) = java.text.NumberFormat.getIntegerInstance(java.util.Locale.CHINA).format(value)

@Composable
internal fun ScratchPanel(controller: ScratchController) {
    val state by controller.state.collectAsState()
    LaunchedEffect(controller) { controller.refresh() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(controller, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            controller.refreshIfDayChanged()
            // Sleep until Beijing midnight. There is no polling off-screen.
            while (isActive) {
                delay(scratchMidnightDelay(System.currentTimeMillis()))
                controller.refreshIfDayChanged()
            }
        }
    }
    var choice by rememberSaveable { mutableIntStateOf(200) }
    var quantity by rememberSaveable { mutableIntStateOf(1) }
    var confirming by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var historyExpanded by rememberSaveable { mutableStateOf(false) }
    var oddsExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedReceipt by rememberSaveable { mutableStateOf<String?>(null) }
    val data = state.status
    val maxQuantity = data?.maxQuantity(choice) ?: 0
    val pending = data?.pending
    val batch = data?.batch?.takeIf { pending != null || it.price == choice }
    val price = pending?.price ?: choice
    val tier = data?.tiers?.find { it.price == price }
    val count = quantity.coerceIn(1, maxQuantity.coerceAtLeast(1))
    val canPurchase = state.quotaFresh && data?.canBuy(choice, count) == true &&
        !state.busy && state.uncertain == null
    LaunchedEffect(state.quotaFresh) { if (!state.quotaFresh) confirming = null }
    LaunchedEffect(data?.tiers) {
        val tiers = data?.tiers.orEmpty()
        if (tiers.isNotEmpty() && tiers.none { it.price == choice }) choice = tiers.first().price
    }
    LaunchedEffect(pending?.id) { pending?.let {
        choice = it.price
        quantity = 1
        selectedReceipt = null
    } }
    LaunchedEffect(maxQuantity) {
        if (maxQuantity > 0 && quantity > maxQuantity) quantity = maxQuantity
    }
    val feedback = LocalHapticFeedback.current
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("仅使用站内农场金币，不可转让或提现。购买扣款，全部刮开后由服务器一次结算。",
                style = MaterialTheme.typography.bodySmall)
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (data == null || state.uncertain != null) {
                GlyphTextButton(enabled = !state.busy, onClick = controller::refresh) { Text("刷新记录") }
                state.uncertain?.let { order ->
                    Text("购买结果尚未确认，核对前不会创建新订单。", style = MaterialTheme.typography.bodySmall)
                    GlyphButton(enabled = !state.busy, onClick = controller::retryOrder) {
                        Text("重试原订单 · ${order.quantity} 张 · ${coins(order.price.toLong() * order.quantity)} 金币")
                    }
                }
                return@Column
            }
            Text("余额 ${coins(data.balance)}   ·   今日已用 ${coins(data.spent)} / ${coins(data.daily_cap)}",
                style = MaterialTheme.typography.titleSmall)
            if (pending == null) Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (item in data.tiers) FilterChip(selected = choice == item.price, enabled = !state.busy,
                    onClick = {
                        choice = item.price; quantity = 1; selectedReceipt = null
                        feedback.givePulse(Pulse.Selection)
                    }, label = { Text("${item.price}") })
            }
            themes[price]?.let { (title, image) ->
                Image(painterResource(image), "$title · D 小妹", contentScale = ContentScale.Crop,
                    modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 340.dp)
                        .fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(18.dp)))
            }
            Text("${scratchName(price)} · 今日该档剩余 ${data.remaining(price)} 张", style = MaterialTheme.typography.titleMedium)
            if (batch != null) {
                val settled = batch.tickets.filter { it.revealed }
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("本批福签 · ${batch.quantity - batch.remaining} / ${batch.quantity} 已揭晓",
                            style = MaterialTheme.typography.titleSmall)
                        Text("已确认入账 ${coins(settled.sumOf { it.net ?: 0L })} 金币",
                            style = MaterialTheme.typography.bodySmall)
                        if (batch.remaining > 0) {
                            GlyphButton(enabled = !state.busy, modifier = Modifier.fillMaxWidth(),
                                onClick = { controller.revealBatch(batch.id); feedback.givePulse(Pulse.Confirm) }) {
                                Text("一键刮开本批剩余 ${batch.remaining} 张")
                            }
                        }
                        if (settled.isNotEmpty()) {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                settled.forEachIndexed { index, ticket ->
                                    FilterChip(selected = selectedReceipt == ticket.id,
                                        enabled = !state.busy,
                                        onClick = { selectedReceipt = if (selectedReceipt == ticket.id) null else ticket.id },
                                        label = { Text("第 ${(ticket.batch_index ?: index) + 1} 张") })
                                }
                            }
                        }
                    }
                }
            }
            if (pending != null) {
                Text(if (pending.batch_id != null) "正在刮开第 ${(pending.batch_index ?: 0) + 1} 张"
                    else "拖动手指逐格刮开，结果以服务器确认后展示。", style = MaterialTheme.typography.bodySmall)
                ScratchBoard(pending, state.busy, controller::reveal,
                    initialMasks = controller.masksFor(pending),
                    saveMasks = { controller.keepMasks(pending, it) }, scratch = controller::scratch)
                if (state.error != null) GlyphTextButton(onClick = controller::refresh, enabled = !state.busy) { Text("核对福签记录") }
            } else {
                val recent = data.ticket?.takeIf { it.price == choice && it.revealed }
                if (recent != null && selectedReceipt == null && (batch == null || batch.quantity == 1)) {
                    // Keep the real returned receipt in the viewport (also supports the
                    // legacy single-ticket interaction test). Do not show a pending win.
                    ScratchSettledTicket(recent, controller, state.busy)
                }
                if (tier != null) {
                    Text("最高 ${coins(tier.maximum)} 金币 · 理论返还率 ${tier.return_bps / 100.0}% · 保留 ${data.minimum_balance} 金币",
                        style = MaterialTheme.typography.bodySmall)
                    if (tier.odds.isNotEmpty()) {
                        GlyphTextButton(onClick = { oddsExpanded = !oddsExpanded }) {
                            Text(if (oddsExpanded) "收起奖项概率" else "查看奖项概率")
                        }
                        if (oddsExpanded) tier.odds.forEach { chance ->
                            Text("${chance.multiplier} 倍 · ${chance.bps / 100.0}%",
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (maxQuantity > 1) {
                    Text("购买数量 · 单笔最多 $maxQuantity 张", style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlyphOutlinedButton(enabled = !state.busy && count > 1,
                            onClick = { quantity = count - 1; feedback.givePulse(Pulse.Selection) }) { Text("−") }
                        Text("$count 张", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        GlyphOutlinedButton(enabled = !state.busy && count < maxQuantity,
                            onClick = { quantity = count + 1; feedback.givePulse(Pulse.Selection) }) { Text("+") }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 5, 10, maxQuantity).filter { it <= maxQuantity }.distinct().forEach { n ->
                            FilterChip(selected = count == n, enabled = !state.busy,
                                onClick = { quantity = n; feedback.givePulse(Pulse.Selection) },
                                label = { Text("${n} 张") })
                        }
                    }
                }
                GlyphButton(enabled = canPurchase, modifier = Modifier.fillMaxWidth(),
                    onClick = { confirming = choice to count }) {
                    Text(if (count == 1) "购买一张 · $choice 金币" else "购买 ${count} 张 · ${coins(choice.toLong() * count)} 金币")
                }
                if (!state.quotaFresh) Text("额度尚未确认，请刷新后核对。")
                else if (!data.canBuy(price, count)) Text("今日额度或可用余额不足，无法继续购买。")
            }
            val picked = selectedReceipt?.let(data::findReceipt)
            if (picked?.revealed == true) {
                Text("查看已结算福签", style = MaterialTheme.typography.titleSmall)
                ScratchSettledTicket(picked, controller, state.busy)
            }
            GlyphTextButton(onClick = controller::refresh, enabled = !state.busy) { Text("刷新余额与记录") }
            if (data.badges.isNotEmpty()) {
                Text("福签成就 · ${data.badges.count { it.unlocked }} / ${data.badges.size}",
                    style = MaterialTheme.typography.titleSmall)
                data.badges.forEach { badge ->
                    Text("${if (badge.unlocked) "已获得" else "未解锁"} · ${badge.name}${if (badge.description.isNotBlank()) " · ${badge.description}" else ""}",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            if (data.history.isNotEmpty()) {
                GlyphTextButton(onClick = { historyExpanded = !historyExpanded }) {
                    Text(if (historyExpanded) "收起购买记录" else "查看购买记录")
                }
                if (historyExpanded) data.history.forEach { item ->
                    GlyphTextButton(enabled = item.revealed && !state.busy,
                        modifier = Modifier.fillMaxWidth(), onClick = { selectedReceipt = item.id }) {
                        Text("${scratchName(item.price)} · ${item.price} 金币 · " +
                            if (item.revealed) "已入账 ${item.net ?: 0}" else "未结算")
                    }
                }
            }
        }
    }
    confirming?.let { (confirmedPrice, confirmedQuantity) ->
        if (data != null && state.quotaFresh && data.canBuy(confirmedPrice, confirmedQuantity) && !state.busy) GlassAlertDialog(
            onDismissRequest = { confirming = null }, title = { Text("确认购买福签？") },
            text = { Text("购买 ${confirmedQuantity} 张，将花费 ${coins(confirmedPrice.toLong() * confirmedQuantity)} 农场金币。今日该档还可购买 ${data.remaining(confirmedPrice)} 张，可能未中奖，确认后无法撤销。") },
            confirmButton = { GlyphTextButton(onClick = {
                confirming = null
                controller.buy(confirmedPrice, confirmedQuantity)
            }) { Text("确认购买") } },
            dismissButton = { GlyphTextButton(onClick = { confirming = null }) { Text("取消") } })
        else LaunchedEffect(confirmedPrice, confirmedQuantity) { confirming = null }
    }
}

@Composable
private fun ScratchSettledTicket(ticket: ScratchTicket, controller: ScratchController, busy: Boolean) {
    if (!ticket.revealed) return
    Text("命中 ${ticket.matches ?: 0} 格 · 已入账 ${ticket.net ?: 0} 金币", color = MaterialTheme.colorScheme.primary)
    ScratchBoard(ticket, true, {})
    if (ticket.shareable) key(ticket.id) { ScratchShareControl(ticket, controller, !busy) }
}

@Composable
private fun ScratchShareControl(ticket: ScratchTicket, controller: ScratchController, enabled: Boolean) {
    val scope = rememberCoroutineScope()
    var rooms by remember { mutableStateOf<List<GroupRoomDto>?>(null) }
    var target by remember { mutableStateOf<GroupRoomDto?>(null) }
    var query by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(emptySet<String>()) }
    var message by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    fun work(action: suspend () -> Unit) {
        if (sending) return
        sending = true
        message = null
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = false to farmFeedback(e) }
            finally { sending = false }
        }
    }
    GlyphTextButton(enabled = enabled && !sending,
        onClick = { work { query = ""; rooms = controller.shareRooms(ticket.id) } }) {
        Text(if (sending) "处理中…" else "分享到已加入群聊")
    }
    message?.let { (ok, text) -> Text(text, color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
    rooms?.let { joined ->
        GlassAlertDialog(onDismissRequest = { rooms = null }, title = { Text("选择已加入的群聊") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (joined.isEmpty()) Text("你还没有加入群聊。")
                else {
                    OutlinedTextField(query, { query = it.take(80) }, Modifier.fillMaxWidth(),
                        label = { Text("搜索群名") }, singleLine = true)
                    val matches = joined.filter { it.name.contains(query.trim(), ignoreCase = true) }
                    if (matches.isEmpty()) Text("没有匹配的群聊。")
                    matches.take(30).forEach { room ->
                        GlyphTextButton(onClick = { target = room; rooms = null }, modifier = Modifier.fillMaxWidth(),
                            enabled = room.id !in sent) {
                            Text(room.name.ifBlank { "未命名群聊" } + if (room.id in sent) " · 已分享" else "")
                        }
                    }
                    if (matches.size > 30) Text("还有其他群聊，可以继续搜索。")
                }
            } }, confirmButton = { GlyphTextButton(onClick = { rooms = null }) { Text("关闭") } })
    }
    target?.let { room ->
        GlassAlertDialog(onDismissRequest = { target = null }, title = { Text("发送福签卡片？") },
            text = { Text("将已结算的${scratchName(ticket.price)}卡片发送到「${room.name.ifBlank { "未命名群聊" }}」。") },
            confirmButton = { GlyphTextButton(enabled = enabled && !sending && room.id !in sent,
                onClick = {
                    target = null
                    work {
                        val result = controller.share(ticket.id, room.id)
                        sent = sent + room.id
                        message = true to result
                    }
                }) { Text("确认分享") } },
            dismissButton = { GlyphTextButton(onClick = { target = null }) { Text("取消") } })
    }
}

@Composable
internal fun ScratchBoard(ticket: ScratchTicket, busy: Boolean, reveal: (String) -> Unit,
    initialMasks: LongArray = longArrayOf(), saveMasks: (LongArray) -> Unit = {},
    scratch: (String, List<Int>) -> Unit = { _, _ -> }) {
    val haptic = LocalHapticFeedback.current
    val motion = controlMotionAllowed()
    val ringColor = MaterialTheme.colorScheme.primary
    val cells = ticket.cells
    val masks = remember(ticket.id) { mutableStateMapOf<Int, Long>().apply {
        scratchMasks(ticket.cells.size, initialMasks).forEachIndexed { index, bits -> if (bits != 0L) put(index, bits) }
    } }
    val persist by rememberUpdatedState(saveMasks)
    val submit by rememberUpdatedState(reveal)
    val submitCells by rememberUpdatedState(scratch)
    val authoritative = cells.indices.filter { ticket.isCellOpen(it) }.toSet()
    val confirmedCount = authoritative.size
    fun pendingMarks() = cells.indices.filter { it !in authoritative && (masks[it] ?: 0L).countOneBits() >= 16 }
    val queued = pendingMarks()
    val cols = when {
        cells.size >= 30 -> 5
        cells.size % 4 == 0 -> 4
        else -> 3
    }
    val rows = (cells.size + cols - 1) / cols
    if (rows == 0) return
    Text("幸运号码  " + ticket.winning_numbers.joinToString("   "), style = MaterialTheme.typography.titleSmall)
    val coat = remember { Brush.linearGradient(listOf(Color(0xff8398a2), Color(0xffdce6e6), Color(0xff9baeb6))) }
    Column(Modifier.fillMaxWidth().testTag("scratch-grid").pointerInput(ticket.id, busy, ticket.revealed, authoritative) {
        if (busy || ticket.revealed) return@pointerInput
        fun scratchAt(point: Offset) {
            if (point.x < 0 || point.y < 0 || point.x >= size.width || point.y >= size.height) return
            val x = (point.x / size.width * cols * 8).toInt()
            val y = (point.y / size.height * rows * 4).toInt()
            val i = y / 4 * cols + x / 8
            if (i !in cells.indices || i in authoritative) return
            var bits = masks[i] ?: 0L
            if (bits.countOneBits() >= 16) return
            for (v in (y % 4 - 1)..(y % 4 + 1)) for (u in (x % 8 - 1)..(x % 8 + 1))
                if (u in 0..7 && v in 0..3) bits = bits or (1L shl (v * 8 + u))
            masks[i] = bits
            if (bits.countOneBits() >= 16) haptic.givePulse(Pulse.Tick)
        }
        awaitEachGesture {
            val down = awaitFirstDown()
            var last = down.position
            var ended = false
            try {
                scratchAt(last)
                do {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    val step = change.position - last
                    val count = ceil(step.getDistance() / 6.dp.toPx()).toInt().coerceIn(1, 100)
                    for (k in 1..count) scratchAt(last + step * (k.toFloat() / count))
                    last = change.position
                    change.consume()
                    if (!change.pressed) ended = true
                } while (change.pressed)
            } finally {
                // Preserve visual strokes on cancellation, but do not trigger network
                // writes during an interrupted gesture or when the panel is closed.
                persist(LongArray(cells.size) { masks[it] ?: 0L })
            }
            val marks = pendingMarks()
            if (ended && marks.isNotEmpty()) submitCells(ticket.id, marks)
        }
    }) {
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth()) {
                repeat(cols) { col ->
                    val i = row * cols + col
                    val cell = cells.getOrNull(i)
                    val bits = masks[i] ?: 0L
                    val open = i in authoritative
                    val localReady = bits.countOneBits() >= 16
                    val win = open && cell?.number?.let { it in ticket.winning_numbers } == true
                    val shape = RoundedCornerShape(14.dp)
                    val ring = remember(ticket.id, i) { Animatable(0f) }
                    LaunchedEffect(win, motion) {
                        if (win && motion) ring.animateTo(1f, tween(260))
                        else ring.snapTo(if (win) 1f else 0f)
                    }
                    Box(Modifier.weight(1f).height(64.dp).padding(2.dp).clip(shape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .then(if (open || cell == null) Modifier else Modifier.clearAndSetSemantics {
                            contentDescription = if (localReady) "第 ${i + 1} 格，等待服务器确认" else "刮开第 ${i + 1} 格"
                            if (!busy && !ticket.revealed) onClick(label = "刮开") {
                                masks[i] = 0xffffffffL
                                persist(LongArray(cells.size) { masks[it] ?: 0L })
                                submitCells(ticket.id, pendingMarks())
                                true
                            }
                        })
                        .drawWithContent {
                            drawContent()
                            if (!open && !localReady && cell != null) {
                                val dx = size.width / 8
                                val dy = size.height / 4
                                for (j in 0..31) if (bits and (1L shl j) == 0L)
                                    drawRect(coat, Offset(j % 8 * dx, j / 8 * dy), Size(dx + 1, dy + 1))
                            } else if (win && ring.value > 0f) {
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
                        // Hidden fields do not enter the Compose text tree at all, even
                        // if a legacy server accidentally returns nonzero values.
                        if (open && cell != null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(cell.number.toString(), style = MaterialTheme.typography.titleMedium)
                            Text(cell.prize.toString(), style = MaterialTheme.typography.labelSmall)
                        } else if (localReady) Text("待确认", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
    if (!ticket.revealed) {
        Text("服务器已确认 $confirmedCount / ${cells.size} 格", style = MaterialTheme.typography.labelSmall)
        if (queued.isNotEmpty()) GlyphTextButton(enabled = !busy, modifier = Modifier.fillMaxWidth(),
            onClick = { submitCells(ticket.id, queued) }) { Text("核对已刮格 · ${queued.size} 格") }
        GlyphButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
            haptic.givePulse(Pulse.Confirm)
            persist(LongArray(cells.size) { masks[it] ?: 0L })
            submit(ticket.id)
        }) { Text("一键刮开 · $confirmedCount / ${cells.size}") }
    }
}
