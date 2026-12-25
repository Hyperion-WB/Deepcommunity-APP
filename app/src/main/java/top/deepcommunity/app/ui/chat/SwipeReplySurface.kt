package top.deepcommunity.app.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed

/** Horizontal touch slop leaves vertical timeline scrolling and child taps alone. */
@Composable
internal fun SwipeReplySurface(
    key: String,
    own: Boolean,
    onReply: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val threshold = with(LocalDensity.current) { 64.dp.toPx() }
    val logicalSide = if (own) -1f else 1f
    val direction = logicalSide * if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val haptic = LocalHapticFeedback.current
    val reply by rememberUpdatedState(onReply)
    val allowMotion by rememberUpdatedState(rememberThemeMotionAllowed())
    var drag by remember(key) { mutableStateOf(SwipeReplyDrag()) }
    val settle = remember(key) { Animatable(1f) }
    var settleJob by remember(key) { mutableStateOf<Job?>(null) }
    var dragging by remember(key) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val ringInk = colors.primary
    val ringFill = colors.surface
    fun finish(release: Boolean) {
        val shouldReply = release && drag.canReply(threshold)
        settleJob?.cancel()
        // Prepare the return animation at 1 before giving up direct finger tracking.
        settleJob = scope.launch {
            settle.snapTo(1f)
            dragging = false
            if (shouldReply) reply()
            // The critically damped spring returns naturally without a rigid end stop.
            if (allowMotion) settle.animateTo(0f, spring(dampingRatio = .96f,
                stiffness = 360f, visibilityThreshold = .001f))
            else settle.snapTo(0f)
            drag = SwipeReplyDrag()
        }
    }
    Box(
        modifier = Modifier.pointerInput(key, direction, threshold, haptic) {
            detectHorizontalDragGestures(
                onDragStart = {
                    val returning = if (dragging) 1f else settle.value.coerceIn(0f, 1f)
                    val current = SwipeReplyDrag.regrab(
                        drag.visualShift(threshold) * returning,
                        drag.visualProgress(threshold) * returning,
                    )
                    settleJob?.cancel()
                    drag = current
                    dragging = true
                },
                onHorizontalDrag = { change, amount ->
                    change.consume()
                    val next = drag.advance(amount * direction, threshold)
                    if (next.signaled && !drag.signaled) haptic.givePulse(Pulse.Selection)
                    drag = next
                },
                onDragEnd = { finish(release = true) },
                onDragCancel = { finish(release = false) },
            )
        }
    ) {
        val indicatorSide = if (own) Alignment.CenterEnd else Alignment.CenterStart
        Box(
            Modifier.align(indicatorSide).size(32.dp).graphicsLayer {
                val progress = drag.visualProgress(threshold) * if (dragging) 1f else settle.value.coerceIn(0f, 1f)
                val eased = progress * progress * (3f - 2f * progress)
                alpha = eased
                translationX = direction * (2.dp.toPx() + 3.dp.toPx() * eased)
                scaleX = .76f + .24f * eased
                scaleY = scaleX
            }.drawBehind {
                val progress = drag.visualProgress(threshold) * if (dragging) 1f else settle.value.coerceIn(0f, 1f)
                drawCircle(ringFill)
                if (progress > 0f) {
                    drawCircle(ringInk, alpha = if (progress >= 1f) .22f else .09f)
                    drawArc(
                        color = ringInk,
                        startAngle = -90f,
                        sweepAngle = progress * 360f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(2.dp.toPx(), 2.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                        style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null,
                Modifier.size(17.dp), tint = colors.onSurface)
        }
        content(Modifier.graphicsLayer {
            translationX = direction * drag.visualShift(threshold) * if (dragging) 1f else settle.value.coerceIn(0f, 1f)
        })
    }
}
