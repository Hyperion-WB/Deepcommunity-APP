package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatViewportAnchorTest {
    private val pinned = ChatViewportSample(620, 21, "latest", atEnd = true, scrolling = false)

    @Test fun imeResizePreservesPreviouslyPinnedBottom() {
        val anchor = ChatViewportAnchor()
        assertFalse(anchor.update(pinned))
        assertTrue(anchor.update(pinned.copy(measuredHeight = 540, atEnd = false)))
        assertTrue(anchor.update(pinned.copy(measuredHeight = 460, atEnd = false)))
        assertFalse(anchor.update(pinned.copy(measuredHeight = 430, atEnd = true)))
    }

    @Test fun readingHistoryAndDraggingDoNotFollowResize() {
        val anchor = ChatViewportAnchor()
        assertFalse(anchor.update(pinned.copy(atEnd = false)))
        assertFalse(anchor.update(pinned.copy(measuredHeight = 520, atEnd = false)))
        anchor.update(pinned)
        assertFalse(anchor.update(pinned.copy(measuredHeight = 470, atEnd = false, scrolling = true)))
        assertFalse(anchor.update(pinned.copy(measuredHeight = 430, atEnd = false)))
    }

    @Test fun changedTailAndUnmeasuredLayoutAreNotViewportCorrections() {
        val anchor = ChatViewportAnchor()
        anchor.update(pinned.copy(measuredHeight = 0))
        assertFalse(anchor.update(pinned))
        assertFalse(anchor.update(pinned.copy(measuredHeight = 520, renderedCount = 22, tailKey = "next", atEnd = false)))
    }
    @Test fun modalResizeCannotInheritPinnedHoldOrReacquireThroughFalseTail() {
        val anchor = ChatViewportAnchor()
        assertFalse(anchor.update(pinned))
        assertTrue(anchor.update(pinned.copy(measuredHeight = 560, atEnd = false)))
        // Opening the modal revokes an in-progress composer resize hold.
        assertFalse(anchor.update(pinned.copy(measuredHeight = 480, atEnd = false, overlayBlocked = true)))
        assertFalse(anchor.update(pinned.copy(measuredHeight = 700, atEnd = true, overlayBlocked = true)))
        assertFalse(anchor.update(pinned.copy(measuredHeight = 540, atEnd = false, overlayBlocked = true)))
        // The first unobscured frame must not use the covered sample.
        assertFalse(anchor.update(pinned.copy(measuredHeight = 600, atEnd = false)))
        assertFalse(anchor.update(pinned.copy(measuredHeight = 620, atEnd = false)))
        // A genuine later user return to the bottom still gets normal IME attachment.
        assertFalse(anchor.update(pinned))
        assertTrue(anchor.update(pinned.copy(measuredHeight = 520, atEnd = false)))
    }
}
