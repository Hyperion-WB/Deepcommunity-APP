package top.deepcommunity.app.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommunityPostLinkTest {
    @Test fun goesToCanonicalPublicPost() {
        assertEquals("https://deepcommunity.top/p/00aa-bb", communityPostLink("00aa-bb", "published"))
    }

    @Test fun neverOffersDraftScheduledOrUnverifiedLinks() {
        for (status in listOf("draft", "scheduled", "deleted", "", null))
            assertNull(communityPostLink("00aa-bb", status))
    }

    @Test fun neverSharesCallerSuppliedHostPathOrQuery() {
        for (id in listOf("", "../other", "https://bad.example", "id?secret=abc", "id#foo", "a".repeat(129)))
            assertNull(communityPostLink(id, "published"))
    }
}
