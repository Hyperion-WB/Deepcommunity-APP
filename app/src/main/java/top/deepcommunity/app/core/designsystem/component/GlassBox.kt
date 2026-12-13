package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** Static chrome uses a translucent fill and cached edge lighting, never a live
 * backdrop capture. Keep large shadows on modal/floating controls only. */
@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    backgroundColor: Color = DeepTheme.extended.glassBackground,
    borderColor: Color? = null,
    borderWidth: Dp = 1.dp,
    elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    val edge = DeepTheme.extended.glassBorder
    // Pre-composite the lighting into a single fill. Even repeated GlassBoxes
    // in secondary pages never capture a backdrop or animate during scrolling.
    val fill = remember(dark, backgroundColor) {
        val keyLight = Color.White.copy(alpha = if (dark) 0.12f else 0.62f)
        val bounce = if (dark) Color(0x12285689) else Color(0x1082B9FD)
        Brush.verticalGradient(
            0f to keyLight.compositeOver(backgroundColor),
            0.22f to backgroundColor,
            0.87f to bounce.compositeOver(backgroundColor),
            1f to backgroundColor
        )
    }
    val rim = remember(dark, edge) {
        Brush.linearGradient(
            0f to Color.White.copy(alpha = if (dark) 0.55f else 0.99f),
            0.34f to edge.copy(alpha = if (dark) 0.18f else 0.11f),
            0.76f to edge,
            1f to Color.White.copy(alpha = if (dark) 0.32f else 0.82f)
        )
    }
    val floating = if (elevation > 0.dp) Modifier.shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = Color(0x302E4666),
        spotColor = Color(0x4620324E)
    ) else Modifier
    Box(
        modifier = modifier
            .then(floating)
            .clip(shape)
            .background(fill)
            .then(if (borderColor == null) Modifier.border(borderWidth, rim, shape)
                  else Modifier.border(borderWidth, borderColor, shape)),
        content = content
    )
}

/** One fixed wash per screen, independent of scroll position. */
@Composable
fun Modifier.communityCanvas(): Modifier {
    val base = MaterialTheme.colorScheme.background
    val wash = remember(base) {
        val tint = if (base.red < 0.5f) Color(0xFF19283D) else Color(0xFFDFEAF7)
        Brush.verticalGradient(0f to tint, 0.36f to base, 1f to base)
    }
    return background(wash)
}

private val RowShape = RoundedCornerShape(20.dp)

/** List rows deliberately skip gradients, shadows and per-row press animations. */
@Composable
fun Modifier.communityRow(): Modifier = clip(RowShape)
    .background(MaterialTheme.colorScheme.surface)
    .border(0.5.dp, DeepTheme.extended.border, RowShape)
