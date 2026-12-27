package top.deepcommunity.app.core.designsystem.component

import top.deepcommunity.app.core.common.dockSceneOpacity
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import top.deepcommunity.app.core.common.DockSample
import top.deepcommunity.app.core.common.supportsBackdrop

/**
 * The page and the dock are siblings. Record the page once as GPU drawing commands,
 * not a bitmap or an offscreen texture. Only the small dock sample gets a filter.
 */
internal class DockBackdrop(
    val source: GraphicsLayer
) {
    var sourceSize by mutableStateOf(IntSize.Zero)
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
    return remember(source) { DockBackdrop(source) }
}

internal fun Modifier.dockSource(state: DockBackdrop?): Modifier {
    if (state == null) return this
    return onSizeChanged { state.sourceSize = it }.drawWithContent {
        state.source.record { this@drawWithContent.drawContent() }
        drawLayer(state.source)
    }
}

/**
 * Put Kyant0's real Backdrop/AAR lens on a deliberately tiny optical sibling.
 * The caller supplies a matchParentSize backing Box with no text or semantics.
 * The lens samples a retained page display list and is composited back into the
 * stable clip. All taps, drag targets and glyphs stay outside the texture.
 */
@Composable
internal fun Modifier.dockGlass(
    state: DockBackdrop?,
    bottomInset: Dp,
    dark: Boolean,
    corner: Dp?
): Modifier {
    if (state == null || Build.VERSION.SDK_INT < 31) return this
    val hostSize = remember { mutableStateOf(IntSize.Zero) }
    val sdk = Build.VERSION.SDK_INT
    val effect = remember(state, hostSize, bottomInset, corner, dark, sdk) {
        // Use Kyant's public Backdrop contract to inject our bounded projection.
        // We own how the source is captured; Kyant owns lens/blur and sampling.
        val scene = object : Backdrop {
            override val isCoordinatesDependent = false

            override fun DrawScope.drawBackdrop(
                density: Density,
                coordinates: LayoutCoordinates?,
                layerBlock: (GraphicsLayerScope.() -> Unit)?
            ) {
                val host = hostSize.value
                val page = state.sourceSize
                if (host == IntSize.Zero || page == IntSize.Zero ||
                    size.width <= 0f || size.height <= 0f) return
                val x = (host.width - page.width) * .5f
                val y = host.height + bottomInset.toPx() - page.height
                scale(size.width / host.width, size.height / host.height, pivot = Offset.Zero) {
                    translate(x, y) { drawLayer(state.source) }
                }
            }
        }
        val film = glassSceneProfile(dark)
        val lensProfile = glassLensProfile(dark)
        val detailed = sdk >= 33
        Modifier.onSizeChanged { hostSize.value = it }
            .layout { measurable, constraints ->
                // Every caller uses matchParentSize, so these are the fixed,
                // unscaled dimensions of the visible glass surface.
                val w = constraints.maxWidth
                val h = constraints.maxHeight
                if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight || w == 0 || h == 0) {
                    val child = measurable.measure(constraints)
                    layout(child.width, child.height) { child.place(0, 0) }
                } else {
                    val sample = DockSample.fit(w, h, detailed)
                    val child = measurable.measure(Constraints.fixed(sample.width, sample.height))
                    layout(w, h) {
                        child.placeWithLayer(0, 0) {
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = w.toFloat() / sample.width
                            scaleY = h.toFloat() / sample.height
                            alpha = dockSceneOpacity(sdk, dark)
                        }
                    }
                }
            }
            .drawPlainBackdrop(
                backdrop = scene,
                shape = {
                    val host = hostSize.value
                    if (corner == null || host.width <= 0 || host.height <= 0) CircleShape
                    else {
                        val sample = DockSample.fit(host.width, host.height, detailed)
                        RoundedCornerShape(corner * minOf(sample.width.toFloat() / host.width,
                            sample.height.toFloat() / host.height))
                    }
                },
                effects = {
                    val host = hostSize.value
                    // The modifier may attach before layout. Avoid doing any
                    // shader work until both measured bounds are valid.
                    if (host.width > 0 && host.height > 0 && size.width.isFinite() && size.height.isFinite() &&
                        size.width > 0f && size.height > 0f
                    ) {
                        val ratio = minOf(size.width / host.width, size.height / host.height)
                        if (sdk >= 33) {
                            try {
                                lens(
                                    refractionHeight = minOf(size.height * .43f, lensProfile.shoulderDp.dp.toPx() * ratio),
                                    refractionAmount = lensProfile.offsetDp.dp.toPx() * ratio,
                                    depthEffect = true,
                                    chromaticAberration = true
                                )
                            } catch (_: IllegalArgumentException) {
                                blur(lensProfile.fallbackBlurDp.dp.toPx() * ratio)
                            } catch (_: IllegalStateException) {
                                blur(lensProfile.fallbackBlurDp.dp.toPx() * ratio)
                            }
                        } else {
                            blur(lensProfile.fallbackBlurDp.dp.toPx() * ratio)
                        }
                        colorControls(film.brightness, film.contrast, film.saturation)
                    }
                },
                onDrawBackdrop = { draw ->
                    if (state.sourceSize != IntSize.Zero) draw()
                }
            )
    }
    return then(effect)
}
