package top.deepcommunity.app.ui.navigation

/** Distinguish an actual sidebar toggle from a new entry, login or window resize.
 * This is a transient UI identity, never saved with the account or message. */
internal enum class TabletPaneMove { Settle, RevealIndex, Resize }

internal data class TabletPaneScene(
    val owner: String, val detail: String?, val kind: TabletPaneKind,
    val layoutMode: String, val primary: Boolean, val shown: Boolean,
) {
    fun moveFrom(before: TabletPaneScene): TabletPaneMove = when {
        primary || before.primary || owner != before.owner || layoutMode != before.layoutMode -> TabletPaneMove.Settle
        shown == before.shown -> TabletPaneMove.Settle
        detail != null && detail == before.detail && kind == before.kind -> TabletPaneMove.Resize
        shown -> TabletPaneMove.RevealIndex
        else -> TabletPaneMove.Settle
    }
}
