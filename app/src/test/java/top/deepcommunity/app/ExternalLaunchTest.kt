package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.navigation.ExternalLaunch
import top.deepcommunity.app.ui.navigation.ExternalLaunchQueue
import top.deepcommunity.app.ui.navigation.LaunchDestination
import top.deepcommunity.app.ui.navigation.LaunchStep
import top.deepcommunity.app.ui.navigation.POST_BODY_LIMIT
import top.deepcommunity.app.ui.navigation.SharedText
import top.deepcommunity.app.ui.navigation.nextLaunchStep
import top.deepcommunity.app.ui.navigation.prepareSharedText
import top.deepcommunity.app.ui.post.CreatePostUiState
import top.deepcommunity.app.ui.post.ShareImportPlan

class ExternalLaunchTest {
    @Test fun onlyPlainCharactersAreReadAndLinksSurvive() {
        val actual = " 分享 🌱\r\nhttps://example.org/path?a=1&b=2\u0000\r第二行\t"
        val charSequence = object : CharSequence by actual {
            override fun toString(): String = error("Styled payload must not drive conversion")
        }
        val result = prepareSharedText(charSequence) as SharedText.Ready
        assertEquals(" 分享 🌱\nhttps://example.org/path?a=1&b=2\n第二行\t", result.text)
        assertSame(SharedText.Missing, prepareSharedText(null))
        assertSame(SharedText.Missing, prepareSharedText("\t\n\u0000"))
    }

    @Test fun rejectsOversizeWithoutReadingIt() {
        val overSize = object : CharSequence {
            override val length = POST_BODY_LIMIT + 1
            override fun get(index: Int): Char = error("Do not read an oversized payload")
            override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = error("Do not copy it")
        }
        assertSame(SharedText.TooLong, prepareSharedText(overSize))
        val max = "🌱".repeat(POST_BODY_LIMIT / 2)
        assertEquals(max, (prepareSharedText(max) as SharedText.Ready).text)
    }

    @Test fun coldShareWaitsForSignInThenOpensExistingComposerFlow() {
        val message = ExternalLaunch.Share("要分享的正文")
        assertEquals(LaunchStep.WAIT, nextLaunchStep(message, false, null))
        assertEquals(LaunchStep.WAIT, nextLaunchStep(message, true, LaunchDestination.SIGN_IN))
        assertEquals(LaunchStep.OPEN_COMPOSER, nextLaunchStep(message, true, LaunchDestination.MAIN))
        assertEquals(LaunchStep.OFFER_IN_COMPOSER, nextLaunchStep(message, true, LaunchDestination.COMPOSER))
        var editor = CreatePostUiState()
        val queue = ExternalLaunchQueue()
        queue.offer(message, 42)
        val id = queue.pending!!.id
        assertFalse(queue.complete(id, 42, false) { error("Not authenticated") })
        assertTrue(queue.complete(id, 42, true) {
            editor = editor.importSharedText((it as ExternalLaunch.Share).text, appendConfirmed = false)!!
            true
        })
        assertFalse(queue.complete(id, 42, true) { error("Already consumed") })
        assertEquals(CreatePostUiState(content = "要分享的正文"), editor)
        assertEquals("请输入标题", editor.validationError(publish = true))
    }

    @Test fun accountSwitchDropsUnreadShareAndRejectsOldDialogs() {
        val queue = ExternalLaunchQueue()
        queue.offer(ExternalLaunch.Share("account A"), 3)
        val accountA = queue.pending!!.id
        assertFalse(queue.complete(accountA, 4, true) { error("Wrong account") })
        queue.discardStale(4)
        assertNull(queue.pending)
        queue.offer(ExternalLaunch.Share("account B"), 4)
        val accountB = queue.pending!!.id
        assertFalse(queue.complete(accountA, 4, true) { error("Stale dialog cannot touch newer share") })
        assertTrue(queue.complete(accountB, 4, true) { (it as ExternalLaunch.Share).text == "account B" })
        assertNull(queue.pending)
    }

    @Test fun warmShareCannotOverwriteDraftAndRequiresExplicitAppend() {
        val editor = CreatePostUiState(
            title = "已有标题", currentDraftId = "123", categoryId = 1, declaration = "原创",
            content = "原稿\n", tagsText = "标签", attachPoll = true, pollTitle = "投票",
            pollOptions = listOf("选项一", "选项二")
        )
        val queue = ExternalLaunchQueue()
        queue.offer(ExternalLaunch.Share("新链接"), 0)
        val id = queue.pending!!.id
        assertFalse(queue.complete(id, 0, true) {
            editor.importSharedText((it as ExternalLaunch.Share).text, appendConfirmed = false) != null
        })
        assertEquals(id, queue.pending!!.id)
        assertTrue(queue.complete(id, 0, true) {
            assertEquals(editor.copy(content = "原稿\n\n新链接"),
                editor.importSharedText((it as ExternalLaunch.Share).text, appendConfirmed = true))
            true
        })
        assertNull(queue.pending)
    }

