package top.deepcommunity.app.core.designsystem.theme

import android.animation.ValueAnimator
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.PixelCopy
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

internal class ThemeSurface(val view: View, val window: Window, val maxPixels: Int) {
    var bounds: Rect? = null
    var size: IntSize = IntSize.Zero

    suspend fun snapshot(pixelBudget: Int = maxPixels): ThemeFrame? {
        fun captureAllowed() = canCaptureThemeFrame(
            window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0,
            view.isAttachedToWindow, view.isShown
        )
        if (!captureAllowed()) return null
        val rect = bounds?.let { Rect(it) } ?: return null
        val sourceSize = size
        // A moving or keyboard-clipped sheet must never stretch a partial frame.
        if (rect.width() != sourceSize.width || rect.height() != sourceSize.height) return null
        val (w, h) = themeCaptureSize(rect.width(), rect.height(), minOf(maxPixels, pixelBudget)) ?: return null

        // Bitmap allocation/zeroing is CPU and memory work, not UI work. Keep the
        // Window readback and geometry checks on the owner thread. If cancellation
        // occurs during allocation, the finally block owns the unsubmitted buffer.
        var allocated: Bitmap? = null
        var submitted = false
        try {
            withContext(Dispatchers.Default) {
                allocated = try {
                    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                } catch (_: OutOfMemoryError) {
                    null
                }
            }
            val pixels = allocated ?: return null
            if (!captureAllowed() || size != sourceSize || bounds != rect) return null
            return suspendCancellableCoroutine { waiting ->
                if (!waiting.isActive) return@suspendCancellableCoroutine
                try {
                    PixelCopy.request(window, rect, pixels, { result ->
                        if (!waiting.isActive || result != PixelCopy.SUCCESS) {
                            pixels.recycle()
                            if (waiting.isActive) waiting.resume(null)
                        } else {
                            waiting.resume(ThemeFrame(pixels.asImageBitmap(), sourceSize))
                        }
                    }, Handler(Looper.getMainLooper()))
                    // PixelCopy owns the buffer until its callback, even if the
                    // caller's deadline expires. Never recycle an in-flight copy.
                    submitted = true
                } catch (_: IllegalArgumentException) {
                    if (waiting.isActive) waiting.resume(null)
                } catch (_: IllegalStateException) {
                    if (waiting.isActive) waiting.resume(null)
                }
            }
        } finally {
            if (!submitted) allocated?.recycle()
        }
    }
}

internal data class ThemeFrame(val image: ImageBitmap, val size: IntSize)

internal data class ThemeAppearance(
    val dark: Boolean,
    val preset: top.deepcommunity.app.core.common.AppThemePreset,
    val accent: top.deepcommunity.app.core.common.AppAccent
)

@Stable
internal class ThemeTransitionState(initial: ThemeAppearance) {
    var displayed by mutableStateOf(initial)
        private set
    var systemChromeDark by mutableStateOf(initial.dark)
        private set
    private val fade = Animatable(0f)
    private var frames by mutableStateOf<Map<ThemeSurface, ThemeFrame>>(emptyMap())
    private val surfaces = linkedSetOf<ThemeSurface>()

    fun addSurface(surface: ThemeSurface) { surfaces += surface }
    fun removeSurface(surface: ThemeSurface) {
        surfaces -= surface
        if (surface in frames) frames = frames - surface
    }

    fun drawFrame(surface: ThemeSurface, size: IntSize, draw: (ImageBitmap, Float) -> Unit) {
        val frame = frames[surface] ?: return
        val alpha = fade.value
        if (frame.size == size && alpha > 0f) draw(frame.image, alpha)
    }

