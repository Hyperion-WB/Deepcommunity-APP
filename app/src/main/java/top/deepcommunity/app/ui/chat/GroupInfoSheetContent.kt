package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.GroupCheckinStatusDto
import top.deepcommunity.app.data.model.GroupMemberDto
import top.deepcommunity.app.data.model.GroupRoomDto

private data class GroupPanelEntry(val label: String, val icon: ImageVector, val click: () -> Unit, val danger: Boolean = false)

/** 
 * Group management is a long, interactive list, not a swipe-to-expand panel.
 * A Material modal's nested drag connection can consume unhandled list deltas
 * (especially at edges), moving the whole window and then settling it back.
 * Keep native entrance/dismiss, scrim, back and IME behavior, but leave all
 * scrolling gestures to the one list. Its explicit close control remains fixed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupManagementSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val dismiss = rememberUpdatedState(onDismissRequest)
    var closing by remember { mutableStateOf(false) }
    GlassBottomSheet(
        onDismissRequest = onDismissRequest, sheetState = sheetState,
        dragHandle = null, sheetGesturesEnabled = false
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(
                Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("group-management-fixed-header"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("群聊详情", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                GlassIconButton(onClick = {
                    if (!closing) {
                        closing = true
                        scope.launch {
                            try {
                                sheetState.hide()
                                if (!sheetState.isVisible) dismiss.value()
                            } finally {
                                closing = false
                            }
                        }
                    }
                }, enabled = !closing) {
                    GlyphIcon(Icons.Outlined.Close, "关闭群聊详情", Modifier.size(20.dp))
                }
            }
        }
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GroupInfoSheetContent(
    roomTitle: String,
    announcement: String,
    openAnnouncements: () -> Unit,
    room: GroupRoomDto? = null,
    onManageAction: (GroupManagementAction) -> Unit,
    onOpenLevels: () -> Unit,
    onOpenNotebook: () -> Unit = {},
    onOpenHighlights: () -> Unit = {},
    siteRole: String? = null,
    onOpenCheckinSettings: (() -> Unit)?,
    onOpenBadges: (() -> Unit)?,
    members: List<GroupMemberDto>,
    isLoading: Boolean,
    myRole: String?,
    currentUserId: String?,
    groupCheckinStatus: GroupCheckinStatusDto? = null,
    onCheckin: () -> Unit = {},
    checkinBusy: Boolean = false,
    membersError: Boolean = false,
    onRetryMembers: () -> Unit = {},
    showGroupBadges: Boolean,
    onShowGroupBadgesChange: (Boolean) -> Unit,
    onMemberClick: (GroupMemberDto) -> Unit,
    onKickMember: (String) -> Unit,
    onUpdateRole: (String, String) -> Unit,
    onMuteMember: (String, Int) -> Unit = { _, _ -> },
    onUnmuteMember: (String) -> Unit = {},
    onOpenRequests: () -> Unit = {},
    onLeaveGroup: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val haptic = LocalHapticFeedback.current
    var selectedMemberForAction by remember { mutableStateOf<GroupMemberDto?>(null) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var expandMembers by rememberSaveable { mutableStateOf(false) }
    var memberLimit by rememberSaveable { mutableIntStateOf(24) }
    val actions = groupManagementActions(myRole, siteRole, currentUserId != null && room?.creatorId == currentUserId)
    val canApprove = myRole in setOf("owner", "admin")
    val visible = remember(members, query) { matchingGroupMembers(members, query) }
    val count = if (members.isEmpty() && (isLoading || membersError)) room?.memberCount else members.size
    val ready = quickGroupCheckinStatus(groupCheckinStatus)
    // The outer viewport is invariant while refreshing members; only its lazy content
    // changes. No network-dependent sheet anchor or nested scrolling member grid.
    Box(Modifier.fillMaxWidth().fillMaxHeight(.86f), contentAlignment = Alignment.TopCenter) {
        // A fixed header already separates the list from the sheet edge. Avoid
        // compositing the entire interactive pane into an offscreen feather
        // buffer or stretching it elastically at either edge of the viewport.
        LazyColumn(
            Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("group-info-list"),
            state = listState,
            overscrollEffect = null,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item("header") {
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    UserAvatar(room?.finalAvatarUrl, roomTitle, size = 48.dp)
                    Column(Modifier.weight(1f)) {
                        Text(roomTitle, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(when (myRole) { "owner" -> "群主"; "admin" -> "管理员"; else -> "群成员" } +
                            (count?.let { " · ${it} 人" } ?: ""), style = MaterialTheme.typography.bodySmall,
                            color = DeepTheme.extended.textSecondary)
                    }
                }
            }
            item("details") {
                GroupPanelCard("群资料与公告") {
                    Text(room?.description?.takeIf(String::isNotBlank) ?: "暂无群简介", style = MaterialTheme.typography.bodySmall,
                        color = DeepTheme.extended.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    GlassSettingsRow("群公告", Icons.Outlined.Campaign, openAnnouncements,
                        explanation = announcement.lineSequence().firstOrNull { it.isNotBlank() }?.trimStart('#', ' ') ?: "查看最新公告和历史")
                    if (GroupManagementAction.Details in actions) {
                        GlassSettingsRow("编辑群资料", Icons.Outlined.Edit, { onManageAction(GroupManagementAction.Details) })
                    }
                }
            }
            item("interaction") {
                GroupPanelCard("群互动") {
                    val entries = buildList {
                        add(GroupPanelEntry("群等级榜", Icons.Outlined.Leaderboard, onOpenLevels))
                        add(GroupPanelEntry("会话手册", Icons.Outlined.Article, onOpenNotebook))
                        add(GroupPanelEntry("群精华", Icons.Outlined.AutoAwesome, onOpenHighlights))
                        onOpenBadges?.let { add(GroupPanelEntry("我的群铭牌", Icons.Outlined.Badge, it)) }
                        onOpenCheckinSettings?.let { add(GroupPanelEntry("签到设置", Icons.Outlined.Settings, it)) }
                    }
                    GroupPanelGrid(entries)
                    GlassSettingsRow("群签到", Icons.Outlined.EventAvailable, onCheckin,
                        explanation = (ready as? QuickGroupCheckin.Blocked)?.reason ?: "发送「${groupCheckinStatus?.text.orEmpty()}」完成签到",
                        value = if (checkinBusy) "签到中" else if (ready is QuickGroupCheckin.Ready) "可签到" else ready.label,
                        enabled = !checkinBusy, showChevron = false)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("显示群聊勋章", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("只影响我看到的消息", style = MaterialTheme.typography.labelSmall, color = DeepTheme.extended.textSecondary)
                        }
                        GlassSwitch(showGroupBadges, onShowGroupBadgesChange, modifier = Modifier.semantics { contentDescription = "显示群聊勋章" })
                    }
                }
            }
            if (canApprove || actions.any { it != GroupManagementAction.Details }) item("management") {
                GroupPanelCard("群管理") {
                    if (canApprove) GlassSettingsRow("入群申请审批", Icons.Outlined.Assignment, onOpenRequests)
                    if (GroupManagementAction.Invite in actions) GlassSettingsRow("邀请成员", Icons.Outlined.PersonAdd, { onManageAction(GroupManagementAction.Invite) })
                    if (GroupManagementAction.Avatar in actions) GlassSettingsRow("设置群头像", Icons.Outlined.PhotoCamera, { onManageAction(GroupManagementAction.Avatar) })
                    if (GroupManagementAction.Transfer in actions) GlassSettingsRow("转让群主", Icons.Outlined.ManageAccounts, { onManageAction(GroupManagementAction.Transfer) })
                    if (GroupManagementAction.Dissolve in actions) GroupDangerRow("解散群聊") { onManageAction(GroupManagementAction.Dissolve) }
                }
            }
            item("members") {
                GroupPanelCard("成员管理") {
                    val owner = members.firstOrNull { it.role == "owner" }
                    val admins = members.count { it.role == "admin" }
                    Text(if (owner != null) "群主 · ${owner.displayName}" else "群主 · 待加载", style = MaterialTheme.typography.bodySmall)
                    Text("管理员 · $admins 人", style = MaterialTheme.typography.bodySmall)
                    GlassSearchField(query, { query = it.take(50); memberLimit = 24 }, "搜索成员", Modifier.fillMaxWidth(), onClear = { query = ""; memberLimit = 24 })
                    Text("成员列表 · ${count?.let { "$it 人" } ?: "读取中"}", style = MaterialTheme.typography.labelMedium, color = DeepTheme.extended.textSecondary)
                    if (isLoading && members.isEmpty()) {
                        Box(Modifier.fillMaxWidth().height(86.dp), contentAlignment = Alignment.Center) { GlassWaitingMark(strokeWidth = 2.dp, modifier = Modifier.size(24.dp)) }
                    } else if (membersError && members.isEmpty()) {
                        GlyphTextButton(onClick = onRetryMembers, modifier = Modifier.fillMaxWidth().heightIn(min = 86.dp)) { Text("成员读取失败 · 重试") }
                    } else if (visible.isEmpty()) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 86.dp), contentAlignment = Alignment.Center) { Text(if (query.isBlank()) "暂无成员" else "没有匹配的成员") }
                    } else {
                        val preview = if (expandMembers || query.isNotBlank()) emptyList() else visible.take(8)
                        if (preview.isNotEmpty()) GroupMemberPreview(preview, onTap = { selectedMemberForAction = it }, onLong = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress); onMemberClick(it)
                        })
                        if (visible.size > 8 && query.isBlank()) GlyphTextButton(onClick = {
                            expandMembers = !expandMembers; memberLimit = 24
                        }, modifier = Modifier.fillMaxWidth()) { Text(if (expandMembers) "收起列表" else "查看全部成员") }
                        if (visible.size <= 8 && query.isBlank() && !expandMembers) {
                            GlyphTextButton(onClick = { expandMembers = true }, modifier = Modifier.fillMaxWidth()) { Text("查看全部成员") }
                        }
                        if (expandMembers && visible.size <= 8) GlyphTextButton(onClick = { expandMembers = false }, modifier = Modifier.fillMaxWidth()) { Text("收起列表") }
                    }
                    Text("长按成员头像，可快速 @ 对方", style = MaterialTheme.typography.labelSmall, color = DeepTheme.extended.textSecondary)
                }
            }
            if (query.isNotBlank() || expandMembers) {
                items(visible.take(memberLimit), key = { it.userId }) { member ->
                    GlassSettingsSurface {
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).combinedClickable(onClick = { selectedMemberForAction = member },
                            onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onMemberClick(member) })
                            .padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            UserAvatar(member.finalAvatarUrl, member.displayName, size = 40.dp)
                            Column(Modifier.weight(1f)) {
                                Text(member.displayName, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("@${member.username} · ${memberRoleLabel(member.role)}", style = MaterialTheme.typography.bodySmall,
                                    color = DeepTheme.extended.textSecondary)
                            }
                        }
                    }
                }
                if (visible.size > memberLimit) item("more") { GlyphTextButton(onClick = { memberLimit += 24 }, modifier = Modifier.fillMaxWidth()) { Text("加载更多成员") } }
            }
            item("leave") { GlassSettingsSurface { GroupDangerRow("退出该群聊") { showLeaveConfirm = true } } }
        }
    }
    // 成员管理操作面板 (统一极简液态质感)
    selectedMemberForAction?.let { initial ->
        val member=members.firstOrNull { it.userId==initial.userId } ?: return@let
        val isOwner = myRole == "owner" || siteRole in listOf("admin","super_admin")
        val mayModerate=mayManageChatTarget(currentUserId,myRole,siteRole,member.userId,member.role)
        val atName = member.username.takeIf { it.isNotBlank() } ?: member.displayName
        val roleDesc = if (member.role == "owner") "群主" else if (member.role == "admin") "管理员" else "普通成员"

        val actionList = mutableListOf<DialogActionItem>().apply {
                // @Ta
                add(
                    DialogActionItem(
                        title = "@$atName",
                        subtitle = "在群聊中提及 Ta",
                        onClick = { selectedMemberForAction = null; onMemberClick(member) }
                    )
                )

                // 禁言操作
                if (mayModerate) {
                    add(
                        DialogActionItem(
                            title = "禁言 1 小时",
                            subtitle = "限制该成员在当前群内发言 60 分钟",
                            onClick = { selectedMemberForAction = null; onMuteMember(member.userId, 60) }
                        )
                    )
                }

                // 群主授权操作
                if (isOwner && mayModerate && member.role != "owner") {
                    val isCurrentlyAdmin = member.role == "admin"
                    add(
                        DialogActionItem(
                            title = if (isCurrentlyAdmin) "撤销管理员" else "设为管理员",
                            subtitle = if (isCurrentlyAdmin) "降为普通成员权限" else "赋予群成员管理与禁言权限",
                            onClick = {
                                selectedMemberForAction = null; onUpdateRole(member.userId, if (isCurrentlyAdmin) "member" else "admin")
                            }
                        )
                    )
                }

                // 移出群聊
                if (mayModerate && member.role != "owner") {
                    add(
                        DialogActionItem(
                            title = "移出群聊",
                            subtitle = "将该成员踢出当前群组",
                            isDanger = true,
                            onClick = { selectedMemberForAction = null; onKickMember(member.userId) }
                        )
                    )
                }
        }

        DeepActionDialog(
            onDismissRequest = { selectedMemberForAction = null },
            title = "成员管理",
            subtitle = "@$atName · $roleDesc",
            actions = actionList
        )
    }

    // 退出群聊确认 (统一极简液态质感)
    if (showLeaveConfirm) {
        DeepConfirmDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = "退出群聊",
            message = "确定要退出群聊「$roomTitle」吗？退出后将无法接收该群的后续消息。",
            confirmText = "确定退出",
            dismissText = "取消",
            isDanger = true,
            onConfirm = {
                showLeaveConfirm = false
                onLeaveGroup()
            }
        )
    }
}

@Composable
private fun GroupPanelCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    GlassSettingsSurface {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 4.dp))
            content()
        }
    }
}

@Composable
private fun GroupPanelGrid(entries: List<GroupPanelEntry>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = when {
            maxWidth < 240.dp || LocalDensity.current.fontScale > 1.25f -> 1
            maxWidth >= 252.dp && LocalDensity.current.fontScale <= 1.12f -> 3
            else -> 2
        }
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            entries.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    row.forEach { entry ->
                        GlassSettingsSurface(Modifier.weight(1f)) {
                            GlyphTextButton(onClick = entry.click, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp), contentPadding = PaddingValues(horizontal = 3.dp, vertical = 5.dp)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    GlyphIcon(entry.icon, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(entry.label, style = MaterialTheme.typography.labelMedium, maxLines = 2)
                                }
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun GroupDangerRow(label: String, onClick: () -> Unit) {
    GlyphTextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(label, color = MaterialTheme.colorScheme.error)
    }
}

private fun memberRoleLabel(role: String) = when (role) { "owner" -> "群主"; "admin" -> "管理员"; else -> "成员" }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupMemberPreview(members: List<GroupMemberDto>, onTap: (GroupMemberDto) -> Unit, onLong: (GroupMemberDto) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = when { LocalDensity.current.fontScale > 1.25f -> 3; maxWidth < 300.dp -> 4; maxWidth < 440.dp -> 5; else -> 6 }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            members.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { member ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).combinedClickable(
                            onClick = { onTap(member) }, onLongClick = { onLong(member) }).padding(vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            UserAvatar(member.finalAvatarUrl, member.displayName, size = 38.dp)
                            Text(member.displayName, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (member.role != "member") Text(memberRoleLabel(member.role), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
