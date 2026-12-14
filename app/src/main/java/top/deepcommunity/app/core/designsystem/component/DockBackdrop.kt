package top.deepcommunity.app.core.designsystem.component

import top.deepcommunity.app.core.common.dockTextureAlpha
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.snapshotFlow
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import top.deepcommunity.app.core.common.DockSample
import top.deepcommunity.app.core.common.supportsBackdrop
import android.graphics.RenderEffect as AndroidEffect

/**
 * The page and the dock are siblings. Record the page once as GPU drawing commands,
 * not a bitmap or an offscreen texture. Only the small dock sample gets a filter.
 */
internal class DockBackdrop(
    val source: GraphicsLayer
) : NestedScrollConnection {
    val texture = Animatable(1f)
    var sourceSize by mutableStateOf(IntSize.Zero)
    var moving by mutableStateOf(false)
    var lastScroll = 0L

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (consumed != Offset.Zero) {
            lastScroll = SystemClock.uptimeMillis()
            if (!moving) moving = true
        }
        return Offset.Zero
    }
}

@Composable
internal fun rememberDockBackdrop(): DockBackdrop? {
    val context = LocalContext.current
    val accelerated = LocalView.current.isHardwareAccelerated
    val lowRam = remember(context) { context.getSystemService(ActivityManager::class.java)?.isLowRamDevice != false }
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    var saving by remember(power) { mutableStateOf(power?.isPowerSaveMode == true) }
    DisposableEffect(context, power) {
        val listener = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                saving = power?.isPowerSaveMode == true
            }
        }
        ContextCompat.registerReceiver(context, listener, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(listener) }
    }
    if (!supportsBackdrop(Build.VERSION.SDK_INT, accelerated, lowRam, saving)) return null
    val source = rememberGraphicsLayer()
    val state = remember(source) { DockBackdrop(source) }
    // Tab / route translations are outside dockSource. Keep the sample mounted
    // and its weight constant across those transitions. Only scroll can mute it.
    LaunchedEffect(state) {
        snapshotFlow { state.moving }.collectLatest { paused ->
            val target = if (paused) 0f else 1f
            if (state.texture.value != target) state.texture.animateTo(target, tween(if (paused) 110 else 205))
        }
    }
    // A gesture only invalidates drawing. Don't recompose MainScreen on
    // first scroll and again when a fling settles.
    LaunchedEffect(state) {
        snapshotFlow { state.moving }.collect { moving ->
            if (moving) {
                do {
                    val remaining = 145L - (SystemClock.uptimeMillis() - state.lastScroll)
                    if (remaining <= 0L) break
                    delay(remaining)
                } while (true)
                state.moving = false
            }
        }
    }
    return state
}

internal fun Modifier.dockSource(state: DockBackdrop?): Modifier {
    if (state == null) return this
    return nestedScroll(state).onSizeChanged { state.sourceSize = it }.drawWithContent {
        if (state.moving) {
            drawContent()
        } else {
            state.source.record { this@drawWithContent.drawContent() }
            drawLayer(state.source)
        }
    }
}

