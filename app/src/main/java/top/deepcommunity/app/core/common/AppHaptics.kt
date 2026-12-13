package top.deepcommunity.app.core.common

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** Map action feedback to Android click effects, instead of editor-handle movement. */
internal class AppHaptics(private val view: View) : HapticFeedback {
    private var last = -100L
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        if (!ThemeManager.hapticEnabled.value || !view.isAttachedToWindow) return
        val now = SystemClock.uptimeMillis()
        if (now - last < 55) return
        val effect = if (hapticFeedbackType == HapticFeedbackType.LongPress) HapticFeedbackConstants.LONG_PRESS
        else HapticFeedbackConstants.CONTEXT_CLICK
        if (view.performHapticFeedback(effect) || view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)) {
            last = now
        }
    }
}
