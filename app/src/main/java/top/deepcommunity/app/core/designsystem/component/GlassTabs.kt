package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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

/** Pointer position is read during draw. Only intent and crossings recompose. */
internal class GlassScrub {
    var held by mutableStateOf(false)
    var finger by mutableStateOf<Float?>(null)
    var preview by mutableStateOf<Int?>(null)
    class Landing(val from: Float, val target: Int)
    var landing by mutableStateOf<Landing?>(null)
}

/** Direct manipulation is shared by the dock, segments and switches. Tap and
 * keyboard activation stay with the selectable/toggleable semantics nodes. */
@Composable
internal fun Modifier.glassGesture(
    selected: Int,
    count: Int,
    scrub: GlassScrub,
    onSelect: (Int) -> Unit,
    excluded: Int = -1,
    visibility: DockVisibility? = null
): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptic = LocalHapticFeedback.current
    val commit by rememberUpdatedState(onSelect)
    return pointerInput(selected, count, rtl, excluded, visibility) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            visibility?.touch(true)
            var release = selected
            try {
                val start = scrubSlot(down.position.x, size.width, count, rtl, excluded)
                scrub.preview = start
                scrub.held = start != null
                val drag = DockDrag(
                    down.position.x, down.position.y, size.width, size.height,
                    viewConfiguration.touchSlop, count, rtl, excluded
                )
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    drag.move(change.position.x, change.position.y, event.changes.size != 1 || change.isConsumed)
                    when (drag.phase) {
                        DockDrag.Phase.Tap -> Unit
                        DockDrag.Phase.Drag -> {
                            change.consume()
                            val target = drag.target
                            if (target != null && target != (scrub.preview ?: selected)) {
                                ThemeManager.hapticIfEnabled(haptic)
                            }
                            scrub.held = true
                            scrub.preview = target
                            scrub.finger = drag.position
                        }
                        DockDrag.Phase.Canceled -> {
                            // Vertical motion must still reach an enclosing settings list.
                            // Never let a canceled drag turn into a click on release.
                            if (!change.pressed || scrub.finger != null) change.consume()
                            scrub.held = false
                            scrub.preview = null
                        }
                    }
                    if (!change.pressed) {
                        drag.release(selected)?.let {
                            release = it
                            commit(it)
                        }
                        break
                    }
                }
            } finally {
                scrub.finger?.let { scrub.landing = GlassScrub.Landing(it, release) }
                scrub.held = false
                scrub.finger = null
                scrub.preview = null
                visibility?.touch(false)
            }
        }
    }
}

private val glide = CubicBezierEasing(0.21f, 0.7f, 0.24f, 1f)

/** Start at the exact point of release. A pager may still be travelling to
 * the chosen tab, so don't jump back to its previous integer position. */
@Composable
internal fun rememberGlassPosition(
    scrub: GlassScrub, selected: Int, pagerPosition: (() -> Float)? = null,
    followPress: Boolean = true
): () -> Float {
    val landing = scrub.landing
    val settled = remember(landing) { Animatable(landing?.from ?: selected.toFloat()) }
    val target = if (followPress && scrub.held) scrub.preview ?: selected else selected
    LaunchedEffect(landing, target) {
        val to = if (landing != null && pagerPosition != null && !scrub.held) landing.target else target
        if (settled.value != to.toFloat()) {
            settled.animateTo(to.toFloat(), tween(if (scrub.held) 135 else 225, easing = glide))
        }
        if (landing != null && pagerPosition != null) scrub.landing = null
    }
    return {
        scrub.finger ?: if (scrub.held || landing != null) settled.value
        else pagerPosition?.invoke() ?: settled.value
    }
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
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    val lift by animateFloatAsState(
        if (scrub.held) 1f else 0f,
        tween(if (scrub.held) 120 else 235, easing = glide), label = "glass-lift"
    )
    val position = rememberGlassPosition(scrub, selected, pagerPosition)
    return selectableGroup().glassGesture(selected, count, scrub, onSelect, excluded, visibility).drawWithCache {
        val inset = if (visibility != null) 5.dp.toPx() else 4.dp.toPx()
        val surface = Brush.verticalGradient(
            if (dark) listOf(Color(0xAB9B9B9B), Color(0x90373737), Color(0xAE545454))
            else listOf(Color(0xEAFFFFFF), Color(0x83FFFFFF), Color(0xD9FFFFFF))
        )
        val stroke = Stroke(0.85.dp.toPx())
        val edge = Brush.verticalGradient(listOf(
            Color.White.copy(alpha = if (dark) 0.87f else 1f),
            if (dark) Color(0x38FFFFFF) else Color(0x24202020),
            if (dark) Color(0x70FFFFFF) else Color(0x40000000)
        ))
        onDrawBehind {
            val bounds = lensBounds(position(), count, rtl, size.width, size.height, inset, lift)
            val origin = Offset(bounds.x, bounds.y)
            val pill = Size(bounds.width, bounds.height)
            val radius = CornerRadius(minOf(pill.height, pill.width) / 2f)
            drawRoundRect(Color.Black.copy(alpha = if (dark) 0.18f else 0.065f),
                origin + Offset(0f, 1.2.dp.toPx()), pill, radius)
            drawRoundRect(surface, origin, pill, radius)
            drawRoundRect(edge, origin, pill, radius, style = stroke)
            if (lift > 0f) {
                val line = 1.5.dp.toPx()
                drawRoundRect(Color.White.copy(alpha = lift * 0.38f),
                    origin + Offset(line, line),
                    Size((pill.width - 2f * line).coerceAtLeast(0f), (pill.height - 2f * line).coerceAtLeast(0f)),
                    CornerRadius((radius.x - line).coerceAtLeast(0f)), style = stroke)
            }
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
        backgroundColor = DeepTheme.extended.surfaceElevated.copy(alpha = 0.64f)) {
        Row(
            Modifier.fillMaxWidth().padding(4.dp)
                .glassSelection(selectedIndex, tabs.size, scrub, onSelect, pagerPosition = pagerPosition),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, title ->
                val active = (scrub.preview ?: selectedIndex) == index
                val source = remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                val lifted = (pressed || scrub.held) && active
                val scale by animateFloatAsState(if (lifted) 1.045f else 1f,
                    DeepMotion.press(lifted), label = "segment-press")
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
