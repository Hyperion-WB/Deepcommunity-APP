package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import top.deepcommunity.app.ui.chat.ConversationKey
import top.deepcommunity.app.ui.chat.ConversationKind
import top.deepcommunity.app.ui.chat.ConversationMutes
import top.deepcommunity.app.ui.chat.pinConversations

class ConversationPreferencesTest {
    @Test fun groupMutePreservesExistingDirectSettings() {
        val before = ConversationMutes(listOf("old-group"), listOf("direct-1", "direct-2"))
        val key = ConversationKey(ConversationKind.GROUP, "new-group")
        assertEquals(
            ConversationMutes(listOf("old-group", "new-group"), before.convs),
            before.change(key, true)
        )
        assertSame(before, before.change(key, false))
    }

    @Test fun directUnmutePreservesAllGroupsAndDistinguishesMatchingIds() {
        val before = ConversationMutes(listOf("same"), listOf("same", "other"))
        val key = ConversationKey(ConversationKind.DIRECT, "same")
        assertEquals(ConversationMutes(listOf("same"), listOf("other")), before.change(key, false))
        assertSame(before, before.change(key, true))
    }

    @Test fun muteLimitDoesNotEvictAnotherId() {
        val full = (1..100).map(Int::toString)
        val before = ConversationMutes(full, listOf("direct"))
        assertNull(before.change(ConversationKey(ConversationKind.GROUP, "too-many"), true))
        assertEquals(99, before.change(ConversationKey(ConversationKind.GROUP, "1"), false)?.groups?.size)
        assertEquals(2, before.change(ConversationKey(ConversationKind.DIRECT, "additional"), true)?.convs?.size)
    }

    @Test fun pinOrderKeepsBothSectionsStableAcrossRefreshedList() {
        val recent = listOf("c", "a", "d", "b", "e")
        assertEquals(listOf("a", "b", "c", "d", "e"),
            pinConversations(recent, setOf("b", "a", "stale"), String::toString))
        assertEquals(listOf("b", "c", "a", "d", "e"),
            pinConversations(recent, setOf("b"), String::toString))
        assertSame(recent, pinConversations(recent, emptySet(), String::toString))
    }
}
