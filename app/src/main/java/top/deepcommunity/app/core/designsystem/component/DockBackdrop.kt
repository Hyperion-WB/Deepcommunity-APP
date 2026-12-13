package top.deepcommunity.app.core.designsystem.component

import top.deepcommunity.app.core.common.dockTextureAlpha
import top.deepcommunity.app.core.common.LocalRouteMoving
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.State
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
    val source: GraphicsLayer, private val routeMoving: State<Boolean>
) : NestedScrollConnection {
    val texture = Animatable(0f)
    var sourceSize by mutableStateOf(IntSize.Zero)
    var moving by mutableStateOf(false)
    var transitioning by mutableStateOf(false)
    val paused get() = moving || transitioning || routeMoving.value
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
    val routeMoving = LocalRouteMoving.current
    val state = remember(source, routeMoving) { DockBackdrop(source, routeMoving) }
    // Reverse smoothly from the current amount, never change the shell.
    LaunchedEffect(state) {
        snapshotFlow { state.paused }.collectLatest { paused ->
            state.texture.animateTo(if (paused) 0f else 1f, tween(if (paused) 75 else 145))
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
        if (state.paused) {
            drawContent()
        } else {
            state.source.record { this@drawWithContent.drawContent() }
            drawLayer(state.source)
        }
    }
}

@Composable
internal fun Modifier.dockGlass(state: DockBackdrop?, bottomInset: Dp): Modifier {
    if (state == null || Build.VERSION.SDK_INT < 31) return this
    val sample = rememberGraphicsLayer()
    // Keep the cached render effects across badge changes and finger previews.
    val glass = remember(state, bottomInset, sample) {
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
                refractedGlass(target)
            }.getOrNull() else null
            sample.clip = true
            sample.renderEffect = lens ?: AndroidEffect.createBlurEffect(
                4.dp.toPx() * sx, 4.dp.toPx() * sy, Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
            var linked = false
            onDrawBehind {
                val alpha = dockTextureAlpha(state.texture.value)
                if (alpha <= 0f) return@onDrawBehind
                // Retain a reference to the same source layer. Changing the
                // blend never re-records the page or the sample commands.
                if (!linked) {
                    if (state.paused) return@onDrawBehind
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
private fun refractedGlass(target: DockSample): RenderEffect {
    // A capsule's normal comes from the nearest point on its centre line. Bend
    // only the rim. A symmetric four-tap filter needs no intermediate blur layer.
    val shader = RuntimeShader(
        """
        uniform shader backdrop;
        uniform float2 extent;
        half4 main(float2 p) {
            float2 centre = extent * 0.5;
            float r = min(centre.x, centre.y);
            float2 q = p - centre;
            float2 v = q - float2(clamp(q.x, r - centre.x, centre.x - r), 0.0);
            float radius = length(v);
            float2 normal = v / max(radius, 0.001);
            float edge = clamp(radius / r, 0.0, 1.0);
            // Roll the last third of the glass inward. Leave the centre undistorted.
            float bevel = smoothstep(0.66, 1.0, edge);
            float2 uv = p - normal * (r * 0.36 * bevel * bevel);
            float2 d = float2(1.2, 0.65);
            half4 pixel = (backdrop.eval(uv + d) + backdrop.eval(uv - d)
                         + backdrop.eval(uv + float2(-d.y, d.x))
                         + backdrop.eval(uv + float2(d.y, -d.x))) * 0.25;
            // A narrow, directional specular lobe and a darker inner seam make
            // the curved edge legible even above an untextured page.
            float facing = dot(normal, float2(-0.6, -0.8));
            float glint = smoothstep(0.935, 0.998, edge);
            float bounce = 1.0 - smoothstep(0.0, 0.037, abs(edge - 0.855));
            float light = max(facing, 0.0) + 0.60 * max(-facing, 0.0);
            float seam = smoothstep(0.81, 0.91, edge) * (1.0 - glint);
            float3 rgb = float3(pixel.rgb);
            float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
            rgb = mix(float3(luma), rgb, 0.55) * (1.0 - 0.09 * seam);
            rgb = mix(rgb, float3(pixel.a), glint * light * 0.86 + bounce * 0.10);
            return half4(half3(clamp(rgb, float3(0.0), float3(pixel.a))), pixel.a);
        }
        """.trimIndent()
    )
    shader.setFloatUniform("extent", target.width.toFloat(), target.height.toFloat())
    return AndroidEffect.createRuntimeShaderEffect(shader, "backdrop").asComposeRenderEffect()
}
