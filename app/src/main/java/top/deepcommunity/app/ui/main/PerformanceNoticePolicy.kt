package top.deepcommunity.app.ui.main

/** Levels come from the public server status; unknown/stale responses cannot imply recovery. */
internal enum class PerformanceLevel { FULL, GUARDED, CORE }

internal data class PerformanceSnapshot(
    val level: PerformanceLevel,
    val revision: String,
    val changedAt: Long,
)

internal fun verifiedPerformanceSnapshot(
    level: String?,
    revision: String?,
    changedAt: Long?,
    fresh: Boolean,
): PerformanceSnapshot? {
    if (!fresh || revision.isNullOrBlank() || revision.length > 160 ||
        revision.any(Char::isISOControl) || changedAt == null || changedAt <= 0L) return null
    val parsed = when (level) {
        "full" -> PerformanceLevel.FULL
        "guarded" -> PerformanceLevel.GUARDED
        "core" -> PerformanceLevel.CORE
        else -> return null
    }
    return PerformanceSnapshot(parsed, revision, changedAt)
}

internal enum class PerformanceNoticeDecision { KEEP, SHOW, HIDE }

/** One baseline per foreground session, retained across pause/resume but not app restarts. */
internal class PerformanceNoticeTracker {
    var current: PerformanceSnapshot? = null
        private set
    private val shownRevisions = LinkedHashSet<String>()

    fun observe(next: PerformanceSnapshot?): PerformanceNoticeDecision {
        val previous = current
        if (next == null || (previous != null && next.changedAt < previous.changedAt)) {
            return PerformanceNoticeDecision.KEEP
        }
        current = next
        // First result is just a baseline—even if the server is already protecting itself.
        if (previous == null) return PerformanceNoticeDecision.KEEP
        if (next.level.ordinal < previous.level.ordinal) return PerformanceNoticeDecision.HIDE
        if (next.level.ordinal <= previous.level.ordinal || next.level == PerformanceLevel.FULL ||
            !shownRevisions.add(next.revision)) return PerformanceNoticeDecision.KEEP
        if (shownRevisions.size > 32) shownRevisions.remove(shownRevisions.first())
        return PerformanceNoticeDecision.SHOW
    }

    fun nextPollDelayMillis(valid: Boolean): Long = when {
        !valid -> 60_000L
        current?.level == PerformanceLevel.GUARDED || current?.level == PerformanceLevel.CORE -> 20_000L
        else -> 30_000L
    }
}
