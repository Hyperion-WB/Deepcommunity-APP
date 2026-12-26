package top.deepcommunity.app.core.designsystem.component

import top.deepcommunity.app.ui.navigation.LocalNavigationMotion
import top.deepcommunity.app.ui.navigation.LocalTabletWindow

import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import top.deepcommunity.app.core.common.watchMotion
import top.deepcommunity.app.core.common.duringMotion
import top.deepcommunity.app.core.common.LocalFrameVotes
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.common.Pulse
import kotlin.math.abs
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.pager.PagerState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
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
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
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
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed

/** Pointer position is read during draw. Only intent and crossings recompose. */
internal class GlassScrub {
    var held by mutableStateOf(false)
    var finger by mutableStateOf<Float?>(null)
    var physicalTouchX by mutableStateOf<Float?>(null)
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
    val frames = LocalFrameVotes.current
    val commit by rememberUpdatedState(onSelect)
    val latestSelected by rememberUpdatedState(selected)
    return pointerInput(count, rtl, excluded, visibility, frames) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            visibility?.touch(true)
            val initial = latestSelected
            var release = initial
            var tracking = false
            try {
                val start = scrubSlot(down.position.x, size.width, count, rtl, excluded)
                scrub.preview = start
                scrub.held = start != null
                if (visibility != null && start != null && size.width > 0) {
                    scrub.physicalTouchX = (down.position.x / size.width).coerceIn(0f, 1f)
                }
                val drag = DockDrag(
                    down.position.x, down.position.y, size.width, size.height,
                    viewConfiguration.touchSlop, count, rtl, excluded,
                    keepHorizontalCapture = visibility != null
                )
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    drag.move(change.position.x, change.position.y, event.changes.size != 1 || change.isConsumed)
                    when (drag.phase) {
                        DockDrag.Phase.Tap -> Unit
                        DockDrag.Phase.Drag -> {
                            change.consume()
                            if (!tracking) {
                                frames?.begin()
                                tracking = true
                            }
                            val target = drag.target
                            if (target != null && target != scrub.preview) {
                                haptic.givePulse(Pulse.Tick)
                            }
                            scrub.held = true
                            scrub.preview = target
                            scrub.finger = drag.position
                            if (visibility != null && size.width > 0) {
                                scrub.physicalTouchX = (change.position.x / size.width).coerceIn(0f, 1f)
                            }
                        }
                        DockDrag.Phase.Canceled -> {
                            // Vertical motion must still reach an enclosing settings list.
                            // Never let a canceled drag turn into a click on release.
                            if (!change.pressed || scrub.finger != null) change.consume()
                            // Release the drawing immediately on a real cancel.
                            // A stale non-null finger used to pin the lens until up.
                            scrub.finger?.let { scrub.landing = GlassScrub.Landing(it, initial) }
                            scrub.finger = null
                            if (tracking) {
                                frames?.end()
                                tracking = false
                            }
                            scrub.held = false
                            scrub.physicalTouchX = null
                            scrub.preview = null
                        }
                    }
                    if (!change.pressed) {
                        drag.release(initial)?.let {
                            release = it
                            commit(it)
                        }
                        break
                    }
                }
            } finally {
                scrub.finger?.let { scrub.landing = GlassScrub.Landing(it, release) }
                scrub.held = false
                scrub.physicalTouchX = null
                scrub.finger = null
                scrub.preview = null
                if (tracking) frames?.end()
                visibility?.touch(false)
            }
        }
    }
}

private val glide = DeepMotion.glide

/** Read position and spring velocity during drawing. Neither pointer movement
 * nor the changing stretch of the lens should recompose the destination. */
internal class GlassPosition(
    private val read: () -> Float,
    val velocity: () -> Float = { 0f }
) {
    operator fun invoke() = read()
}

/** Start at the exact point of release. A pager may still be travelling to
 * the chosen tab, so don't jump back to its previous integer position. */
