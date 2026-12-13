package top.deepcommunity.app.core.designsystem.component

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
internal class DockBackdrop(val source: GraphicsLayer) : NestedScrollConnection {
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
    // One timer per scroll gesture. No Compose state write per pixel or frame.
    if (state.moving) {
        LaunchedEffect(state) {
            do {
                delay(140)
            } while (SystemClock.uptimeMillis() - state.lastScroll < 120)
            state.moving = false
        }
    }
    return state
}

internal fun Modifier.dockSource(state: DockBackdrop?): Modifier {
    if (state == null) return this
    return nestedScroll(state).onSizeChanged { state.sourceSize = it }.drawWithContent {
        state.source.record { this@drawWithContent.drawContent() }
        drawLayer(state.source)
    }
}

@Composable
internal fun Modifier.dockGlass(state: DockBackdrop?, bottomInset: Dp): Modifier {
    if (state == null || Build.VERSION.SDK_INT < 31) return this
    val sample = rememberGraphicsLayer()
    return drawWithCache {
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
        val blur = AndroidEffect.createBlurEffect(8.dp.toPx() * sx, 8.dp.toPx() * sy, Shader.TileMode.CLAMP)
        val soft = blur.asComposeRenderEffect()
        val lens = if (Build.VERSION.SDK_INT >= 33) runCatching {
            refractedGlass(target, blur)
        }.getOrDefault(soft) else soft
        onDrawBehind {
            // Sample lower-resolution content under the dock, not the controls or their labels.
            sample.clip = true
            sample.renderEffect = if (state.moving) soft else lens
            sample.record(this, layoutDirection, bounds) {
                scale(sx, sy, pivot = Offset.Zero) {
                    translate(left, top) { drawLayer(state.source) }
                }
            }
            scale(1f / sx, 1f / sy, pivot = Offset.Zero) { drawLayer(sample) }
        }
    }
}

@RequiresApi(33)
private fun refractedGlass(target: DockSample, blur: AndroidEffect): RenderEffect {
    // A capsule's normal comes from the nearest point on its centre line. Bend
    // only the rim: one texture lookup, no colour-channel or multi-pass dispersion.
    val shader = RuntimeShader(
        """
        uniform shader backdrop;
        uniform float2 extent;
        half4 main(float2 p) {
            float2 centre = extent * 0.5;
            float r = min(centre.x, centre.y);
            float2 q = p - centre;
            float2 v = q - float2(clamp(q.x, r - centre.x, centre.x - r), 0.0);
            float rim = smoothstep(0.52, 1.0, length(v) / r);
            return backdrop.eval(p - v * (0.22 * rim));
        }
        """.trimIndent()
    )
    shader.setFloatUniform("extent", target.width.toFloat(), target.height.toFloat())
    val lens = AndroidEffect.createRuntimeShaderEffect(shader, "backdrop")
    return AndroidEffect.createChainEffect(lens, blur).asComposeRenderEffect()
}
