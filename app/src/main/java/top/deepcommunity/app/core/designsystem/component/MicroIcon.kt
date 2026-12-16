package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter

internal val glyphEasing = CubicBezierEasing(.22f, .08f, .19f, 1f)
private val IdleGlyphSignal: State<Float> = mutableStateOf(0f)
internal val LocalGlyphSignal = compositionLocalOf { IdleGlyphSignal }

/** Stable icon bounds. Release completes a short trace before fading;
 * canceled presses never complete the trace, and rapid presses retarget it. */
@Composable
internal fun rememberMicroIconPress(source: InteractionSource, enabled: Boolean = true): State<Float> {
    if (!enabled || !LocalGlyphMotionEnabled.current) return IdleGlyphSignal
    val signal = remember(source) { Animatable(0f) }
    LaunchedEffect(source) {
        var active: PressInteraction.Press? = null
        source.interactions.filter { it is PressInteraction }.collectLatest { event ->
            when (event) {
                is PressInteraction.Press -> {
                    active = event
                    signal.animateTo(.64f, tween(185, easing = glyphEasing))
                }
                is PressInteraction.Release -> {
                    if (active === event.press) {
                        active = null
                        signal.animateTo(1f, tween(168, easing = glyphEasing))
                        signal.animateTo(0f, tween(238, easing = glyphEasing))
                    }
                }
                is PressInteraction.Cancel -> {
                    if (active === event.press) {
                        active = null
                        signal.animateTo(0f, tween(105))
                    }
                }
                else -> Unit
            }
            Unit
        }
    }
    return signal.asState()
}

/** A traveling edge highlight, not a scale effect. Applied after the
 * content so it never changes text, ripple hit targets, or layout metrics. */
@Composable
internal fun actionTraceModifier(
    source: InteractionSource,
    enabled: Boolean = true,
    ink: Color = MaterialTheme.colorScheme.primary
): Modifier {
    if (!enabled || !LocalGlyphMotionEnabled.current) return Modifier
    val signal = rememberMicroIconPress(source, enabled)
    return Modifier.glyphTrace(signal, ink)
}

/** Custom action without an existing interaction source. Keeps the usual
 * clickable and indication and adds no handler when motion is disabled. */
