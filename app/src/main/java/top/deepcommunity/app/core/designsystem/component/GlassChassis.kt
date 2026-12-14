package top.deepcommunity.app.core.designsystem.component

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.theme.DeepCorners

internal enum class GlassPlane { Dock, Composer, Segments, Search }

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
    val composer = plane == GlassPlane.Composer
    val segment = plane == GlassPlane.Segments
    val search = plane == GlassPlane.Search
    val radius = if (composer) DeepCorners.PanelRadius else null
    val shape = if (composer) DeepCorners.Panel else DeepCorners.Pill
    val response = animateFloatAsState(if (active) 1f else 0f,
        spring(dampingRatio = .79f, stiffness = 520f), label = "glass-focus")
    val body = when {
        search -> if (dark) Color(0xB235353A) else Color(0xAAF7F7FA)
        segment -> if (dark) Color(0x892E2E32) else Color(0x85DFDFE3)
        backdrop != null -> if (dark) Color(0xAE1C1C20) else Color(0xABF9F9FB)
        dark -> Color(0xBC232327)
        else -> Color(0xBEFAFAFC)
    }
    val accelerated = LocalView.current.isHardwareAccelerated
    // A single small, input-free shader for the two floating rails. No backdrop
    // service or GPU layer for each segmented control, button or list row.
    val optic = remember(accelerated, segment) {
        if (!segment && accelerated && Build.VERSION.SDK_INT >= 33)
            runCatching { curvedHighlight() }.getOrNull() else null
    }
    val shadow = if (segment) Modifier else Modifier.shadow(
        7.dp, shape, clip = false, ambientColor = Color(0x24000000), spotColor = Color(0x43000000)
    )
    val lighting = remember(dark, radius, optic, response, search) {
        Modifier.drawWithCache {
            val w = size.width
            val h = size.height
            if (w < 1f || h < 1f) return@drawWithCache onDrawBehind {}
            val r = minOf(w / 2, h / 2, radius?.toPx() ?: h / 2)
            // Reflections feather *into* the material. Leave the center clear and
            // don't draw a stroked path around the capsule.
            val upper = Brush.radialGradient(
                listOf(Color.White.copy(alpha = if (dark) .19f else .44f), Color.Transparent),
                center = Offset(w * .25f, -h * .62f), radius = h * 1.40f
            )
            val lower = Brush.radialGradient(
                listOf(Color.White.copy(alpha = if (dark) .13f else .28f), Color.Transparent),
                center = Offset(w * .82f, h * 1.40f), radius = h * .91f
            )
            val light = runCatching { optic?.invoke(w, h, r) }.getOrNull()
            onDrawBehind {
                val touch = response.value
                drawRect(upper, alpha = (.72f + .28f * touch).coerceIn(0f, 1f))
                drawRect(lower, alpha = (.66f + .21f * touch).coerceIn(0f, 1f))
                if (light != null) drawRect(light, alpha = (.66f + .30f * touch).coerceIn(0f, 1f))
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
            float side = dot(n, float2(-0.57, -0.82));
            float shoulder = smoothstep(0.18, 0.86, abs(n.x));
            float key = max(side, 0.0) * (0.43 + 0.57 * shoulder) + 0.24 * max(-side, 0.0);
            float window = 1.0 - smoothstep(0.0, 0.22, abs(uv.y - uv.x * 0.27 - 0.06));
            float shoulderLight = smoothstep(0.68, 0.98, t) * (1.0 - 0.67 * smoothstep(0.97, 1.0, t));
            float glint = 1.0 - smoothstep(0.016, 0.075, abs(t - 0.935));
            float shine = clamp(key * (shoulderLight * (0.24 + 0.24 * window)
                        + glint * window * 0.33), 0.0, 1.0);
            // A whisper of red/cyan separation, only on the curved shoulder.
            float split = shoulder * (0.025 + 0.055 * window);
            float3 spectrum = mix(float3(1.0, 0.78, 0.68), float3(0.68, 0.86, 1.0), n.x * 0.5 + 0.5);
            return half4(half3(mix(float3(1.0), spectrum, split) * shine), half(shine));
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
