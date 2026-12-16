package top.deepcommunity.app.core.notification

import org.junit.Assert.assertEquals
import org.junit.Test

class BackgroundGroupPolicyTest {
    @Test fun firstSampleDoesNotAnnounceOldUnread() {
        assertEquals(InboxAction.NONE, backgroundGroupAction(null, 24, false))
    }
    @Test fun onlyUnreadGrowthMayAnnounce() {
        assertEquals(InboxAction.ANNOUNCE, backgroundGroupAction(4, 9, false))
        assertEquals(InboxAction.SYNC_ACTIVE, backgroundGroupAction(9, 9, false))
        assertEquals(InboxAction.SYNC_ACTIVE, backgroundGroupAction(9, 2, false))
    }
    @Test fun recentLiveNotificationDoesNotAnnounceAggregateAgain() {
        assertEquals(InboxAction.SYNC_ACTIVE, backgroundGroupAction(4, 9, false, recentLive = true))
    }
    @Test fun quietOrNoUnreadCancelsTheCard() {
        assertEquals(InboxAction.CANCEL, backgroundGroupAction(5, 12, true))
        assertEquals(InboxAction.CANCEL, backgroundGroupAction(5, 0, false))
    }
}
