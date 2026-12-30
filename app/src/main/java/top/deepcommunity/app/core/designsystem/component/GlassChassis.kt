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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import androidx.compose.animation.core.snap

/**
 * The optical substrate is a drawing sibling, not a layer over the foreground.
 * Gesture geometry, focus rings and type never pass through a shader.
 */
@Composable
internal fun GlassChassis(
    modifier: Modifier,
    plane: GlassPlane,
    backdrop: DockBackdrop? = null,
    bottomInset: Dp = 0.dp,
    active: Boolean = false,
    contactX: () -> Float? = { null }
) {
    val owner = LocalView.current
    val scene = backdrop ?: when (plane) {
        GlassPlane.Search, GlassPlane.Segments -> LocalChromeScene.current?.takeIf { it.owner === owner }
        else -> null
    }
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val isComposer = plane == GlassPlane.Composer
    val useSurfaceOptics = plane == GlassPlane.Dock || isComposer || plane == GlassPlane.Search || plane == GlassPlane.Segments
    val radius = if (isComposer) DeepCorners.PanelRadius else null
    val shape = if (isComposer) DeepCorners.Panel else DeepCorners.Pill
    val response = animateFloatAsState(if (active) 1f else 0f,
        if (rememberThemeMotionAllowed()) spring(dampingRatio = .79f, stiffness = 520f) else snap(), label = "glass-focus")
    val sampleReady = scene != null && scene.sourceSize != IntSize.Zero
    val body = themedGlassBody(plane, dark)
        .copy(alpha = glassBackingOpacity(plane, dark, sampleReady))
    val accelerated = LocalView.current.isHardwareAccelerated
    val optic = remember(accelerated, useSurfaceOptics, sampleReady) {
        if (useSurfaceOptics && accelerated && sampleReady && Build.VERSION.SDK_INT >= 33)
            runCatching { curvedHighlight() }.getOrNull() else null
    }
    // Navigation paints the moving outline (pill to ball) itself. Do not stack
    // a full-rail RenderNode shadow inside that clipped, moving mask.
    val shadow = if (isComposer) Modifier.shadow(
        7.dp, shape, clip = false, ambientColor = Color(0x24000000), spotColor = Color(0x43000000)
    ) else Modifier
    val rim = remember(dark, radius, optic, response) {
        if (optic == null) Modifier else Modifier.drawWithCache {
            val w = size.width
            val h = size.height
            if (w < 1f || h < 1f) return@drawWithCache onDrawBehind {}
            val r = minOf(w / 2, h / 2, radius?.toPx() ?: h / 2)
            val light = runCatching { optic(w, h, r) }.getOrNull()
            onDrawBehind {
                if (light != null) {
                    val tension = response.value.coerceIn(0f, 1f)
                    drawRect(light, alpha = (if (dark) .83f else 1f) * (.81f + .19f * tension))
                }
            }
        }
    }
    val fallbackLighting = remember(plane, dark, optic, response) {
        Modifier.glassFaceLighting(plane, dark, tension = { response.value },
            opticalGain = if (optic == null) 1f else .72f)
    }
    val veilOpacity = glassReadabilityOpacity(plane, dark, sampleReady)
    val readability = remember(veilOpacity) {
        if (veilOpacity <= 0f) Modifier else Modifier.drawWithCache {
            val veil = Brush.verticalGradient(
                0f to Color.Transparent, .20f to Color.White.copy(alpha = veilOpacity),
                .80f to Color.White.copy(alpha = veilOpacity), 1f to Color.Transparent,
                endY = size.height.coerceAtLeast(1f)
            )
            onDrawBehind { drawRect(veil) }
        }
    }
    Box(modifier.then(shadow).clip(shape).background(body)
        .dockGlass(scene, bottomInset, dark, radius)
        .then(readability)
        .then(fallbackLighting)
        .then(rim)
        .then(if (useSurfaceOptics) Modifier.glassDepthEdges(
            dark, sampleReady, radius, { response.value }, contactX
        ) else Modifier))
}

/** A directional Fresnel highlight and dark opposing seam. Two angular lobes
 * make the shoulders look cut from solid glass; neither forms a white outline. */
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
            float2 uv = (p - n * radius * 0.35 * bevel * bevel) / extent;
            float key = max(0.0, dot(n, float2(-0.61, -0.79)));
            float bounce = max(0.0, dot(n, float2(0.61, 0.79)));
            float band = 1.0 - smoothstep(0.02, 0.28, abs(uv.y - uv.x * 0.19 - 0.07));
            float arc = key * key * (0.17 + 0.83 * band) + bounce * bounce * 0.34;
            float rim = smoothstep(0.82, 0.98, t) * (1.0 - 0.68 * smoothstep(0.989, 1.0, t));
            float glint = 1.0 - smoothstep(0.009, 0.055, abs(t - 0.952));
            float shine = clamp(arc * (0.68 * rim + 0.73 * glint), 0.0, 0.87);
            // The clear center keeps page colors readable beneath the glass.
            float inner = (1.0 - smoothstep(0.023, 0.12, abs(t - 0.84))) *
                (0.08 * key + 0.17 * bounce);
            // White is dominant: only the very edge can split slightly.
            float split = 0.105 * band * abs(n.x);
            float3 spectrum = mix(float3(1.0, 0.88, 0.79), float3(0.79, 0.90, 1.0), n.x * 0.5 + 0.5);
            float alpha = shine + inner * (1.0 - shine);
            float3 highlight = mix(float3(1.0), spectrum, split);
            return half4(half3(highlight * alpha), half(alpha));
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