@Composable
internal fun Modifier.glyphClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier {
    if (!enabled || !LocalGlyphMotionEnabled.current) {
        return clickable(enabled = enabled, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
    }
    val source = remember { MutableInteractionSource() }
    return clickable(source, LocalIndication.current, enabled, onClickLabel, Role.Button, onClick)
        .then(actionTraceModifier(source))
}

private fun Modifier.glyphTrace(signal: State<Float>, ink: Color) = drawWithContent {
    drawContent()
    val p = signal.value
    if (p <= .015f || size.minDimension <= 0f) return@drawWithContent
    val intensity = (.33f + .67f * glyphAccent(p)) * p.coerceAtMost(.74f)
    val rail = 1.55.dp.toPx()
    if (size.width >= size.height * 1.28f) {
        val left = size.width * .17f
        val right = size.width * .83f
        val y = size.height * .83f
        val head = glyphMix(left, right, p)
        val tail = glyphMix(left, right, (p - .42f).coerceAtLeast(0f))
        drawLine(ink, Offset(tail, y), Offset(head, y), rail, StrokeCap.Round, alpha = intensity)
        drawCircle(ink, rail * .9f, Offset(head, y), alpha = intensity)
    } else {
        val arc = size.minDimension * .94f
        val origin = Offset(center.x - arc * .5f, center.y - arc * .5f)
        val start = 210f + 118f * p
        drawArc(ink, startAngle = start, sweepAngle = 35f + 83f * p,
            useCenter = false, topLeft = origin, size = Size(arc, arc),
            alpha = intensity, style = Stroke(rail, cap = StrokeCap.Round))
        drawArc(ink, startAngle = start + 182f, sweepAngle = 22f + 36f * p,
            useCenter = false, topLeft = origin, size = Size(arc, arc),
            alpha = intensity * .56f, style = Stroke(rail * .75f, cap = StrokeCap.Round))
    }
}

@Composable
internal fun MicroIconSlot(pressure: State<Float>, content: @Composable () -> Unit) {
    val motion = LocalGlyphMotionEnabled.current
    val ink = LocalContentColor.current
    Box(if (motion) Modifier.glyphTrace(pressure, ink) else Modifier,
        contentAlignment = Alignment.Center) { content() }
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
    val target = if (selected && filled != null) 1f else 0f
    val fill = animateFloatAsState(target,
        if (motion) tween(if (selected) GlyphSelectionMs else GlyphReturnMs, easing = glyphEasing)
        else snap(), label = "icon-color-reveal")
    val color by animateColorAsState(tint, if (motion) tween(240, easing = glyphEasing) else snap(),
        label = "icon-ink")
    val onRest = !motion
    Box(if (motion && accent == IconAccent.Plain) modifier.glyphTrace(pressure, color) else modifier,
        contentAlignment = Alignment.Center) {
        if (accent == IconAccent.Comment || accent == IconAccent.Share) {
            if (description != null) {
                // Drawing has no semantics; keep an explicit label if this caller supplies one.
                Canvas(Modifier.matchParentSize().semantics { contentDescription = description }) { }
            }
            MicroLineGlyph(accent, color, pressure, Modifier.matchParentSize())
        } else {
            Icon(outline, description, Modifier.matchParentSize(), tint = color)
            if (filled != null) {
                Icon(filled, null, Modifier.matchParentSize().drawWithContent glyph@{
                    val reveal = if (onRest) target else GlyphStages.at(fill.value).pigment
                    if (reveal > 0f) {
                        if (accent == IconAccent.Bookmark) {
                            clipRect(bottom = size.height * reveal) { this@glyph.drawContent() }
                        } else {
                            clipRect(top = size.height * (1f - reveal)) { this@glyph.drawContent() }
                        }
                    }
                }, tint = color)
                if (motion) Canvas(Modifier.matchParentSize()) {
                    val accentAmount = glyphAccent(fill.value) * .88f
                    if (accentAmount > .03f) {
                        val inset = size.minDimension * .15f
                        val arc = size.minDimension - 2f * inset
                        if (accent == IconAccent.Heart) {
                            for (side in listOf(1f, -1f)) {
                                drawLine(color, Offset(center.x + side * inset, inset),
                                    Offset(center.x + side * (inset + size.width * .16f * accentAmount),
                                        inset * (1f - .67f * accentAmount)),
                                    1.45.dp.toPx(), StrokeCap.Round, alpha = accentAmount)
                            }
                        } else if (accent == IconAccent.Bookmark) {
                            drawArc(color, startAngle = 290f - 35f * fill.value, sweepAngle = 72f * accentAmount,
                                useCenter = false, topLeft = Offset(inset, inset), size = Size(arc, arc),
                                alpha = accentAmount, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MicroLineGlyph(kind: IconAccent, ink: Color, pressure: State<Float>, modifier: Modifier) {
    Canvas(modifier) {
        val p = pressure.value.coerceIn(0f, 1f)
        val w = size.width
        val h = size.height
        val line = size.minDimension * .082f
        fun point(x: Float, y: Float) = Offset(x * w, y * h)
        if (kind == IconAccent.Comment) {
            val path = Path().apply {
                moveTo(w * .24f, h * .18f)
                lineTo(w * .75f, h * .18f)
                quadraticTo(w * .87f, h * .18f, w * .87f, h * .31f)
                lineTo(w * .87f, h * .62f)
                quadraticTo(w * .87f, h * .75f, w * .75f, h * .75f)
                lineTo(w * .41f, h * .75f)
                lineTo(w * .20f, h * glyphMix(.79f, .96f, p))
                lineTo(w * .20f, h * .72f)
                quadraticTo(w * .13f, h * .69f, w * .13f, h * .60f)
                lineTo(w * .13f, h * .31f)
                quadraticTo(w * .13f, h * .18f, w * .24f, h * .18f)
                close()
            }
            drawPath(path, ink, style = Stroke(line, cap = StrokeCap.Round, join = StrokeJoin.Round))
            repeat(3) { i ->
                val local = glyphStage(p, i * .18f, .64f + .18f * i)
                drawCircle(ink, size.minDimension * .042f,
                    point(.34f + i * .16f, glyphMix(.57f, .40f, local)), alpha = local)
            }
        } else {
            val left = point(glyphMix(.28f, .17f, p), .50f)
            val top = point(glyphMix(.72f, .83f, p), glyphMix(.25f, .14f, p))
            val bottom = point(glyphMix(.72f, .83f, p), glyphMix(.75f, .86f, p))
            for (node in listOf(top, bottom)) {
                drawLine(ink, left, node, line, StrokeCap.Round, alpha = glyphMix(.68f, 1f, p))
                drawCircle(ink, size.minDimension * .105f, node)
            }
            drawCircle(ink, size.minDimension * .105f, left)
        }
    }
}
