package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter

internal val glyphEasing = CubicBezierEasing(.22f, .08f, .19f, 1f)
internal val IdleGlyphSignal: State<Float> = mutableStateOf(0f)
internal val LocalGlyphSignal = compositionLocalOf { IdleGlyphSignal }

/** Stable icon bounds. Release completes the drawing before settling;
 * canceled presses never complete the trace, and rapid presses retarget it. */
@Composable
internal fun rememberMicroIconPress(source: InteractionSource, enabled: Boolean = true): State<Float> {
    if (!enabled || !LocalGlyphMotionEnabled.current) return IdleGlyphSignal
    val signal = remember(source) { Animatable(0f) }
    LaunchedEffect(source) {
        val owner = GlyphPressOwnership<PressInteraction.Press>()
        // Filter stale terminal events upstream: collectLatest must not cancel
        // the newer physical press just because an older pointer was released.
        source.interactions.filter { event ->
            when (event) {
                is PressInteraction.Press -> owner.begin(event)
                is PressInteraction.Release -> owner.finish(event.press)
                is PressInteraction.Cancel -> owner.finish(event.press)
                else -> false
            }
        }.collectLatest { event ->
            when (event) {
                is PressInteraction.Press -> {
                    if (signal.value > 1f) signal.snapTo(glyphReentryPhase(signal.value))
                    signal.animateTo(.64f, tween(GlyphPressMs, easing = glyphEasing))
                }
                is PressInteraction.Release -> {
                    signal.animateTo(1f, tween(GlyphCommitMs, easing = glyphEasing))
                    signal.animateTo(1.6f, tween(GlyphSettleMs, easing = glyphEasing))
                    signal.snapTo(0f)
                }
                is PressInteraction.Cancel -> signal.animateTo(0f, tween(GlyphCancelMs))
                else -> Unit
            }
            Unit
        }
    }
    return signal.asState()
}

/** Keep the default hit target and indication; never draw a line across content. */
@Composable
internal fun Modifier.glyphClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier = clickable(enabled = enabled, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)

@Composable
internal fun MicroIconSlot(pressure: State<Float>, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGlyphSignal provides pressure, content = content)
}

internal enum class IconAccent { Heart, Bookmark, Comment, Share, Plain }

