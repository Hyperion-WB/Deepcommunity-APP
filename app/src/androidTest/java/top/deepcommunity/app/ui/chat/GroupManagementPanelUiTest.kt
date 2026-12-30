package top.deepcommunity.app.ui.chat

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.data.model.GroupMemberDto
import top.deepcommunity.app.data.model.GroupRoomDto

@RunWith(AndroidJUnit4::class)
class GroupManagementPanelUiTest {
    @get:Rule val compose = createComposeRule()
    private val people = listOf(GroupMemberDto("owner", "leader", "清风", role = "owner"),
        GroupMemberDto("admin", "moderator", "晚星", role = "admin"),
        GroupMemberDto("target", "finder", "查找者")) + (1..10).map { GroupMemberDto("u$it", "user$it", "成员$it") }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            File(instrumentation.targetContext.filesDir, "$name.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { bitmap.recycle() }
    }

    @Test fun ownerCanReachAllFourSectionsChooseAvatarAndSearchMembers() {
        var chosen: GroupManagementAction? = null
        compose.setContent { DeepCommunityTheme {
            Box(Modifier.fillMaxSize()) {
                GroupInfoSheetContent(
                    roomTitle = "D友大家庭", announcement = "欢迎加入社区", openAnnouncements = {},
                    room = GroupRoomDto("g", "D友大家庭", description = "一起摸鱼、分享生活", memberCount = people.size, isMember = true),
                    onManageAction = { chosen = it }, onOpenLevels = {}, onOpenCheckinSettings = {}, onOpenBadges = {},
                    members = people, isLoading = false, myRole = "owner", currentUserId = "owner",
                    showGroupBadges = false, onShowGroupBadgesChange = {}, onMemberClick = {},
                    onKickMember = {}, onUpdateRole = { _, _ -> }, onLeaveGroup = {}
                )
            }
        } }
        val list = compose.onNodeWithTag("group-info-list").assertIsDisplayed()
        compose.onNodeWithText("群资料与公告").assertExists()
        screenshot("group-management-owner")
        list.performScrollToNode(hasText("设置群头像"))
        compose.onNodeWithText("设置群头像").performClick()
        compose.runOnIdle { assertEquals(GroupManagementAction.Avatar, chosen) }
        list.performScrollToNode(hasText("成员管理"))
        screenshot("group-management-members")
        list.performScrollToNode(hasContentDescription("搜索成员"))
        compose.onNodeWithContentDescription("搜索成员").performTextInput("@finder")
        compose.onNodeWithContentDescription("搜索成员").performImeAction()
        list.performScrollToNode(hasText("查找者"))
        compose.onNodeWithText("查找者").assertIsDisplayed()
    }

    @Test fun ordinaryMemberDoesNotSeeManagementActionsButCanOpenNotebook() {
        var opened = 0
        compose.setContent { DeepCommunityTheme {
            Box(Modifier.fillMaxSize()) {
                GroupInfoSheetContent(roomTitle = "普通群聊", announcement = "", openAnnouncements = {},
                    onManageAction = { error("unexpected privilege") }, onOpenLevels = {}, onOpenNotebook = { opened++ },
                    onOpenCheckinSettings = null, onOpenBadges = {}, members = people, isLoading = false,
                    myRole = "member", currentUserId = "target", showGroupBadges = false, onShowGroupBadgesChange = {},
                    onMemberClick = {}, onKickMember = {}, onUpdateRole = { _, _ -> }, onLeaveGroup = {})
            }
        } }
        val list = compose.onNodeWithTag("group-info-list")
        list.performScrollToNode(hasText("会话手册"))
        compose.onNodeWithText("会话手册").performClick()
        compose.runOnIdle { assertEquals(1, opened) }
        list.performScrollToNode(hasText("成员管理"))
        compose.onNodeWithText("设置群头像").assertDoesNotExist()
        compose.onNodeWithText("群管理", substring = false).assertDoesNotExist()
    }
}