    @Test fun ignoresWithoutMutatingAndRespectsDraftMetadata() {
        val cases = listOf(
            CreatePostUiState(currentDraftId = "saved-but-empty"),
            CreatePostUiState(categoryId = 3, categoryChanged = true),
            CreatePostUiState(declaration = "转载"),
            CreatePostUiState(contentType = "html"),
            CreatePostUiState(pollOptions = listOf("", "", "")),
            CreatePostUiState(title = "  "),
            CreatePostUiState(content = " ")
        )
        for (editor in cases) {
            val queue = ExternalLaunchQueue()
            queue.offer(ExternalLaunch.Share("分享"), 0)
            assertEquals(ShareImportPlan.CONFIRM_APPEND, editor.sharedTextPlan("分享"))
            assertNull(editor.importSharedText("分享", appendConfirmed = false))
            assertTrue(queue.complete(queue.pending!!.id, 0, true) { true }) // Ignore only consumes the offer.
            assertNull(queue.pending)
        }
        assertEquals(ShareImportPlan.PREFILL, CreatePostUiState(categoryId = 3).sharedTextPlan("分享"))
    }

    @Test fun busyAndOversizeDraftsDoNotChange() {
        for (editor in listOf(
            CreatePostUiState(isSubmitting = true), CreatePostUiState(isSavingDraft = true),
            CreatePostUiState(isUploadingImage = true), CreatePostUiState(showDraftsSheet = true),
            CreatePostUiState(postSubmitted = true)
        )) {
            assertEquals(ShareImportPlan.WAIT, editor.sharedTextPlan("分享"))
            assertNull(editor.importSharedText("分享", appendConfirmed = true))
        }
        val editor = CreatePostUiState(content = "a".repeat(POST_BODY_LIMIT - 4))
        assertEquals(ShareImportPlan.TOO_LONG, editor.sharedTextPlan("abc"))
        assertNull(editor.importSharedText("abc", appendConfirmed = true))
        val max = editor.importSharedText("ab", appendConfirmed = true)!!
        assertEquals(POST_BODY_LIMIT, max.content.length)
        assertTrue(max.content.endsWith("\n\nab"))
    }

    @Test fun launchShortcutsReuseCurrentEditorOrOpenNativeChatWithoutResettingMain() {
        assertEquals(LaunchStep.COMPLETE, nextLaunchStep(ExternalLaunch.CreatePost, true, LaunchDestination.COMPOSER))
        assertEquals(LaunchStep.OPEN_COMPOSER, nextLaunchStep(ExternalLaunch.CreatePost, true, LaunchDestination.MAIN))
        assertEquals(LaunchStep.SHOW_CHAT_TAB, nextLaunchStep(ExternalLaunch.Chats, true, LaunchDestination.MAIN))
        assertEquals(LaunchStep.OPEN_CHATS, nextLaunchStep(ExternalLaunch.Chats, true, LaunchDestination.COMPOSER))
        assertEquals(LaunchStep.COMPLETE, nextLaunchStep(ExternalLaunch.Chats, true, LaunchDestination.CHATS))
        assertEquals(LaunchStep.WAIT, nextLaunchStep(ExternalLaunch.Chats, false, LaunchDestination.MAIN))
    }

    @Test fun scanShortcutOnlyOpensScannerWithinAnAuthenticatedNavigationStack() {
        assertEquals(LaunchStep.WAIT, nextLaunchStep(ExternalLaunch.ScanWebsite, false, LaunchDestination.MAIN))
        assertEquals(LaunchStep.WAIT, nextLaunchStep(ExternalLaunch.ScanWebsite, true, LaunchDestination.SIGN_IN))
        assertEquals(LaunchStep.WAIT, nextLaunchStep(ExternalLaunch.ScanWebsite, true, null))
        assertEquals(LaunchStep.OPEN_WEBSITE_SCAN,
            nextLaunchStep(ExternalLaunch.ScanWebsite, true, LaunchDestination.COMPOSER))
        assertEquals(LaunchStep.COMPLETE,
            nextLaunchStep(ExternalLaunch.ScanWebsite, true, LaunchDestination.WEBSITE_SCAN))
    }
}
