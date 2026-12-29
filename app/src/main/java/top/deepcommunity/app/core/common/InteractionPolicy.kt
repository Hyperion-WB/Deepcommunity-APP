package top.deepcommunity.app.core.common

internal enum class Pulse { Click, Hold, Selection, Threshold, Tick, ToggleOn, ToggleOff, Confirm, Reject }

/** One view shares feedback across sheet, tabs and controls. A scrub's
 * continuous ticks are bounded, but an intentional action or receipt never
 * disappears behind a preceding weak vibration. */
internal class PulseGate {
    private var last: Pulse? = null
    private var lastAt = 0L

    fun take(pulse: Pulse, now: Long): Boolean {
        val preceding = last
        val elapsed = if (preceding == null || now < lastAt) Long.MAX_VALUE else now - lastAt
        val suppressed = when {
            // During scrubs, frequent ticks should be discrete detents, not a buzz.
            pulse == Pulse.Tick -> elapsed < 48L
            // Releasing a scrub at its last detent shouldn't vibrate twice.
            pulse == Pulse.Selection && preceding == Pulse.Tick -> elapsed < 48L
            // Some touch implementations issue click on the tail of long-press.
            pulse == Pulse.Click && (preceding == Pulse.Hold || preceding == Pulse.Threshold) -> elapsed < 45L
            // Only deduplicate identical pulses; keep separate, deliberate actions.
            pulse == preceding -> elapsed < when (pulse) {
                Pulse.Confirm, Pulse.Reject, Pulse.Hold -> 36L
                else -> 24L
            }
            else -> false
        }
        if (suppressed) return false
        last = pulse
        lastAt = now
        return true
    }
}

/** The handler may issue a more specific touch pulse. A generic wrapper
 * should provide a fallback only when the handler did not request one. */
internal class ActionPulseGate {
    private var requests = 0L
    fun requested() { requests++ }
    fun run(action: () -> Unit, fallback: () -> Unit) {
        val before = requests
        action()
        if (before == requests) fallback()
    }
}

/** Require a little slack before rearming: hovering around the action point
 * should feel like one notch, not repeat feedback for every micro-movement. */
internal class GestureThresholdLatch(private val rearmAt: Float = .78f) {
    private var armed = true
    fun cross(progress: Float): Boolean {
        if (!progress.isFinite()) return false
        if (progress <= rearmAt) armed = true
        if (progress < 1f || !armed) return false
        armed = false
        return true
    }
}

/** Overlapping navigation, pager and lens transitions share one View. */
internal class FrameVotes(private val onChange: (Boolean) -> Unit) {
    private var count = 0

    fun begin() {
        if (++count == 1) onChange(true)
    }

    fun end() {
        check(count > 0)
        if (--count == 0) onChange(false)
    }
}

/** Both inbox view models fetch on creation. Only auto-refresh stale entries;
 * never apply this policy to user refreshes or incoming realtime events. */
internal fun entryRefreshDue(now: Long, previous: Long, busy: Boolean): Boolean =
    !busy && (now < previous || now - previous >= 8_000L)

/** Keep continuous scrubs and long presses on the platform's lighter/dedicated
 * path. A predefined touch click is available from Q, with typed usage on T+. */
internal inline fun dispatchPulse(
    sdk: Int, pulse: Pulse, platform: () -> Boolean, preset: () -> Boolean
) {
    when {
        sdk < 29 || pulse == Pulse.Tick || pulse == Pulse.Hold || pulse == Pulse.Threshold || pulse == Pulse.Reject -> platform()
        sdk >= 33 && pulse == Pulse.Click -> if (!preset()) platform()
        else -> if (!platform()) preset()
    }
}
