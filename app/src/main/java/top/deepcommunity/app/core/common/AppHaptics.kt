package top.deepcommunity.app.core.common

import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

internal fun HapticFeedback.givePulse(pulse: Pulse) {
    if (this is AppHaptics) play(pulse)
    else ThemeManager.hapticIfEnabled(this, when (pulse) {
        Pulse.Click -> HapticFeedbackType.ContextClick
        Pulse.Hold -> HapticFeedbackType.LongPress
        Pulse.Selection -> HapticFeedbackType.GestureEnd
        Pulse.Threshold -> HapticFeedbackType.GestureThresholdActivate
        Pulse.Tick -> HapticFeedbackType.SegmentFrequentTick
        Pulse.ToggleOn -> HapticFeedbackType.ToggleOn
        Pulse.ToggleOff -> HapticFeedbackType.ToggleOff
        Pulse.Confirm -> HapticFeedbackType.Confirm
        Pulse.Reject -> HapticFeedbackType.Reject
    })
}

/** An action that already emitted a deliberate selection/confirm pulse must
 * never also get the default click. Preserve keyboard/Accessibility actions. */
internal fun HapticFeedback.clickWithFeedback(action: () -> Unit) {
    if (this is AppHaptics) click(action)
    else { action(); givePulse(Pulse.Click) }
}

internal class AppHaptics(private val view: View) : HapticFeedback {
    private val gate = PulseGate()
    private val actionPulse = ActionPulseGate()

    fun click(action: () -> Unit) = actionPulse.run(action) { play(Pulse.Click) }

    @Suppress("DEPRECATION")
    private val motor by lazy(LazyThreadSafetyMode.NONE) {
        val context = view.context
        val service = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else context.getSystemService(Vibrator::class.java)
        service?.takeIf { it.hasVibrator() }
    }

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        val pulse = when (hapticFeedbackType) {
            HapticFeedbackType.LongPress -> Pulse.Hold
            HapticFeedbackType.ContextClick -> Pulse.Click
            HapticFeedbackType.Confirm -> Pulse.Confirm
            HapticFeedbackType.GestureEnd -> Pulse.Selection
            HapticFeedbackType.GestureThresholdActivate -> Pulse.Threshold
            HapticFeedbackType.SegmentTick,
            HapticFeedbackType.SegmentFrequentTick, HapticFeedbackType.TextHandleMove,
            HapticFeedbackType.KeyboardTap -> Pulse.Tick
            HapticFeedbackType.ToggleOn -> Pulse.ToggleOn
            HapticFeedbackType.ToggleOff -> Pulse.ToggleOff
            HapticFeedbackType.Reject -> Pulse.Reject
            else -> Pulse.Click
        }
        play(pulse)
    }

    fun play(pulse: Pulse) {
        actionPulse.requested()
        if (!ThemeManager.hapticEnabled.value || !view.isAttachedToWindow ||
            !view.isShown || !view.isHapticFeedbackEnabled) return
        if (!gate.take(pulse, SystemClock.uptimeMillis())) return
        // Some OEMs acknowledge CONTEXT_CLICK without an audible/tactile action
        // on a touchscreen. Ask the system for one deliberate touch click, never both.
        dispatchPulse(
            Build.VERSION.SDK_INT, pulse,
            platform = { runCatching { platformEffect(pulse) }.getOrDefault(false) },
            preset = {
                Build.VERSION.SDK_INT >= 29 && runCatching { touchFallback(pulse) }.getOrDefault(false)
            }
        )
    }

    private fun platformEffect(pulse: Pulse): Boolean {
        val effect = when (pulse) {
            Pulse.Hold -> HapticFeedbackConstants.LONG_PRESS
            Pulse.Reject -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT
                else HapticFeedbackConstants.LONG_PRESS
            Pulse.Click -> HapticFeedbackConstants.VIRTUAL_KEY
            Pulse.Selection -> if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK
                else HapticFeedbackConstants.CLOCK_TICK
            Pulse.Confirm -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.VIRTUAL_KEY
            Pulse.Threshold -> if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                else HapticFeedbackConstants.CLOCK_TICK
            Pulse.Tick -> if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                else HapticFeedbackConstants.CLOCK_TICK
            Pulse.ToggleOn -> if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.TOGGLE_ON
                else HapticFeedbackConstants.VIRTUAL_KEY
            Pulse.ToggleOff -> if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.TOGGLE_OFF
                else HapticFeedbackConstants.VIRTUAL_KEY
        }
        return view.performHapticFeedback(effect)
    }

    @RequiresApi(29)
    @Suppress("DEPRECATION")
    private fun touchFallback(pulse: Pulse): Boolean {
        // A failed platform effect may also mean system touch feedback is off.
        // Explicitly respect that preference before using a raw vibrator fallback
        // on every API level; never use notification or ringtone usage.
        val enabled = Settings.System.getInt(
            view.context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0
        )
        if (enabled != 1) return false
        val vibrator = motor ?: return false
        val click = VibrationEffect.createPredefined(when (pulse) {
            Pulse.Click, Pulse.Selection, Pulse.ToggleOn, Pulse.ToggleOff -> VibrationEffect.EFFECT_TICK
            Pulse.Confirm -> VibrationEffect.EFFECT_CLICK
            else -> return false
        })
        if (Build.VERSION.SDK_INT >= 33) {
            // Typed touch usage lets Android enforce touch intensity, accessibility
            // and DND. No global override, custom waveform or notification channel.
            vibrator.vibrate(click, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            // The older AudioAttributes overload uses the same touch guard above.
            vibrator.vibrate(click, AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
        }
        return true
    }
}