@Composable
internal fun rememberGlassPosition(
    scrub: GlassScrub, selected: Int, pagerState: PagerState? = null,
    followPress: Boolean = true,
    liquidTravel: Boolean = false
): GlassPosition {
    val landing = scrub.landing
    val motionAllowed = LocalNavigationMotion.current
    if (pagerState != null) {
        // A plain tap must not launch an independent lens animation before
        // animateScrollToPage begins. Source position directly from the pager.
        if (landing == null) return GlassPosition({ scrub.finger ?: pagerState.position() })
        val origin = remember(landing) { pagerState.position() }
        if (abs(origin - landing.target) > 0.001f) {
            LaunchedEffect(landing, pagerState) {
                // The click handler launches the pager scroll in the same frame.
                withFrameNanos { }
                snapshotFlow { pagerState.isScrollInProgress }.first { !it }
                if (scrub.landing === landing) scrub.landing = null
            }
            return GlassPosition({
                scrub.finger ?: followPagerRelease(landing.from, origin, landing.target, pagerState.position())
            })
        }
    }
    // Non-pager tabs, switches and a scrub cancelled over its original page.
    val settled = remember(landing) { Animatable(landing?.from ?: selected.toFloat()) }
    val frames = LocalFrameVotes.current
    val dragging by remember(scrub) { derivedStateOf { scrub.finger != null } }
    val target = if (followPress && scrub.held && !dragging) scrub.preview ?: selected else selected
    LaunchedEffect(landing, target, dragging, motionAllowed) {
        // The finger already drives drawing. Never start a hidden animation
        // on every crossing; the only handoff is the exact release point.
        if (dragging) return@LaunchedEffect
        if (settled.value != target.toFloat()) {
            if (!motionAllowed) settled.snapTo(target.toFloat())
            else frames.duringMotion {
                if (liquidTravel) {
                    settled.animateTo(target.toFloat(), spring(
                        dampingRatio = .88f, stiffness = if (scrub.held) 650f else 410f,
                        visibilityThreshold = .001f
                    ))
                } else {
                    settled.animateTo(target.toFloat(), tween(if (scrub.held) 145 else 215, easing = glide))
                }
            }
        }
        if (landing != null && pagerState != null && scrub.landing === landing) scrub.landing = null
    }
    return GlassPosition(
        { scrub.finger ?: settled.value },
        { if (liquidTravel && scrub.finger == null) settled.velocity else 0f }
    )
}

private fun PagerState.position(): Float = currentPage + currentPageOffsetFraction

/** The midpoint invalidates this small header, never both lists or the rest
 * of the profile. A second tap can reverse the active scroll immediately. */
@Composable
internal fun GlassPagerTabs(
    tabs: List<String>,
    pagerState: PagerState,
    modifier: Modifier = Modifier,
    badges: List<Int> = emptyList(),
    adaptiveLabels: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    val motionAllowed = LocalNavigationMotion.current
    val window = LocalTabletWindow.current
    val duration = if (window.medium) 335 else if (window.compactLandscape) 320 else 300
    val frames = LocalFrameVotes.current
    LaunchedEffect(pagerState, frames) {
        frames?.watchMotion(snapshotFlow { pagerState.isScrollInProgress })
    }
    GlassTabs(
        tabs = tabs,
        selectedIndex = pagerState.currentPage,
        onSelect = { index ->
            if (index != pagerState.targetPage || (!pagerState.isScrollInProgress && index != pagerState.currentPage)) {
                scope.launch {
                    if (motionAllowed) pagerState.animateScrollToPage(index,
                        animationSpec = tween(duration, easing = glide))
                    else pagerState.scrollToPage(index)
                }
            }
        },
        modifier = modifier,
        badges = badges,
        pagerState = pagerState,
        adaptiveLabels = adaptiveLabels
    )
}

