package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.notification.InboxReadTarget
import top.deepcommunity.app.ui.notification.compactInboxCategoryLayout
import top.deepcommunity.app.ui.notification.inboxPageReadTargets
import top.deepcommunity.app.ui.notification.inboxShowsPagination
import top.deepcommunity.app.ui.notification.inboxVisibleRows

class InboxOrganizePolicyTest {
    private data class Row(val id: String, val read: Boolean, val group: Boolean = false)

    @Test fun unreadUsesWholeVisibleCardAndKeepsOrder() {
        val page = listOf(Row("read", true), Row("group", false, true), Row("single", false))
        assertEquals(page, inboxVisibleRows(page, false, Row::read))
        assertEquals(listOf("group", "single"), inboxVisibleRows(page, true, Row::read).map(Row::id))
    }

    @Test fun onlyExactUnreadIdsInTheConfirmedPageCanEnterReadBatch() {
        val page = listOf(Row("group", false, true), Row("single", false), Row("read", true), Row("group", false, true))
        assertEquals(
            listOf(InboxReadTarget("group", true), InboxReadTarget("single", false)),
            inboxPageReadTargets(page, Row::read) { InboxReadTarget(it.id, it.group) }
        )
    }

    @Test fun emptyFilteredPageCanStillNavigateToNextOrPrevious() {
        assertTrue(inboxShowsPagination(1, hasMore = true))
        assertTrue(inboxShowsPagination(2, hasMore = false))
        assertFalse(inboxShowsPagination(1, hasMore = false))
    }

    @Test fun narrowAndScaledScreensUseRoomyTwoRowTabs() {
        assertTrue(compactInboxCategoryLayout(296f, 1f))
        assertTrue(compactInboxCategoryLayout(500f, 1.5f))
        assertFalse(compactInboxCategoryLayout(336f, 1f))
    }
}
