package top.deepcommunity.app.ui.chat

import android.graphics.Bitmap
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import kotlin.math.abs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.data.model.GroupMemberDto
import top.deepcommunity.app.data.model.GroupRoomDto

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMaterial3Api::class)
class GroupManagementPanelUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val rotation = InstrumentationRegistry.getArguments().getString("feedbackRotation")?.toIntOrNull() ?: 0

    private fun configureDisplay() {
        if (rotation == 0) return
        compose.runOnUiThread {
            compose.activity.requestedOrientation = if (rotation == 1) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                else ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        }
        compose.waitUntil(20_000) {
            compose.activity.window.decorView.display?.rotation == rotation &&
                compose.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        }
    }

    private fun awaitSheet() {
        compose.waitUntil(20_000) {
            runCatching { compose.onAllNodesWithTag("group-info-list").fetchSemanticsNodes().isNotEmpty() }.getOrDefault(false)
        }
        compose.waitForIdle()
    }
    private val people = listOf(GroupMemberDto("owner", "leader", "清风", role = "owner"),
        GroupMemberDto("admin", "moderator", "晚星", role = "admin"),
        GroupMemberDto("target", "finder", "查找者")) + (1..10).map { GroupMemberDto("u$it", "user$it", "成员$it") }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        // A separate sheet window can be drawn a frame after the Compose tree
        // becomes idle. Allow the captured compositor frame to settle.
        Thread.sleep(300)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            if (rotation != 0) assertTrue("Expected a physical landscape screenshot: ${bitmap.width}x${bitmap.height}", bitmap.width > bitmap.height)
            File(instrumentation.targetContext.filesDir, "$name.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { bitmap.recycle() }
    }

    @Test fun ownerCanReachAllFourSectionsChooseAvatarAndSearchMembers() {
        var chosen: GroupManagementAction? = null
        configureDisplay()
        compose.setContent { DeepCommunityTheme {
            Surface(Modifier.fillMaxSize()) {
                GroupManagementSheet(onDismissRequest = {}) {
                    GroupInfoSheetContent(
                        roomTitle = "D友大家庭", announcement = "欢迎加入社区", openAnnouncements = {},
                    room = GroupRoomDto("g", "D友大家庭", description = "一起摸鱼、分享生活", memberCount = people.size, isMember = true),
                    onManageAction = { chosen = it }, onOpenLevels = {}, onOpenCheckinSettings = {}, onOpenBadges = {},
                    members = people, isLoading = false, myRole = "owner", currentUserId = "owner",
                    showGroupBadges = false, onShowGroupBadgesChange = {}, onMemberClick = {},
                    onKickMember = {}, onUpdateRole = { _, _ -> }, onLeaveGroup = {}
                    )
                }
            }
        } }
        awaitSheet()
        val list = compose.onNodeWithTag("group-info-list").assertIsDisplayed()
        compose.onNodeWithText("群资料与公告").assertExists()
        screenshot("group-management-owner")
        list.performScrollToNode(hasText("设置群头像"))
        compose.onNodeWithText("设置群头像").performClick()
        compose.runOnIdle { assertEquals(GroupManagementAction.Avatar, chosen) }
        list.performScrollToNode(hasText("成员管理"))
        list.performScrollToNode(hasContentDescription("搜索成员"))
        screenshot("group-management-members")
        compose.onNodeWithContentDescription("搜索成员").performTextInput("@finder")
        compose.onNodeWithContentDescription("搜索成员").performImeAction()
        list.performScrollToNode(hasText("查找者"))
        compose.onNodeWithText("查找者").assertIsDisplayed()
    }

    @Test fun ordinaryMemberDoesNotSeeManagementActionsButCanOpenNotebook() {
        var opened = 0
        configureDisplay()
        compose.setContent { DeepCommunityTheme {
            Surface(Modifier.fillMaxSize()) {
                GroupManagementSheet(onDismissRequest = {}) {
                    GroupInfoSheetContent(roomTitle = "普通群聊", announcement = "", openAnnouncements = {},
                    onManageAction = { error("unexpected privilege") }, onOpenLevels = {}, onOpenNotebook = { opened++ },
                    onOpenCheckinSettings = null, onOpenBadges = {}, members = people, isLoading = false,
                    myRole = "member", currentUserId = "target", showGroupBadges = false, onShowGroupBadgesChange = {},
                    onMemberClick = {}, onKickMember = {}, onUpdateRole = { _, _ -> }, onLeaveGroup = {})
                }
            }
        } }
        awaitSheet()
        val list = compose.onNodeWithTag("group-info-list")
        list.performScrollToNode(hasText("会话手册"))
        compose.onNodeWithText("会话手册").performClick()
        compose.runOnIdle { assertEquals(1, opened) }
        list.performScrollToNode(hasText("成员管理"))
        compose.onNodeWithText("设置群头像").assertDoesNotExist()
        compose.onNodeWithText("群管理", substring = false).assertDoesNotExist()
    }

    @Test fun touchScrollingDoesNotDragGroupWindowWhileMembersAndMessagesUpdate() {
        configureDisplay()
        var visible by mutableStateOf(false)
        var currentMembers by mutableStateOf<List<GroupMemberDto>>(emptyList())
        var newMessages by mutableStateOf(0)
        lateinit var sheet: SheetState
        lateinit var state: LazyListState
        compose.setContent { DeepCommunityTheme {
            Surface(Modifier.fillMaxSize()) {
                Column {
                    GlyphTextButton(onClick = { visible = true }) { Text("打开群聊详情") }
                    Text("新消息 $newMessages")
                }
                if (visible) {
                    val modalState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    val list = rememberLazyListState()
                    SideEffect { sheet = modalState; state = list }
                    GroupManagementSheet(onDismissRequest = { visible = false }, sheetState = modalState) {
                        GroupInfoSheetContent(
                            roomTitle = "D友大家庭", announcement = "欢迎加入社区", openAnnouncements = {},
                            room = GroupRoomDto("g", "D友大家庭", memberCount = people.size, isMember = true),
                            onManageAction = {}, onOpenLevels = {}, onOpenCheckinSettings = {}, onOpenBadges = {},
                            members = currentMembers, isLoading = currentMembers.isEmpty(), myRole = "owner",
                            currentUserId = "owner", showGroupBadges = false, onShowGroupBadgesChange = {},
                            onMemberClick = {}, onKickMember = {}, onUpdateRole = { _, _ -> },
                            onLeaveGroup = {}, listState = list
                        )
                    }
                }
            }
        } }
        compose.onNodeWithText("打开群聊详情").performClick()
        awaitSheet()
        compose.waitUntil(10_000) { sheet.currentValue == SheetValue.Expanded && !sheet.isAnimationRunning }
        val list = compose.onNodeWithTag("group-info-list").assertIsDisplayed()
        val header = compose.onNodeWithTag("group-management-fixed-header").assertIsDisplayed()
        val anchor = compose.runOnIdle { sheet.requireOffset() }
        val headerBounds = header.fetchSemanticsNode().boundsInRoot
        val viewport = list.fetchSemanticsNode().boundsInRoot

        fun assertWindowStable() {
            compose.runOnIdle {
                assertTrue("Group window anchor moved from $anchor to ${sheet.requireOffset()}",
                    abs(sheet.requireOffset() - anchor) <= 1f)
                assertEquals(SheetValue.Expanded, sheet.currentValue)
                assertEquals(SheetValue.Expanded, sheet.targetValue)
            }
            assertEquals(headerBounds, header.fetchSemanticsNode().boundsInRoot)
            assertEquals(viewport, list.fetchSemanticsNode().boundsInRoot)
        }
        // A real upward finger drag scrolls the list rather than its parent.
        list.performTouchInput { swipeUp(durationMillis = 600) }
        assertWindowStable()
        compose.runOnIdle { assertTrue(state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0) }

        // Resolve a members fetch and incoming-chat updates as the list is read.
        // Neither is allowed to change the fixed window anchor or its viewport.
        list.performScrollToIndex(1)
        val readingAnchor = compose.runOnIdle { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
        compose.runOnIdle { currentMembers = people; newMessages += 1 }
        assertWindowStable()
        compose.runOnIdle {
            assertEquals(readingAnchor, state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset)
        }
        list.performTouchInput { swipeUp(durationMillis = 550) }
        assertWindowStable()
        list.performTouchInput { swipeDown(durationMillis = 550) }
        assertWindowStable()
        list.performScrollToIndex(0)
        compose.runOnIdle { assertEquals(0, state.firstVisibleItemIndex); assertEquals(0, state.firstVisibleItemScrollOffset) }

        // At the upper list edge, the old nested-scroll sheet consumed these
        // unhandled deltas and translated in the middle of the gesture. Check
        // before finger-up, not just after the old spring could return it.
        list.performTouchInput {
            down(Offset(width / 2f, height * .26f))
            moveBy(Offset(0f, height * .16f), delayMillis = 60)
            moveBy(Offset(0f, height * .12f), delayMillis = 60)
        }
        assertWindowStable()
        list.performTouchInput {
            moveBy(Offset(0f, -height * .18f), delayMillis = 60)
            up()
        }
        assertWindowStable()

        compose.onNodeWithContentDescription("关闭群聊详情").performClick()
        compose.waitUntil(10_000) { !visible }
        compose.onNodeWithTag("group-info-list").assertDoesNotExist()
        compose.onNodeWithText("新消息 1").assertIsDisplayed()
    }
}
