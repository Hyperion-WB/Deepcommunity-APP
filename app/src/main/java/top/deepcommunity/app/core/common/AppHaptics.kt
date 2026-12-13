package top.deepcommunity.app.core.common

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

internal fun HapticFeedback.givePulse(pulse: Pulse) {
    if (this is AppHaptics) play(pulse)
    else ThemeManager.hapticIfEnabled(this)
}

/** Use platform effects without flags that override the user's system setting. */
internal class AppHaptics(private val view: View) : HapticFeedback {
    private val gate = PulseGate()

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        play(if (hapticFeedbackType == HapticFeedbackType.LongPress) Pulse.Hold else Pulse.Click)
    }

    fun play(pulse: Pulse) {
        if (!ThemeManager.hapticEnabled.value || !view.isAttachedToWindow || !view.isHapticFeedbackEnabled) return
        if (!gate.take(pulse, SystemClock.uptimeMillis())) return
        val effect = when (pulse) {
            Pulse.Hold -> HapticFeedbackConstants.LONG_PRESS
            Pulse.Click -> HapticFeedbackConstants.CONTEXT_CLICK
            Pulse.Selection -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.CONTEXT_CLICK
            Pulse.Tick -> if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK
                else HapticFeedbackConstants.CLOCK_TICK
            Pulse.ToggleOn -> if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.TOGGLE_ON
                else HapticFeedbackConstants.CONTEXT_CLICK
            Pulse.ToggleOff -> if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.TOGGLE_OFF
                else HapticFeedbackConstants.CLOCK_TICK
        }
        if (!view.performHapticFeedback(effect) && pulse != Pulse.Tick) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }
}
