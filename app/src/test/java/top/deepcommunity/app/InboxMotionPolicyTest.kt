package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Test
import top.deepcommunity.app.ui.notification.InboxSwipeStage
import top.deepcommunity.app.ui.notification.inboxDetailSlots
import top.deepcommunity.app.ui.notification.inboxSwipeStage
import top.deepcommunity.app.ui.notification.mergeInboxDetails

class InboxMotionPolicyTest {
    @Test fun firstDetailPageFillsStableSkeletonSlotsWithoutMovingOtherGroups() {
        assertEquals(6, inboxDetailSlots(total = 38, loaded = 0, loading = true))
        assertEquals(6, inboxDetailSlots(total = 38, loaded = 6, loading = false))
        assertEquals(2, inboxDetailSlots(total = 2, loaded = 0, loading = true))
        assertEquals(2, inboxDetailSlots(total = 2, loaded = 2, loading = false))
    }

    @Test fun appendsKeepExistingSlotsAndFailuresReleaseEmptyPlaceholders() {
        assertEquals(6, inboxDetailSlots(total = 38, loaded = 6, loading = true))
        assertEquals(12, inboxDetailSlots(total = 38, loaded = 12, loading = false))
        assertEquals(0, inboxDetailSlots(total = 38, loaded = 0, loading = false))
        assertEquals(0, inboxDetailSlots(total = -1, loaded = 0, loading = true))
    }

    @Test fun slowPaginationCannotUndoAnInPlaceReadOrReplaceTheVisibleRows() {
        data class Notice(val id: String, val read: Boolean)
        val visible = listOf(Notice("a", true), Notice("b", false))
        val oldSnapshot = listOf(Notice("a", false), Notice("b", false), Notice("c", false), Notice("c", false))
        assertEquals(visible + Notice("c", false), mergeInboxDetails(visible, oldSnapshot, Notice::id))
    }

    @Test fun readDetentKeepsASmallReversalAndDoesNotArmIfAlreadyRead() {
        fun stage(drag: Float, was: InboxSwipeStage, allowed: Boolean = true) =
            inboxSwipeStage(drag, 300f, 100f, was, allowed)
        assertEquals(InboxSwipeStage.REST, stage(69f, InboxSwipeStage.REST))
        assertEquals(InboxSwipeStage.READ, stage(70f, InboxSwipeStage.REST))
        assertEquals(InboxSwipeStage.READ, stage(65f, InboxSwipeStage.READ))
        assertEquals(InboxSwipeStage.REST, stage(58f, InboxSwipeStage.READ))
        assertEquals(InboxSwipeStage.REST, stage(100f, InboxSwipeStage.READ, false))
    }

    @Test fun reversingADeepDeleteReturnsToTheVisibleActionBeforeResting() {
        fun stage(drag: Float, was: InboxSwipeStage) = inboxSwipeStage(drag, 300f, 100f, was, true)
        assertEquals(InboxSwipeStage.REVEAL_DELETE, stage(-75f, InboxSwipeStage.REST))
        assertEquals(InboxSwipeStage.DEEP_DELETE, stage(-207f, InboxSwipeStage.REVEAL_DELETE))
        assertEquals(InboxSwipeStage.DEEP_DELETE, stage(-197f, InboxSwipeStage.DEEP_DELETE))
        assertEquals(InboxSwipeStage.REVEAL_DELETE, stage(-185f, InboxSwipeStage.DEEP_DELETE))
        assertEquals(InboxSwipeStage.REVEAL_DELETE, stage(-45f, InboxSwipeStage.REVEAL_DELETE))
        assertEquals(InboxSwipeStage.REST, stage(-36f, InboxSwipeStage.REVEAL_DELETE))
    }
}
