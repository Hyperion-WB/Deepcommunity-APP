package top.deepcommunity.app.ui.navigation

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.GroupRoomDto

class SharedImageIntakePolicyTest {
    @Test fun acceptsOnlySingleSendWithImageType() {
        assertTrue(isImageShare("android.intent.action.SEND", "image/jpeg"))
        assertFalse(isImageShare("android.intent.action.SEND_MULTIPLE", "image/*"))
        assertFalse(isImageShare("android.intent.action.SEND", "text/plain"))
        assertFalse(isImageShare("android.intent.action.SEND", null))
    }

    @Test fun checksPixelAndDimensionLimitsWithoutIntegerOverflow() {
        assertTrue(acceptableSharedImageDimensions(3024, 4032))
        assertFalse(acceptableSharedImageDimensions(10000, 10000))
        assertFalse(acceptableSharedImageDimensions(1, Int.MAX_VALUE))
        assertFalse(acceptableSharedImageDimensions(-1, 500))
        assertEquals(16L * 1024 * 1024, SHARED_IMAGE_MAX_BYTES)
    }

    @Test fun chooserKeepsDeepResultsAndMatchesNormalizedQueries() {
        val directs = sharedImageDirectChoices((1..70).map { ConversationDto("id-$it", peerNickname = "Reader $it") })
        assertEquals(70, filterSharedImageChoices(directs, "").size)
        assertEquals("id-70", filterSharedImageChoices(directs, "  reader 70 ").single().target.id)
    }

    @Test fun chooserOnlyListsUniqueValidTargetsAndSeparatesGroupIds() {
        val directs = sharedImageDirectChoices(listOf(
            ConversationDto("same", peerNickname = "", peerUsername = "用户名"),
            ConversationDto("same", peerUsername = "重复"),
            ConversationDto("../bad", peerUsername = "异常")
        ))
        val groups = sharedImageGroupChoices(listOf(
            GroupRoomDto("same", "已加入", isMember = true),
            GroupRoomDto("unjoined", "未加入"),
            GroupRoomDto("../bad", "异常", isMember = true)
        ))
        assertEquals(listOf("direct:same"), directs.map(SharedChatChoice::key))
        assertEquals("用户名", directs.single().label)
        assertEquals(listOf("group:same"), groups.map(SharedChatChoice::key))
    }

    @Test fun refusesChatRouteInjection() {
        assertTrue(validSharedImageDestination("493adeb0-b33d-4034-ab39-def405012f57"))
        for (id in listOf("/", "..", "abc/def", "abc?group=true", "abc%2Fdef", "")) {
            assertFalse(validSharedImageDestination(id))
        }
    }
}