    suspend fun transitionTo(requested: ThemeAppearance, allowed: Boolean) {
        val decision = themeChangeDecision(displayed, requested, allowed)
        if (decision == ThemeChangeDecision.Snap) {
            frames = emptyMap()
            displayed = requested
            systemChromeDark = requested.dark
            fade.snapTo(0f)
            return
        }

        if (decision == ThemeChangeDecision.CaptureThenCommit) {
            // Copy each already-drawn window once. The theme tree is changed
            // once, underneath the old frame, instead of covering it with a
            // solid screen or rebuilding every view each animation frame.
            val current = surfaces.toList()
            val budgets = themeCaptureAllocation(current.map { part ->
                ThemeCaptureDemand(part.size.width, part.size.height, part.maxPixels)
            })
            val captured = coroutineScope {
                current.mapIndexed { index, part ->
                    async {
                        withTimeoutOrNull(THEME_CAPTURE_TIMEOUT_MILLIS) { part.snapshot(budgets[index]) }
                            ?.let { part to it }
                    }
                }.awaitAll().filterNotNull().toMap()
            }
            fade.snapTo(if (captured.isEmpty()) 0f else 1f)
            frames = captured.filterKeys { it in surfaces }
            displayed = requested
            if (frames.isNotEmpty()) withFrameNanos { }
        }

        if (frames.isNotEmpty() && fade.value > 0f) {
            fade.animateTo(0f, tween(durationMillis = THEME_BLEND_MILLIS, easing = DeepMotion.glide)) {
                // Keep system icons legible against the old frame until the
                // destination palette dominates at the top/bottom edges.
                if (value <= .5f) systemChromeDark = displayed.dark
            }
        }
        systemChromeDark = displayed.dark
        frames = emptyMap()
    }
}

internal val LocalThemeTransition = staticCompositionLocalOf<ThemeTransitionState?> { null }

@Composable
internal fun rememberThemeTransition(requested: ThemeAppearance, allowed: Boolean): ThemeTransitionState {
    val host = LocalView.current
    val motion = remember(host) { ThemeTransitionState(requested) }
    LaunchedEffect(motion, requested, allowed) {
        motion.transitionTo(requested, allowed && host.isShown)
    }
    return motion
}

private tailrec fun Context.activityWindow(): Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> if (baseContext === this) null else baseContext.activityWindow()
    else -> null
}

/** Separately register the activity and bounded sheet faces, never the sheet
 * scrim or other apps. Temporary images are in memory and have no hit targets. */
@Composable
internal fun Modifier.themeChangeBlend(sheet: Boolean = false): Modifier {
    val motion = LocalThemeTransition.current ?: return this
    val view = LocalView.current
    val window = remember(view, sheet) {
        if (sheet) (view as? DialogWindowProvider)?.window ?: (view.parent as? DialogWindowProvider)?.window
        else view.context.activityWindow()
    } ?: return this
    val part = remember(view, window, sheet) {
        ThemeSurface(view, window, if (sheet) THEME_SHEET_MAX_PIXELS else THEME_ROOT_MAX_PIXELS)
    }
    DisposableEffect(motion, part) {
        motion.addSurface(part)
        onDispose { motion.removeSurface(part) }
    }
    return onGloballyPositioned { coordinates ->
        val bounds = coordinates.boundsInWindow()
        part.bounds = Rect(bounds.left.roundToInt(), bounds.top.roundToInt(),
            bounds.right.roundToInt(), bounds.bottom.roundToInt())
        part.size = coordinates.size
    }.drawWithContent {
        drawContent()
        val drawnSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
        motion.drawFrame(part, drawnSize) { old, alpha -> drawImage(old, dstSize = drawnSize, alpha = alpha) }
    // A retained content layer lets each fade tick invalidate only the old-frame
    // overlay. No alpha/RenderEffect on the live content and no extra bitmap.
    }.graphicsLayer()
}

@Composable
internal fun rememberThemeMotionAllowed(): Boolean {
    val device = LocalContext.current.applicationContext
    val view = LocalView.current
    val power = remember(device) { device.getSystemService(PowerManager::class.java) }
    fun readMotionPolicy() = !view.isInEditMode && allowThemeTransition(
        animatorsEnabled = ValueAnimator.areAnimatorsEnabled(),
        powerSaver = power?.isPowerSaveMode ?: false
    )
    var enabled by remember(device, view) { mutableStateOf(readMotionPolicy()) }
    if (!view.isInEditMode) DisposableEffect(device, view) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) { enabled = readMotionPolicy() }
        }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { enabled = readMotionPolicy() }
        }
        val receiverRegistered = runCatching {
            ContextCompat.registerReceiver(
                device, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.isSuccess
        val resolver = device.contentResolver
        val observerRegistered = runCatching {
            resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false, observer)
        }.isSuccess
        enabled = readMotionPolicy()
        onDispose {
            if (receiverRegistered) device.unregisterReceiver(receiver)
            if (observerRegistered) resolver.unregisterContentObserver(observer)
        }
    }
    return enabled
}
