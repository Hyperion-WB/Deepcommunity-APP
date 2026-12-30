package top.deepcommunity.app.ui.toolbox

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.ArticleBlock
import top.deepcommunity.app.core.designsystem.component.ArticleContent
import top.deepcommunity.app.core.designsystem.component.ArticleRun
import top.deepcommunity.app.core.designsystem.component.ArticleStyle
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.core.navigation.LocalExternalLinks
import top.deepcommunity.app.data.model.BookChapterDto
import top.deepcommunity.app.data.model.BookDetailDto
import top.deepcommunity.app.data.model.PostItemDto

class NovelReaderChromeUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun nativeChapterToolsFollowDragAndCenterTapWithoutChangingPosition() {
        val chapter = BookChapterDto("c2", "山间的章节", number = 2)
        val previous = BookChapterDto("c1", "上一章")
        val next = BookChapterDto("c3", "下一章", number = 3)
        val page = NovelReadingLoad.Ready(BookDetailDto("b", "山间长篇", kind = "long"),
            chapter, PostItemDto("c2", chapter.title, createdAt = ""), previous, next)
        val paragraphs = List(120) { i ->
            ArticleBlock(ArticleContent.Paragraph(listOf(ArticleRun("第${i + 1}段。" + "暮色渐深，远处灯火点点。".repeat(8)))))
        }
        var selected = ""
        var sourceOpened = false
        var catalogOpened = false
        compose.setContent {
            DeepCommunityTheme {
                var focused by remember { mutableStateOf(false) }
                var preferences by remember { mutableStateOf(NovelReaderPreferences()) }
                NovelReaderChapter(page, preferences, paragraphs, focused, { focused = it },
                    resume = null, cloudResume = null, cloudRequested = false, deliberateChapterChange = false,
                    positionStatus = NovelPositionStatus.Saved, onPreferences = { preferences = it },
                    onCheckpoint = { _, _ -> }, onFlush = {}, onCatalog = { catalogOpened = true },
                    onChapter = { selected = it }, onPost = { sourceOpened = true })
            }
        }
        val prose = compose.onNodeWithTag("novel-reader-prose")
        val top = compose.onNodeWithTag("novel-reader-top-tools")
        val bottom = compose.onNodeWithTag("novel-reader-bottom-tools")
        top.assertIsDisplayed(); bottom.assertIsDisplayed()
        compose.onNodeWithText("目录", substring = false).performClick()
        compose.runOnIdle { assertEquals(true, catalogOpened) }
        prose.performTouchInput { swipeUp(durationMillis = 650) }
        compose.waitForIdle()
        top.assertDoesNotExist(); bottom.assertDoesNotExist()
        fun position(): Float = prose.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        val afterScroll = position()
        prose.performTouchInput { click(center) }
        compose.waitForIdle()
        top.assertIsDisplayed(); bottom.assertIsDisplayed()
        assertEquals(afterScroll, position(), .01f)
        prose.performTouchInput { longClick(center) }
        compose.waitForIdle()
        top.assertIsDisplayed(); bottom.assertIsDisplayed()
        compose.onNodeWithText("专注", substring = false).performClick()
        compose.waitForIdle()
        top.assertDoesNotExist(); bottom.assertDoesNotExist()
        compose.onNodeWithText("显示阅读工具", substring = false).performClick()
        compose.waitForIdle()
        top.assertIsDisplayed(); bottom.assertIsDisplayed()
        assertEquals(afterScroll, position(), .01f)
        compose.onNodeWithText("查看原帖", substring = false).performClick()
        compose.onNodeWithText("下一章", substring = false).performClick()
        compose.runOnIdle { assertEquals(true, sourceOpened); assertEquals("c3", selected) }
    }

    @Test fun aRealLinkDoesNotToggleReadingTools() {
        val chapter = BookChapterDto("c2", "章节", number = 2)
        val page = NovelReadingLoad.Ready(BookDetailDto("b", "测试"), chapter,
            PostItemDto("c2", chapter.title, createdAt = ""), null, null)
        val linkText = "阅读链接".repeat(20)
        val link = ArticleBlock(ArticleContent.Paragraph(listOf(ArticleRun(linkText,
            ArticleStyle(link = "https://example.invalid/")))))
        var opened = ""
        compose.setContent {
            DeepCommunityTheme {
                CompositionLocalProvider(LocalExternalLinks provides { url, _ -> opened = url }) {
                    NovelReaderChapter(page, NovelReaderPreferences(), List(25) { link }, false, {},
                        null, null, false, false, NovelPositionStatus.Idle, {}, { _, _ -> }, {}, {}, {}, {})
                }
            }
        }
        // Landscape activities may be recreated while the emulator finishes
        // applying locked rotation. Wait for the real Compose root and prose,
        // then keep the existing geometry and physical-touch assertions.
        compose.waitUntil(15000) {
            runCatching { compose.onAllNodesWithTag("novel-reader-prose").fetchSemanticsNodes().size == 1 }
                .getOrDefault(false)
        }
        val prose = compose.onNodeWithTag("novel-reader-prose")
        val bounds = prose.fetchSemanticsNode().boundsInRoot
        val links = compose.onAllNodesWithText(linkText, substring = false)
        val row = links.fetchSemanticsNodes().minByOrNull { kotlin.math.abs(it.boundsInRoot.center.y - bounds.center.y) }!!
        val target = Offset(bounds.width * .5f, row.boundsInRoot.center.y - bounds.top)
        // Real touch in a linked paragraph in the central toggle zone.
        prose.performTouchInput { click(target) }
        compose.runOnIdle { assertEquals("https://example.invalid/", opened) }
        compose.onNodeWithTag("novel-reader-top-tools").assertIsDisplayed()
        compose.onNodeWithTag("novel-reader-bottom-tools").assertIsDisplayed()
    }
}
