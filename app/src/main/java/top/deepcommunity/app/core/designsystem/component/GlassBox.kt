package top.deepcommunity.app.core.designsystem.component

import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
    val highlight = remember(dark) {
        Brush.linearGradient(listOf(
            Color.White.copy(alpha = if (dark) 0.09f else 0.46f),
            Color.Transparent,
            Color(0x0D87AFFF)
        ))
    }
    val rim = remember(dark, edge) {
        Brush.verticalGradient(listOf(
            Color.White.copy(alpha = if (dark) 0.34f else 0.94f),
            edge.copy(alpha = if (dark) 0.10f else 0.07f),
            edge
        ))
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
            .background(backgroundColor)
            .background(highlight)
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