@Composable
internal fun Modifier.glassSelection(
    selected: Int,
    count: Int,
    scrub: GlassScrub,
    onSelect: (Int) -> Unit,
    excluded: Int = -1,
    visibility: DockVisibility? = null,
    pagerState: PagerState? = null,
    dockPressure: State<Float>? = null,
    compact: State<Float>? = null,
    interactive: Boolean = true
): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    val accent = MaterialTheme.colorScheme.primary
    val accentGlow = DeepTheme.extended.interactionGlow
    val motionAllowed = rememberThemeMotionAllowed()
    val lift by animateFloatAsState(
        if (scrub.held) 1f else 0f,
        if (!motionAllowed) snap()
        else if (visibility != null) spring(dampingRatio = .85f, stiffness = if (scrub.held) 740f else 450f)
        else tween(if (scrub.held) 135 else 215, easing = glide), label = "glass-lift"
    )
    val position = rememberGlassPosition(scrub, selected, pagerState, liquidTravel = visibility != null)
    val feedback = LocalHapticFeedback.current
    val rail = if (interactive) selectableGroup().glassGesture(selected, count, scrub, { index ->
        feedback.givePulse(Pulse.Selection)
        onSelect(index)
    }, excluded, visibility) else this
    return rail.drawWithCache {
        val inset = if (visibility != null) 5.dp.toPx() else 4.dp.toPx()
        val w = size.width / count
        val h = size.height
        if (w < 1f || h < 1f) return@drawWithCache onDrawBehind { }
        val pill = Size(w, h)
        val radius = CornerRadius(minOf(h, w) / 2f)
        // All brushes live in lens coordinates, not rail coordinates. This
        // keeps the edge highlight *on the glass* while moving and inflating.
        val surface = glassLensFill(dark, h)
        // Two local reflections taper away on the sides. Avoid a continuous
        // outlined capsule, especially against a dark page.
        val bounce = Brush.radialGradient(
            listOf(Color.White.copy(alpha = if (dark) .27f else .67f), Color.Transparent),
            center = Offset(w * .79f, h * 1.12f), radius = h * .49f
        )
        val key = Brush.radialGradient(
            listOf(Color.White.copy(alpha = if (dark) .43f else .95f), Color.Transparent),
            center = Offset(w * .22f, -h * .05f), radius = h * .48f
        )
        val glint = Brush.radialGradient(
            listOf(Color.White.copy(alpha = .34f), Color.Transparent),
            center = Offset(w * .32f, h * .16f), radius = h * .25f
        )
        val haloReach = minOf(4.5.dp.toPx(), h * .18f)
        val halo = accentGlow?.let { tint ->
            Brush.radialGradient(
                0f to tint, .35f to tint.copy(alpha = .70f), .72f to tint.copy(alpha = .17f),
                1f to Color.Transparent, center = Offset(w * .59f, h - 1.dp.toPx()),
                radius = minOf(w * .44f, 40.dp.toPx()).coerceAtLeast(1f),
            )
        }
        val shadow = if (dark) .19f else .08f
        onDrawBehind {
            // As the active lens meets the outer ball, blend its edge
            // into that one surface instead of leaving two concentric rims.
            val contraction = compact?.value ?: 0f
            val opacity = dockLensOpacity(contraction)
            if (opacity <= 0f) return@onDrawBehind
            val raised = lift.coerceIn(0f, 1f)
            val bounds = lensBounds(position(), count, rtl, size.width, size.height, inset, raised,
                zoom = dockZoom(dockPressure?.value ?: 0f), velocity = position.velocity(),
                compact = contraction, ballDiameter = DockBallSize.toPx())
            translate(bounds.x, bounds.y) {
                scale(bounds.width / w, bounds.height / h, pivot = Offset.Zero) {
                    if (raised > 0f) {
                        drawRoundRect(Color.Black, Offset(0f, 4.5.dp.toPx()), pill, radius,
                            alpha = shadow * raised * .56f * opacity)
                    }
                    drawRoundRect(Color.Black, Offset(0f, 1.dp.toPx() * (1f + raised)), pill, radius,
                        alpha = shadow * opacity)
                    if (halo != null) {
                        val span = minOf(w * .44f, 40.dp.toPx()).coerceAtLeast(1f)
                        val centre = Offset(w * .59f, h - 1.dp.toPx())
                        scale(1f, haloReach * 1.32f / span, pivot = centre) {
                            drawRect(halo, topLeft = centre - Offset(span, span),
                                size = Size(span * 2f, span * 2f),
                                alpha = (if (dark) .31f + .08f * raised else .27f + .08f * raised) * opacity)
                        }
                    }
                    drawRoundRect(surface, size = pill, cornerRadius = radius, alpha = opacity)
                    if (accentGlow != null) drawRoundRect(accentGlow, size = pill, cornerRadius = radius,
                        alpha = glassPigmentAlpha(GlassPigment.Selected, dark, .89f + .11f * raised) * opacity)
                    else drawRoundRect(accent, size = pill, cornerRadius = radius,
                        alpha = (.035f + .02f * raised) * opacity)
                    drawRoundRect(key, size = pill, cornerRadius = radius, alpha = (.55f + .45f * raised) * opacity)
                    drawRoundRect(bounce, size = pill, cornerRadius = radius, alpha = (.65f + .35f * raised) * opacity)
                    if (visibility != null && raised > .01f) {
                        drawRoundRect(glint, size = pill, cornerRadius = radius, alpha = raised * opacity)
                    }
                }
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
    pagerState: PagerState? = null,
    farmGlyphs: List<FarmGlyph> = emptyList(),
    themeGlyphs: List<ThemeControlGlyph> = emptyList(),
    adaptiveLabels: Boolean = false,
) {
    require(tabs.size >= 2)
    val scrub = remember { GlassScrub() }
    val haptic = LocalHapticFeedback.current
    Box(modifier.fillMaxWidth().zIndex(if (scrub.held) 1f else 0f)) {
        GlassChassis(Modifier.matchParentSize(), GlassPlane.Segments)
        Row(
            Modifier.fillMaxWidth().zIndex(1f).padding(4.dp)
                .glassSelection(selectedIndex, tabs.size, scrub, onSelect, pagerState = pagerState),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, title ->
                val active = (scrub.preview ?: selectedIndex) == index
                val source = remember { MutableInteractionSource() }
                val farmGlyph = farmGlyphs.getOrNull(index)
                val themeGlyph = themeGlyphs.getOrNull(index)
                val pressure = if (farmGlyph != null || themeGlyph != null || icons.getOrNull(index) != null) rememberMicroIconPress(source) else null
                Row(
                    Modifier.weight(1f).heightIn(min = if (adaptiveLabels) 48.dp else 40.dp)
                        .selectable(index == selectedIndex, source, indication = null, role = Role.Tab) {
                            haptic.givePulse(if (selectedIndex == index) Pulse.Click else Pulse.Selection)
                            onSelect(index)
                        }
                        .padding(horizontal = 5.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                ) {
                    val ink = if (active) MaterialTheme.colorScheme.primary else DeepTheme.extended.textSecondary
                    val icon = icons.getOrNull(index)
                    if (themeGlyph != null && pressure != null) {
                        ThemeModeGlyph(themeGlyph, index == selectedIndex, ink, pressure, Modifier.size(18.dp))
                    } else if (farmGlyph != null && pressure != null) {
                        FarmActionIcon(farmGlyph, Modifier.size(16.dp), index == selectedIndex, ink, pressure)
                    } else if (icon != null && pressure != null) {
                        MicroIcon(icon, null, Modifier.size(16.dp), ink, pressure, selected = index == selectedIndex)
                    }
                    Text(title, modifier = Modifier.weight(1f, fill = false), fontSize = 13.sp,
                        maxLines = if (adaptiveLabels) 2 else 1, overflow = TextOverflow.Ellipsis,
                        textAlign = if (adaptiveLabels) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start,
                        fontWeight = FontWeight.SemiBold,
                        color = ink)
                    UnreadCountBadge(badges.getOrNull(index) ?: 0)
                }
            }
        }
    }
}