@Composable
internal fun MicroIcon(
    outline: ImageVector,
    description: String?,
    modifier: Modifier = Modifier.size(21.dp),
    tint: Color,
    pressure: State<Float>,
    filled: ImageVector? = null,
    selected: Boolean = false,
    accent: IconAccent = IconAccent.Plain
) {
    val motion = LocalGlyphMotionEnabled.current
    val target = if (selected) 1f else 0f
    val fill = animateFloatAsState(target,
        if (motion) tween(if (selected) GlyphSelectionMs else GlyphReturnMs, easing = glyphEasing)
        else snap(), label = "icon-pigment")
    if (accent == IconAccent.Plain) {
        Box(modifier, contentAlignment = Alignment.Center) {
            MicroIconSlot(pressure) {
                GlyphIcon(if (selected && filled != null) filled else outline,
                    description, Modifier.matchParentSize(), tint = tint, selection = if (motion) fill else null)
            }
        }
        return
    }
    val ink = animateColorAsState(tint, if (motion) tween(190, easing = glyphEasing) else snap(), label = "icon-ink")
    val contour = remember { Path() }
    val sketch = remember { Path() }
    val measure = remember { PathMeasure() }
    Canvas(if (description == null) modifier else modifier.semantics { contentDescription = description }) {
        val color = ink.value
        val phase = if (motion) fill.value else target
        val touch = if (motion) pressure.value else 0f
        val bloom = maxOf(glyphAccent(phase), glyphTouchBloom(touch))
        val layers = GlyphStages.at(phase)
        val unit = size.minDimension / 24f
        if (unit <= 0f) return@Canvas
        val ox = center.x - 12f * unit
        val oy = center.y - 12f * unit
        fun x(v: Float) = ox + v * unit
        fun y(v: Float) = oy + v * unit
        fun at(a: Float, b: Float) = Offset(x(a), y(b))
        val stroke = Stroke(1.75f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        contour.reset()
        with(contour) {
            when (accent) {
                IconAccent.Heart -> {
                    val top = 4.8f - 1.45f * bloom
                    moveTo(x(12f), y(20f + 1.2f * bloom))
                    cubicTo(x(9.1f), y(18.2f), x(3.1f - bloom), y(13.6f), x(3.1f), y(9.5f))
                    cubicTo(x(3.1f), y(top), x(8.2f), y(top - .85f), x(12f), y(8.0f + .55f * bloom))
                    cubicTo(x(15.8f), y(top - .85f), x(20.9f), y(top), x(20.9f), y(9.5f))
                    cubicTo(x(20.9f + bloom), y(13.6f), x(14.9f), y(18.2f), x(12f), y(20f + 1.2f * bloom))
                    close()
                }
                IconAccent.Bookmark -> {
                    moveTo(x(6.0f), y(20.3f))
                    lineTo(x(6f), y(5.9f))
                    quadraticTo(x(6f), y(4.1f - bloom), x(7.9f), y(4.1f - bloom))
                    lineTo(x(16.1f), y(4.1f - bloom))
                    quadraticTo(x(18f), y(4.1f - bloom), x(18f), y(5.9f))
                    lineTo(x(18f), y(20.3f))
                    quadraticTo(x(18f), y(21.1f), x(17.1f), y(20.6f))
                    lineTo(x(12f), y(17.1f - 2.3f * bloom))
                    lineTo(x(6.9f), y(20.6f))
                    quadraticTo(x(6f), y(21.1f), x(6f), y(20.3f))
                    close()
                }
                IconAccent.Comment -> {
                    moveTo(x(8f), y(4.7f))
                    lineTo(x(16f), y(4.7f))
                    cubicTo(x(22f), y(4.7f), x(22f), y(17.3f), x(16f), y(17.3f))
                    lineTo(x(10f), y(17.3f))
                    quadraticTo(x(8.2f), y(19.6f + bloom), x(5.3f), y(20f + 1.5f * bloom))
                    quadraticTo(x(6.2f), y(17.3f), x(5.3f), y(16.7f))
                    cubicTo(x(1.7f), y(14.9f), x(2.2f), y(4.7f), x(8f), y(4.7f))
                    close()
                }
                IconAccent.Share -> {
                    val tip = 3.1f - 1.05f * bloom
                    moveTo(x(3.5f), y(10.6f))
                    quadraticTo(x(2.3f), y(10f), x(3.4f), y(9.4f))
                    lineTo(x(19.8f + .8f * bloom), y(tip))
                    quadraticTo(x(21f + .7f * bloom), y(tip - .6f), x(20.6f), y(tip + .85f))
                    lineTo(x(16.2f), y(20.7f))
                    quadraticTo(x(15.9f), y(21.9f), x(15f), y(20.8f))
                    lineTo(x(10.2f), y(14.5f))
                    close()
                }
                IconAccent.Plain -> Unit
            }
        }
        val pigment = when (accent) {
            IconAccent.Heart, IconAccent.Bookmark -> .94f * layers.pigment
            else -> .20f * bloom
        }
        if (pigment > 0f) drawPath(contour, color, alpha = pigment)
        val trace = actionStrokeFraction(touch, phase, motion)
        drawPath(contour, color, alpha = if (trace < 1f) .76f else 1f, style = stroke)
        if (trace < 1f) {
            measure.setPath(contour, false)
            sketch.reset()
            if (measure.getSegment(0f, measure.length * trace, sketch, startWithMoveTo = true)) {
                drawPath(sketch, color, style = stroke)
            }
        }
        when (accent) {
            IconAccent.Comment -> repeat(3) { i ->
                val hop = glyphPulse(touch, .08f + i * .13f, .31f + i * .13f, .71f + i * .13f)
                drawCircle(color, unit * (1.04f + .24f * hop), at(7.7f + i * 4.25f, 11.1f - 2f * hop),
                    alpha = .69f + .31f * hop)
            }
            IconAccent.Share -> {
                val turn = if (motion) glyphStage(touch, .14f, .77f) * bloom else 0f
                drawLine(color, at(10.2f, 14.5f), at(16.0f + 1.6f * turn, 8.0f - 1.4f * turn),
                    stroke.width, StrokeCap.Round)
            }
            else -> Unit
        }
    }
}
