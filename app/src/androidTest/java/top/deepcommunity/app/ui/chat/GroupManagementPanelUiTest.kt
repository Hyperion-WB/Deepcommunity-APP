package top.deepcommunity.app.ui.chat

import android.graphics.Bitmap
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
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
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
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
                GlassBottomSheet(onDismissRequest = {}) {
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
                GlassBottomSheet(onDismissRequest = {}) {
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
}
