package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon as MaterialIcon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled

/** On arbitrary vectors, reveal the ink *inside* the artwork. Never draw
 * a decorative path on the button itself, and never fade the legible base away. */
@Composable
internal fun GlyphIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    selection: State<Float>? = null
) {
    val touch = LocalGlyphSignal.current
    if ((touch === IdleGlyphSignal && selection == null) || !LocalGlyphMotionEnabled.current) {
        MaterialIcon(imageVector, contentDescription, modifier, tint)
        return
    }
    val aperture = remember { Path() }
    Box(modifier, propagateMinConstraints = true) {
        MaterialIcon(imageVector, contentDescription,
            Modifier.graphicsLayer {
                val touchInk = glyphTouchBloom(touch.value)
                val stateInk = glyphAccent(selection?.value ?: 0f)
                // Ink bends on a stable button, instead of the whole control springing.
                val energy = maxOf(touchInk, stateInk)
                rotationZ = -2.8f * touchInk
                scaleX = 1f + .035f * energy
                scaleY = 1f + .035f * energy
                translationY = -size.height * .048f * energy
                alpha = .80f + .20f * actionStrokeFraction(touch.value, selection?.value ?: 0f, true)
            }, tint)
        MaterialIcon(imageVector, null, Modifier.matchParentSize().graphicsLayer {
            val touchInk = glyphTouchBloom(touch.value)
            rotationZ = -2.8f * touchInk
            val energy = maxOf(touchInk, glyphAccent(selection?.value ?: 0f))
            scaleX = 1f + .035f * energy
            scaleY = 1f + .035f * energy
            translationY = -size.height * .048f * energy
        }.drawWithContent {
            val selected = selection?.value ?: 0f
            val fraction = actionStrokeFraction(touch.value, selected, true)
            if (fraction >= 1f) return@drawWithContent
            val phase = glyphStage(maxOf(touch.value, selected), 0f, .88f)
            val radius = size.maxDimension * glyphMix(.06f, 1.38f, phase)
            aperture.reset()
            aperture.addOval(Rect(Offset(size.width * .18f, size.height * .72f), radius))
            clipPath(aperture) { this@drawWithContent.drawContent() }
        }, tint)
    }
}

// Images retain Material's original sizing and semantics. They aren't glyphs.
@Composable
internal fun GlyphIcon(painter: Painter, contentDescription: String?,
    modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) =
    MaterialIcon(painter, contentDescription, modifier, tint)

@Composable
internal fun GlyphIcon(bitmap: ImageBitmap, contentDescription: String?,
    modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) =
    MaterialIcon(bitmap, contentDescription, modifier, tint)
