package top.deepcommunity.app

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.notification.InboxCachedPage
import top.deepcommunity.app.ui.notification.InboxCategory
import top.deepcommunity.app.ui.notification.InboxPageCache
import top.deepcommunity.app.ui.notification.InboxPageKey
import top.deepcommunity.app.ui.notification.InboxRequestOrder

class InboxCategoryPagesTest {
    private val all = InboxPageKey(InboxCategory.ALL, 1)
    private val chat = InboxPageKey(InboxCategory.CHAT, 1)
    private val farm = InboxPageKey(InboxCategory.FARM, 1)
    private val chatMore = InboxPageKey(InboxCategory.CHAT, 2)

    @Test fun mixedPageNeverFillsAnotherCategoryAndEmptyResponseIsNotACacheMiss() {
        val cache = InboxPageCache<String>()
        cache.put(all, InboxCachedPage(listOf("mixed"), true, 10))
        cache.put(chat, InboxCachedPage(emptyList(), false, 12))
        assertNull(cache.find(farm, 20))
        assertNull(cache.find(chatMore, 20))
        val loadedEmpty = cache.find(chat, 20)!!
        assertTrue(loadedEmpty.rows.isEmpty())
        assertFalse(loadedEmpty.hasMore)
        assertTrue(cache.fresh(loadedEmpty, 20))
    }

    @Test fun warmPagesAreBoundedAndOlderOnesNeedRevalidation() {
        val cache = InboxPageCache<String>(capacity = 2, freshForMs = 25, keepForMs = 100)
        val cached = InboxCachedPage(listOf("alert"), false, 10)
        cache.put(all, cached)
        cache.put(chat, cached)
        assertSame(cached, cache.find(all, 20)) // newest used
        cache.put(farm, cached)
        assertNull(cache.find(chat, 20))
        assertTrue(cache.fresh(cached, 35))
        assertFalse(cache.fresh(cached, 36))
        assertSame(cached, cache.find(all, 80))
        assertNull(cache.find(farm, 111))
        cache.clear()
        assertNull(cache.find(all, 20))
    }

    @Test fun rapidPicksAndBackToVisiblePageCannotSettleAnOldRequest() {
        val order = InboxRequestOrder()
        val slowChat = order.next()
        val farmLater = order.next()
        assertTrue(order.isCurrent(farmLater))
        assertFalse(order.isCurrent(slowChat))
        val backToAll = order.next() // cancel and reuse already visible rows
        assertTrue(order.isCurrent(backToAll))
        assertFalse(order.isCurrent(slowChat))
        assertFalse(order.isCurrent(farmLater))
    }
}
