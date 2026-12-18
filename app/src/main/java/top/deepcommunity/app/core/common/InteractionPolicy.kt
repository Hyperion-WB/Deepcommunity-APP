package top.deepcommunity.app.core.common

internal enum class Pulse { Click, Hold, Selection, Threshold, Tick, ToggleOn, ToggleOff, Confirm, Reject }

/** Shared across controls on the same view. Fast drags should feel like detents,
 * not a continuous buzz; don't stack a click on a just-crossed boundary. */
internal class PulseGate {
    private var last = -100L
    fun take(pulse: Pulse, now: Long): Boolean {
        val gap = when (pulse) {
            Pulse.Tick -> 34L
            Pulse.Selection, Pulse.Threshold, Pulse.ToggleOn, Pulse.ToggleOff -> 45L
            else -> 55L
        }
        if (now - last < gap) return false
        last = now
        return true
    }
}

/** Require a little slack before rearming: hovering around the action point
 * should feel like one notch, not repeat feedback for every micro-movement. */
internal class GestureThresholdLatch(private val rearmAt: Float = .78f) {
    private var armed = true
    fun cross(progress: Float): Boolean {
        if (progress <= rearmAt) armed = true
        if (progress < 1f || !armed || !progress.isFinite()) return false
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
