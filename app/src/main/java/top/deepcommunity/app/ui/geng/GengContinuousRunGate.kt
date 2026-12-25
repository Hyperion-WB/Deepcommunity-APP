package top.deepcommunity.app.ui.geng

/**
 * Main-thread-only lease for the UI's continuous-battle scheduler. A lease is
 * minted only by a new explicit start. Pausing, leaving the page or stopping
 * invalidates it permanently; a later resume never revives an old delayed run.
 *
 * This deliberately does not own/cancel the ViewModel's mutation job. A battle
 * that was already persisted and submitted must still finish or reconcile.
 */
internal class GengContinuousRunGate {
    private var nextTicket = 0L
    private var current: Long? = null

    fun begin(active: Boolean, resumed: Boolean): Long? {
        if (!active || !resumed || current != null) return null
        return (++nextTicket).also { current = it }
    }

    fun stop() { current = null }

    fun permits(ticket: Long, active: Boolean, resumed: Boolean, ready: Boolean): Boolean =
        current == ticket && active && resumed && ready
}

/** A delayed continuation must still be on the exact just-settled revision
 * and account. Unknown/pending writes must never be replaced by a new battle. */
internal fun GengBrawlUiState.readyForContinuousBattle(owner: String?, revision: Int): Boolean =
    owner != null && accountId == owner && snapshot?.revision == revision &&
        !requiresSignIn && !loading && !busy && !pending && error == null
