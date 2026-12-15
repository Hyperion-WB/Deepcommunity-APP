package top.deepcommunity.app.core.designsystem.theme

import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat

private val ThemeCoverEasing = CubicBezierEasing(.34f, .08f, .42f, 1f)

@Stable
internal class ThemeTransitionState(initialDark: Boolean) {
    var displayedDark by mutableStateOf(initialDark)
        private set
    private var veilDark by mutableStateOf(initialDark)
    private val opacity = Animatable(0f)

    val veilAlpha: Float get() = opacity.value
    val veilColor: Color get() = if (veilDark) DarkBackground else LightBackground

    /** A cancelable effect: a reversed request before the palette commit
     * simply reveals the current theme. After commit, don't swap the tint
     * beneath an opaque frame; reveal briefly, then run the usual switch. */
    suspend fun transitionTo(requestedDark: Boolean, allowed: Boolean) {
        when (planThemeTransition(displayedDark, requestedDark, veilDark, opacity.value, allowed)) {
            ThemeTransitionPlan.Snap -> {
                displayedDark = requestedDark
                opacity.snapTo(0f)
                veilDark = requestedDark
                return
            }
            ThemeTransitionPlan.Reveal -> {
                reveal(THEME_REVERSAL_DURATION)
                return
            }
            ThemeTransitionPlan.RevealThenCover -> reveal(THEME_REVERSAL_DURATION)
            ThemeTransitionPlan.CoverAndCommit -> Unit
        }
        veilDark = requestedDark
        val coverDuration = themeVeilDuration(opacity.value, THEME_VEIL_CREST, THEME_COVER_DURATION)
        if (coverDuration > 0) opacity.animateTo(THEME_VEIL_CREST, tween(coverDuration, easing = ThemeCoverEasing))
        else opacity.snapTo(THEME_VEIL_CREST)

        // Only this write rebuilds the Material + glass palettes and flips
        // system bar icon contrast. Layout, focus, routes stay in place.
        displayedDark = requestedDark
        withFrameNanos { }
        reveal(THEME_REVEAL_DURATION)
    }

    private suspend fun reveal(fullDuration: Int) {
        val time = themeVeilDuration(opacity.value, 0f, fullDuration)
        if (time > 0) opacity.animateTo(0f, tween(time, easing = DeepMotion.glide))
        else opacity.snapTo(0f)
    }
}

internal val LocalThemeTransition = staticCompositionLocalOf<ThemeTransitionState?> { null }

@Composable
internal fun rememberThemeTransition(dark: Boolean, allowed: Boolean): ThemeTransitionState {
    val host = LocalView.current
    val motion = remember(host) { ThemeTransitionState(dark) }
    LaunchedEffect(motion, dark, allowed) {
        motion.transitionTo(dark, allowed && host.isShown)
    }
    return motion
}

/** The draw phase reads opacity, so neither the theme provider nor each
 * page recomposes at frame rate. No render layer, pixels readback or input
 * interception; idle simply draws its child. Also used inside native sheets. */
@Composable
internal fun Modifier.themeChangeVeil(): Modifier {
    val motion = LocalThemeTransition.current ?: return this
    return drawWithContent {
        drawContent()
        val alpha = motion.veilAlpha
        if (alpha > THEME_VEIL_VISIBLE) drawRect(motion.veilColor, alpha = alpha)
    }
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