@Composable
internal fun Modifier.dockGlass(
    state: DockBackdrop?,
    bottomInset: Dp,
    dark: Boolean,
    corner: Dp?
): Modifier {
    if (state == null || Build.VERSION.SDK_INT < 31) return this
    val sample = rememberGraphicsLayer()
    // Keep the cached render effects across badge changes and finger previews.
    val glass = remember(state, bottomInset, sample, dark, corner) {
        Modifier.drawWithCache {
            val page = state.sourceSize
            val w = size.width
            val h = size.height
            if (page == IntSize.Zero || w < 1f || h < 1f) return@drawWithCache onDrawBehind { }
            val target = DockSample.fit(w.toInt(), h.toInt())
            val bounds = IntSize(target.width, target.height)
            val sx = target.width / w
            val sy = target.height / h
            val left = (w - page.width) / 2f
            val top = h + bottomInset.roundToPx() - page.height
            // One small effect: soft focus and refraction use the same pass.
            val lens = if (Build.VERSION.SDK_INT >= 33) runCatching {
                val cornerPx = minOf(w * .5f, h * .5f, corner?.toPx() ?: h * .5f)
                refractedGlass(target, cornerPx * minOf(sx, sy), glassSceneProfile(dark))
            }.getOrNull() else null
            sample.clip = true
            sample.renderEffect = lens ?: AndroidEffect.createBlurEffect(
                1.2.dp.toPx() * sx, 1.2.dp.toPx() * sy, Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
            var linked = false
            onDrawBehind {
                val alpha = dockTextureAlpha(state.texture.value) * if (lens == null) .47f else 1f
                if (alpha <= 0f) return@onDrawBehind
                // Retain a reference to the same source layer. Changing the
                // blend never re-records the page or the sample commands.
                if (!linked) {
                    if (state.moving) return@onDrawBehind
                    sample.record(this, layoutDirection, bounds) {
                        scale(sx, sy, pivot = Offset.Zero) {
                            translate(left, top) { drawLayer(state.source) }
                        }
                    }
                    linked = true
                }
                sample.alpha = alpha
                scale(1f / sx, 1f / sy, pivot = Offset.Zero) { drawLayer(sample) }
            }
        }
    }
    return then(glass)
}

@RequiresApi(33)
private fun refractedGlass(target: DockSample, corner: Float, profile: GlassSceneProfile): RenderEffect {
    // Analytic rounded-rectangle normal. Surface and sample use the same
    // corner: a taller composer must not have the optics of a wide capsule.
    val shader = RuntimeShader(
        """
        uniform shader backdrop;
        uniform float2 extent;
        uniform float corner;
        uniform float4 film;
        half4 main(float2 p) {
            float2 centre = extent * 0.5;
            float r = clamp(corner, 0.5, min(centre.x, centre.y));
            float2 q = p - centre;
            float2 core = max(centre - r, float2(0.0));
            float2 v = q - clamp(q, -core, core);
            float radius = length(v);
            float2 normal = v / max(radius, 0.001);
            float edge = clamp(radius / r, 0.0, 1.0);
            // Roll the last third of the glass inward. Leave the centre undistorted.
            float bevel = smoothstep(0.53, 1.0, edge);
            float2 uv = p - normal * (r * 0.53 * bevel * bevel);
            // The same three taps serve both focus and optical dispersion.
            // Move red and blue by less than one sample texel, along the
            // rounded shoulder only. Never split the foreground icons or text.
            float2 offset = normal * min(1.20, r * 0.075) * bevel;
            half4 pixel = backdrop.eval(uv);
            half4 inner = backdrop.eval(uv - offset);
            half4 outer = backdrop.eval(uv + offset);
            float3 rgb0 = float3(pixel.rgb);
            float3 focus = (rgb0 * 2.0 + float3(inner.rgb) + float3(outer.rgb)) * 0.25;
            float3 split = float3(outer.r, focus.g, inner.b);
            float3 rgb = mix(focus, split, bevel * film.w);
            float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
            float base = film.x * pixel.a;
            // Preserve foreground legibility even on saturated covers. Most
            // optical contrast lives at the rim, not through the label area.
            float tone = base + clamp(luma - base, -film.y * pixel.a, film.z * pixel.a)
                       * (0.49 + 0.51 * bevel);
            float cap = 0.085 * pixel.a;
            float3 hue = clamp(rgb - float3(luma), float3(-cap), float3(cap));
            rgb = float3(tone) + hue * (0.32 + 0.45 * bevel);
            return half4(half3(clamp(rgb, float3(0.0), float3(pixel.a))), pixel.a);
        }
        """.trimIndent()
    )
    shader.setFloatUniform("extent", target.width.toFloat(), target.height.toFloat())
    shader.setFloatUniform("corner", corner)
    shader.setFloatUniform("film", profile.base, profile.darkening, profile.brightening, profile.dispersion)
    return AndroidEffect.createRuntimeShaderEffect(shader, "backdrop").asComposeRenderEffect()
}
