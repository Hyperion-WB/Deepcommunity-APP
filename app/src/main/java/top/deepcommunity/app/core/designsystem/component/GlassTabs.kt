package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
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
 * The dock accepts horizontal movement immediately. In scrollable pages,
 * retain the platform hold delay so ordinary pager swipes are not hijacked.
 * The finger position is read in draw; preview changes only at slot boundaries.
 */
internal class GlassScrub {
    var finger by mutableStateOf<Float?>(null)
    var preview by mutableStateOf<Int?>(null)
    class Landing(val from: Float)
    var landing by mutableStateOf<Landing?>(null)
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
    // Restart *at the exact release position*, not the last highlighted index.
    // A new press can interrupt the short, non-overshooting landing at any time.
    val dragging by remember(scrub) { derivedStateOf { scrub.finger != null } }
    val roundness by animateFloatAsState(
        if (visibility != null && dragging) 1f else 0f,
        tween(if (dragging) 90 else 165), label = "dock-lens"
    )
    val landing = scrub.landing
    val settled = remember(landing) { Animatable(landing?.from ?: selected.toFloat()) }
    LaunchedEffect(selected, landing) {
        if (settled.value != selected.toFloat()) {
            settled.animateTo(selected.toFloat(), tween(185, easing = FastOutSlowInEasing))
        }
    }
    return selectableGroup().pointerInput(selected, count, rtl, excluded, visibility) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            visibility?.touch(true)
            try {
                if (visibility == null) {
                    if (scrubSlot(down.position.x, size.width, count, rtl, excluded) != selected) {
                        return@awaitEachGesture
                    }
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
                }
                val drag = DockDrag(
                    down.position.x, down.position.y, size.width, size.height,
                    viewConfiguration.touchSlop, count, rtl, excluded, armed = visibility == null
                )
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    drag.move(change.position.x, change.position.y, event.changes.size != 1 || change.isConsumed)
                    if (drag.phase != DockDrag.Phase.Tap) {
                        // Cancel the child's pending click, including the centre action.
                        change.consume()
                        if (drag.phase == DockDrag.Phase.Drag) {
                            val target = drag.target
                            if (target != null && target != (scrub.preview ?: selected)) {
                                ThemeManager.hapticIfEnabled(haptic)
                            }
                            scrub.preview = target
                            scrub.finger = drag.position
                        } else {
                            scrub.preview = null
                        }
                    }
                    if (!change.pressed) {
                        drag.release(selected)?.let { commit(it) }
                        break
                    }
                }
            } finally {
                scrub.finger?.let { scrub.landing = GlassScrub.Landing(it) }
                scrub.finger = null
                scrub.preview = null
                visibility?.touch(false)
            }
        }
    }.drawWithCache {
        val slot = size.width / count
        val surface = Brush.verticalGradient(
            if (dark) listOf(Color(0xB09B9B9B), Color(0xA23D3D3D), Color(0xBD545454))
            else listOf(Color(0xF5FFFFFF), Color(0x9CFFFFFF), Color(0xE5FFFFFF))
        )
        val stroke = Stroke(0.8.dp.toPx())
        val edge = Brush.verticalGradient(listOf(
            Color.White.copy(alpha = if (dark) 0.80f else 1f),
            if (dark) Color(0x38FFFFFF) else Color(0x24202020),
            if (dark) Color(0x70FFFFFF) else Color(0x40000000)
        ))
        onDrawBehind {
            val finger = scrub.finger
            val position = finger ?: pagerPosition?.invoke() ?: settled.value
            val diameter = minOf(slot, size.height)
            val span = 1f - roundness * (1f - diameter / slot.coerceAtLeast(1f))
            val track = dockTrack(position, span, count, rtl)
            val height = size.height - roundness * (size.height - diameter)
            val origin = Offset(track.start * slot, (size.height - height) * 0.5f)
            val pill = Size(track.width * slot, height)
            val radius = CornerRadius(minOf(pill.height, pill.width) / 2f)
            drawRoundRect(Color.Black.copy(alpha = if (dark) 0.18f else 0.065f),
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
    icons: List<ImageVector> = emptyList(),
    pagerPosition: (() -> Float)? = null
) {
    require(tabs.size >= 2)
    val scrub = remember { GlassScrub() }
    val haptic = LocalHapticFeedback.current
    GlassBox(modifier = modifier.fillMaxWidth(), shape = CircleShape,
        backgroundColor = DeepTheme.extended.surfaceElevated.copy(alpha = 0.75f)) {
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
                    val ink = if (active) MaterialTheme.colorScheme.onSurface else DeepTheme.extended.textSecondary
                    icons.getOrNull(index)?.let { icon ->
                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = ink)
                    }
                    Text(title, modifier = Modifier.weight(1f, fill = false), fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = ink)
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
