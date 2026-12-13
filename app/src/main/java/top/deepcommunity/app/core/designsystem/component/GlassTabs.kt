package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.theme.AccentError
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/**
 * Leave taps, keyboard activation and TalkBack to the actual selectable children.
 * Only intercept after the platform hold timeout, starting on the selected tab.
 * The finger position is read in draw; preview changes only at slot boundaries.
 */
internal class GlassScrub {
    var finger by mutableStateOf<Float?>(null)
    var preview by mutableStateOf<Int?>(null)
}

@Composable
internal fun Modifier.glassSelection(
    selected: Int,
    count: Int,
    scrub: GlassScrub,
    onSelect: (Int) -> Unit,
    excluded: Int = -1,
    visibility: DockVisibility? = null,
    pagerPosition: (() -> Float)? = null
): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptic = LocalHapticFeedback.current
    val commit by rememberUpdatedState(onSelect)
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    val destination = (scrub.preview ?: selected).toFloat()
    val head by animateFloatAsState(destination, spring(0.82f, 620f), label = "glass-head")
    val tail by animateFloatAsState(destination, spring(0.86f, 355f), label = "glass-tail")
    return selectableGroup().pointerInput(selected, count, rtl, excluded, visibility) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            visibility?.touch(true)
            try {
                val start = scrubSlot(down.position.x, size.width, count, rtl, excluded)
                if (start != selected) {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                    return@awaitEachGesture
                }
                // Do not claim a swipe that started before the long press.
                val interrupted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.singleOrNull() ?: break
                        if (!change.pressed || change.isConsumed || change.id != down.id ||
                            (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    }
                    true
                }
                if (interrupted == true) return@awaitEachGesture
                scrub.preview = selected
                scrub.finger = selected.toFloat()
                ThemeManager.hapticIfEnabled(haptic, HapticFeedbackType.LongPress)
                var canceled = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (event.changes.size > 1 || change.isConsumed) canceled = true
                    change.consume() // prevents an extra tap on the original child
                    val point = change.position
                    val margin = viewConfiguration.touchSlop * 2f
                    if (point.y < -margin || point.y > size.height + margin) canceled = true
                    val target = if (canceled) null else scrubSlot(point.x, size.width, count, rtl, excluded)
                    if (target != scrub.preview && target != null) ThemeManager.hapticIfEnabled(haptic)
                    // Follow the finger continuously across the centre action.
                    // Neither a preview nor a release there may open the composer.
                    if (target != null || canceled) scrub.preview = target
                    val x = if (rtl) size.width - point.x else point.x
                    scrub.finger = if (canceled || size.width == 0) null else
                        (x * count / size.width - 0.5f).coerceIn(0f, count - 1f)
                    if (!change.pressed) {
                        if (target != null && target != selected) commit(target)
                        break
                    }
                }
            } finally {
                scrub.finger = null
                scrub.preview = null
                visibility?.touch(false)
            }
        }
    }.drawWithCache {
        val slot = size.width / count
        val surface = Brush.verticalGradient(
            if (dark) listOf(Color(0xC07C7C7C), Color(0xED393939), Color(0xE84B4B4B))
            else listOf(Color.White, Color(0xD9F3F3F3), Color(0xF5FFFFFF))
        )
        val stroke = Stroke(0.9.dp.toPx())
        val edge = Brush.verticalGradient(listOf(
            Color.White.copy(alpha = if (dark) 0.80f else 1f),
            if (dark) Color(0x38FFFFFF) else Color(0x24202020),
            if (dark) Color(0x70FFFFFF) else Color(0x40000000)
        ))
        onDrawBehind {
            val finger = scrub.finger
            val page = if (finger == null) pagerPosition?.invoke() else null
            val track = dockTrack(finger ?: page ?: head, page ?: tail, count, rtl)
            val inset = (track.width - 1f) * size.height * 0.14f
            val origin = Offset(track.start * slot, inset)
            val pill = Size(track.width * slot, size.height - 2f * inset)
            val radius = CornerRadius(minOf(pill.height, pill.width) / 2f)
            drawRoundRect(Color.Black.copy(alpha = if (dark) 0.4f else 0.09f),
                origin + Offset(0f, 1.2.dp.toPx()), pill, radius)
            drawRoundRect(surface, origin, pill, radius)
            drawRoundRect(edge, origin, pill, radius, style = stroke)
        }
    }
}

@Composable
internal fun GlassTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    badges: List<Int> = emptyList(),
    pagerPosition: (() -> Float)? = null
) {
    require(tabs.size >= 2)
    val scrub = remember { GlassScrub() }
    val haptic = LocalHapticFeedback.current
    GlassBox(modifier = modifier.fillMaxWidth(), shape = CircleShape,
        backgroundColor = DeepTheme.extended.surfaceElevated) {
        Row(
            Modifier.fillMaxWidth().padding(4.dp)
                .glassSelection(selectedIndex, tabs.size, scrub, onSelect, pagerPosition = pagerPosition),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, title ->
                val active = (scrub.preview ?: selectedIndex) == index
                val source = remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                val scale by animateFloatAsState(if (pressed) 0.93f else 1f,
                    DeepMotion.press(pressed), label = "segment-press")
                Row(
                    Modifier.weight(1f).heightIn(min = 40.dp)
                        .selectable(index == selectedIndex, source, indication = null, role = Role.Tab) {
                            ThemeManager.hapticIfEnabled(haptic)
                            onSelect(index)
                        }
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .padding(horizontal = 5.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                ) {
                    Text(title, modifier = Modifier.weight(1f, fill = false), fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) MaterialTheme.colorScheme.onSurface else DeepTheme.extended.textSecondary)
                    val unread = badges.getOrNull(index) ?: 0
                    if (unread > 0) {
                        Box(Modifier.background(AccentError, CircleShape).padding(horizontal = 5.dp, vertical = 1.dp)) {
                            Text(if (unread > 99) "99+" else unread.toString(), color = Color.White,
                                fontSize = 10.sp, maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
