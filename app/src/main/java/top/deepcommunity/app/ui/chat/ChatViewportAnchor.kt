package top.deepcommunity.app.ui.chat

internal data class ChatViewportSample(
    val measuredHeight: Int,
    val renderedCount: Int,
    val tailKey: String?,
    val atEnd: Boolean,
    val scrolling: Boolean,
    val overlayBlocked: Boolean = false
)

/** Keep the latest bubble above a moving IME/composer only if it was pinned
 * before the resize. Dragging or a changed history edge revokes this hold. */
internal class ChatViewportAnchor {
    private var previous: ChatViewportSample? = null
    private var holding = false

    fun update(sample: ChatViewportSample): Boolean {
        val before = previous
        previous = sample
        if (before == null || sample.measuredHeight <= 0 || before.measuredHeight <= 0 ||
            sample.renderedCount <= 0 || sample.tailKey == null ||
            sample.tailKey != before.tailKey || sample.renderedCount != before.renderedCount ||
            sample.scrolling || before.scrolling || sample.overlayBlocked || before.overlayBlocked) {
            holding = false
            return false
        }
        if (sample.measuredHeight == before.measuredHeight) {
            // A scroll with no resize (including a programmatic jump to non-tail)
            // must not be mistaken for a keyboard-driven move.
            if (!sample.atEnd) holding = false
            return false
        }
        holding = holding || before.atEnd
        return holding && !sample.atEnd
    }
}
