package top.deepcommunity.app.core.designsystem.component

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal enum class GlassPlane { Dock, Composer, Segments }

/**
 * Only the stationary optical substrate clips its children. The lens, pressed
 * controls and text are *siblings*, never filtered or cut off by this shape.
 * This shell stays mounted when sampling pauses, the IME opens or tabs change.
 */
@Composable
internal fun GlassChassis(
    modifier: Modifier,
    plane: GlassPlane,
    backdrop: DockBackdrop? = null,
    bottomInset: Dp = 0.dp,
    active: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val accent = colors.primary
    val composer = plane == GlassPlane.Composer
    val segment = plane == GlassPlane.Segments
    val shape = if (composer) RoundedCornerShape(28.dp) else CircleShape
    val response = animateFloatAsState(if (active) 1f else 0f, tween(150), label = "glass-focus")
    val body = when {
        segment -> if (dark) Color(0xCB27272A) else Color(0xCFE2E2E5)
        composer -> if (dark) Color(0xDC232325) else Color(0xD9F9F9FA)
        dark -> Color(0xFF262628)
        else -> Color(0xFFF1F1F3)
    }
    val accelerated = LocalView.current.isHardwareAccelerated
    // A single small, input-free shader for the two floating rails. No backdrop
    // service or GPU layer for each segmented control, button or list row.
    val optic = remember(accelerated, segment) {
        if (!segment && accelerated && Build.VERSION.SDK_INT >= 33)
            runCatching { curvedHighlight() }.getOrNull() else null
    }
    val shadow = if (segment) Modifier else Modifier.shadow(
        9.dp, shape, clip = false, ambientColor = Color(0x33000000), spotColor = Color(0x59000000)
    )
    val lighting = remember(body, dark, accent, composer, optic, response) {
        Modifier.drawWithCache {
            val w = size.width
            val h = size.height
            if (w < 1f || h < 1f) return@drawWithCache onDrawBehind {}
            val r = minOf(w / 2, h / 2, if (composer) 28.dp.toPx() else h / 2)
            val halfLine = .5.dp.toPx().coerceAtMost(r)
            val stroke = Stroke(2f * halfLine)
            val bevel = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (dark) .52f else .96f),
                .085f to Color.White.copy(alpha = if (dark) .08f else .5f),
                .35f to body.copy(alpha = .19f),
                .69f to body.copy(alpha = .25f),
                .92f to Color.Black.copy(alpha = if (dark) .20f else .048f),
                1f to Color.White.copy(alpha = if (dark) .22f else .72f)
            )
            val edge = Brush.linearGradient(
                0f to Color.White,
                .25f to Color.White.copy(alpha = if (dark) .4f else .86f),
                .58f to if (dark) Color(0x26FFFFFF) else Color(0x22101010),
                .81f to if (dark) Color(0x52FFFFFF) else Color(0x49181818),
                1f to Color.White.copy(alpha = .88f)
            )
            // The send button casts a faint, local reflection even on chat,
            // where the list ends above the composer rather than behind it.
            val reflected = Brush.radialGradient(
                listOf(accent, accent.copy(alpha = 0f)),
                center = Offset(w - r, h * .87f), radius = h * 2.35f
            )
            val light = runCatching { optic?.invoke(w, h, r) }.getOrNull() ?: Brush.radialGradient(
                listOf(Color.White.copy(alpha = if (dark) .12f else .64f), Color.Transparent),
                center = Offset(r * 1.25f, 0f), radius = h * 1.55f
            )
            onDrawBehind {
                drawRect(bevel)
                drawRect(reflected, alpha = .045f + .048f * response.value)
                drawRect(light, alpha = .85f + .15f * response.value)
                drawRoundRect(edge, Offset(halfLine, halfLine),
                    Size(w - 2f * halfLine, h - 2f * halfLine), CornerRadius(r - halfLine), style = stroke)
            }
        }
    }
    Box(modifier.then(shadow).clip(shape).background(body)
        .dockGlass(backdrop, bottomInset, dark).then(lighting))
}

/** An analytic, rounded optical surface instead of a straight white band.
 * Bend a local light source at the shoulders, with an opposing inner seam.
 * This is independent of the page sample, including in battery saver. */
@RequiresApi(33)
private fun curvedHighlight(): (Float, Float, Float) -> Brush {
    val shader = RuntimeShader(
        """
        uniform float2 extent;
        uniform float radius;
        half4 main(float2 p) {
            float2 c = extent * 0.5;
            float2 core = max(c - radius, float2(0.0));
            float2 q = p - c;
            float2 delta = q - clamp(q, -core, core);
            float d = length(delta);
            float2 n = delta / max(0.001, d);
            float t = clamp(d / max(radius, 0.001), 0.0, 1.0);
            float bevel = smoothstep(0.60, 1.0, t);
            float2 uv = (p - n * radius * 0.43 * bevel * bevel) / extent;
            float side = dot(n, float2(-0.65, -0.76));
            float key = max(side, 0.0) + 0.58 * max(-side, 0.0);
            float window = 1.0 - smoothstep(0.0, 0.13, abs(uv.y - uv.x * 0.19 - 0.08));
            float gloss = smoothstep(0.91, 1.0, t) * 0.63
                        + (1.0 - smoothstep(0.0, 0.045, abs(t - 0.74))) * 0.13;
            float shine = clamp(key * (gloss + 0.24 * window), 0.0, 1.0);
            float seam = (1.0 - smoothstep(0.0, 0.083, abs(t - 0.86))) * 0.11;
            return half4(half3(shine), half(shine + seam * (1.0 - shine)));
        }
        """.trimIndent()
    )
    val brush = ShaderBrush(shader)
    return { w, h, r ->
        shader.setFloatUniform("extent", w, h)
        shader.setFloatUniform("radius", r)
        brush
    }
}
