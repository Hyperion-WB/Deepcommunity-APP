package top.deepcommunity.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetCardTest {
    @Test fun sizesIncludeOneRowCompactWideAndTallArrangements() {
        assertEquals(WidgetSize.Strip, WidgetSize.fit(160, 60))
        assertEquals(WidgetSize.Strip, WidgetSize.fit(500, 111))
        assertEquals(WidgetSize.Compact, WidgetSize.fit(160, 112))
        assertEquals(WidgetSize.Compact, WidgetSize.fit(263, 300))
        assertEquals(WidgetSize.Wide, WidgetSize.fit(264, 112))
        assertEquals(WidgetSize.Wide, WidgetSize.fit(350, 153))
        assertEquals(WidgetSize.Detail, WidgetSize.fit(264, 154))
        for (size in WidgetSize.entries) assertEquals(size, WidgetSize.fit(size.width, size.height))
    }

    @Test fun publicArrayUsesOnlyTheTitleAndAuthorWithoutLeakingExtraData() {
        val feed = """[{"title":"新动态","author":{"nickname":"作者"},"content_md":"hidden","unread_count":42}]"""
        val card = WidgetCard.parse(feed, "09:18")
        assertEquals(WidgetCard("最新", "新动态", "@作者", "09:18"), card)
        assertEquals("打开深度社区，最新，新动态，@作者，09:18", card.description)
        assertFalse(card.description.contains("hidden"))
        assertFalse(card.description.contains("42"))
    }

    @Test fun olderEnvelopesStillWorkWithoutNullAuthorLabels() {
        for (key in listOf("items", "data", "list")) {
            val body = """{"$key":[{"title":"标题","author_nickname":null,"author_username":"user"}]}"""
            assertEquals("@user", WidgetCard.parse(body, "22:00").author)
        }
        val anonymous = WidgetCard.parse("""[{"title":"标题","author":null}]""", "22:00")
        assertTrue(anonymous.author.isEmpty())
        assertFalse(anonymous.description.contains("@"))
    }

    @Test fun failuresAndLoadingNeverPretendToBeASuccessfulSync() {
        val empty = WidgetCard.parse("[]", "06:04")
        assertEquals("暂无公开动态", empty.title)
        assertEquals("06:04", empty.time)
        for (input in listOf("no", "{}", "[{}]", """[{"title":null}]""", """{"detail":"private"}""")) {
            assertEquals(WidgetCard.Offline, WidgetCard.parse(input, "12:00"))
        }
        for (state in listOf(WidgetCard.Offline, WidgetCard.Restricted, WidgetCard.Loading)) {
            assertEquals("", state.time)
            assertTrue(state.description.contains(state.status))
        }
    }

    @Test fun previewTextIsBoundedAndDoesNotBreakSupplementaryCharacters() {
        val name = "a".repeat(39) + "🌱tail"
        val body = """[{"title":"例子\n\n\u202E正文","author_username":"$name"}]"""
        val card = WidgetCard.parse(body, "10:37")
        assertEquals("例子 正文", card.title)
        assertTrue(card.author.endsWith("🌱…"))
    }
}
