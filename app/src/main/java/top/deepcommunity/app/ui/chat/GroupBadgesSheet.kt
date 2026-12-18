package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.designsystem.component.GlassProgress
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MilitaryTech
import androidx.compose.material3.ExperimentalMaterial3Api
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.communityRow
import top.deepcommunity.app.data.api.GroupBadgeDto
import top.deepcommunity.app.data.api.MemberBadgesDto
import top.deepcommunity.app.data.model.GroupMemberDto

@Composable
internal fun GroupBadgesSheet(
    groupId: String,
    currentUserId: String,
    groupRole: String?,
    siteRole: String?,
    members: List<GroupMemberDto>,
    onDismiss: () -> Unit,
    onBadgesChanged: () -> Unit,
    initialMemberId: String? = null,
    controller: GroupBadgesController = hiltViewModel(),
) {
    if (groupId.isBlank() || currentUserId.isBlank()) return
    key(groupId, currentUserId, initialMemberId) {
        GroupBadgesBody(groupId, currentUserId, groupRole, siteRole, members, onDismiss, onBadgesChanged, initialMemberId, controller)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupBadgesBody(
    groupId: String,
    currentUserId: String,
    groupRole: String?,
    siteRole: String?,
    members: List<GroupMemberDto>,
    onDismiss: () -> Unit,
    onBadgesChanged: () -> Unit,
    initialMemberId: String?,
    controller: GroupBadgesController,
) {
    val canManage = canManageGroupMemberBadges(groupRole, siteRole)
    val joined = !groupRole.isNullOrBlank() || members.any { it.userId == currentUserId }
    var shownMemberId by remember { mutableStateOf(initialMemberId?.takeIf { canManage } ?: currentUserId) }
    var pickingMember by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    // If group privileges are withdrawn while open, the UI cannot retain
    // another member's badge list or act on it.
    val memberId = if (canManage) shownMemberId else currentUserId
    val isSelf = memberId == currentUserId
    val mayRead = if (isSelf) joined else canManage
    val mayGrant = if (isSelf) canGrantOwnGroupBadge(groupRole, siteRole, joined) else canManage
    val displayName = members.firstOrNull { it.userId == memberId }?.displayName.orEmpty()
    val close = onDismiss
    var badges by remember(memberId) { mutableStateOf<MemberBadgesDto?>(null) }
    var draftName by remember(memberId) { mutableStateOf("") }
    var toRevoke by remember(memberId) { mutableStateOf<GroupBadgeDto?>(null) }
    var badgeError by remember(memberId) { mutableStateOf<String?>(null) }
    var notice by remember(memberId) { mutableStateOf<String?>(null) }
    var loading by remember(memberId) { mutableStateOf(false) }
    var saving by remember(memberId) { mutableStateOf(false) }
    var retry by remember(memberId) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val busy = loading || saving

    LaunchedEffect(memberId, retry, mayRead) {
        if (!mayRead) {
            badges = null
            return@LaunchedEffect
        }
        loading = true
        badgeError = null
        try {
            badges = controller.badges(groupId, memberId)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Exception) {
            badgeError = (e as? GroupBadgeError)?.message ?: "铭牌未能加载，请重试。"
        } finally {
            loading = false
        }
    }

    fun runChange(allowed: Boolean, operation: suspend () -> String) {
        if (!allowed || busy || badges == null) return
        saving = true
        badgeError = null
        notice = null
        scope.launch {
            try {
                notice = operation()
                onBadgesChanged()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (e: Exception) {
                badgeError = (e as? GroupBadgeError)?.message ?: "没能保存，请重试。"
            } finally {
                saving = false
            }
        }
    }

    fun wear(badge: GroupBadgeDto?) = runChange(isSelf && joined) {
        val selected = controller.wear(groupId, badge?.id)
        badges = badges?.withWearing(selected)
        if (selected == null) "已切回等级铭牌。" else "已佩戴「$selected」。"
    }

    val managePicker = pickingMember && canManage
    val selectableMembers = remember(members, managePicker, search, currentUserId) {
        if (!managePicker) emptyList()
        else {
            val term = search.trim()
            members.asSequence().filter { it.userId != currentUserId }
                .filter { term.isEmpty() || it.displayName.contains(term, true) || it.username.contains(term, true) }
                .distinctBy { it.userId }.toList()
        }
    }
    val title = when {
        managePicker -> "管理群铭牌"
        isSelf -> "我的群铭牌"
        else -> if (displayName.isNotBlank()) "${displayName}的铭牌" else "管理群成员铭牌"
    }

    GlassBottomSheet(onDismissRequest = { if (!saving) close() }) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.78f).navigationBarsPadding().imePadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                TextButton(enabled = !saving, onClick = {
                    when {
                        managePicker -> pickingMember = false
                        !isSelf -> { shownMemberId = currentUserId; pickingMember = canManage }
                        else -> close()
                    }
                }) { Text(if (isSelf && !managePicker) "完成" else "返回") }
            }
            if (busy && !managePicker) GlassProgress(Modifier.fillMaxWidth())
            if (!managePicker && mayRead) {
                notice?.let { message ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                        BadgeHint(message, highlight = true)
                    }
                }
                badgeError?.let { error ->
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(error, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        TextButton(enabled = !busy, onClick = { retry++ }) { Text("刷新铭牌") }
                    }
                }
            }

            key(memberId, managePicker) {
                FeatheredLazyColumn(
                    state = rememberLazyListState(),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    if (managePicker) {
                        item("search") {
                            OutlinedTextField(search, { search = it.take(100) }, Modifier.fillMaxWidth(),
                                label = { Text("搜索群成员") }, singleLine = true)
                        }
                        if (selectableMembers.isEmpty()) item("none") {
                            BadgeHint(if (search.isBlank()) "没有可选择的成员，请回群资料刷新。" else "未找到匹配的群成员。")
                        }
                        items(selectableMembers, key = { "person:${it.userId}" }) { member ->
                            Column(
                                Modifier.fillMaxWidth().communityRow().clickable {
                                    shownMemberId = member.userId
                                    pickingMember = false
                                }.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(member.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (member.username.isNotBlank() && member.username != member.displayName) BadgeHint("@${member.username}")
                            }
                        }
                        return@FeatheredLazyColumn
                    }
                    if (isSelf && canManage) item("manage") {
                        TextButton(enabled = !saving, onClick = { search = ""; pickingMember = true }) { Text("为成员管理铭牌") }
                    }
                    if (!mayRead) {
                        item("access") { BadgeHint("加入群聊后才能选择自己的铭牌。") }
                        return@FeatheredLazyColumn
                    }
                    val data = badges
                    if (data == null) {
                        if (badgeError == null) item("loading") { BadgeHint("正在读取群铭牌…") }
                        return@FeatheredLazyColumn
                    }
                    item("level") {
                        BadgeEntry(
                            name = data.levelBadgeName,
                            subtitle = "等级铭牌 · Lv.${data.groupLevel}",
                            worn = data.wearing.isNullOrBlank(),
                            action = if (isSelf && !data.wearing.isNullOrBlank()) {
                                { TextButton(enabled = !busy && toRevoke == null, onClick = { wear(null) }) { Text("使用等级铭牌") } }
                            } else null,
                        )
                    }
                    item("special-title") {
                        Text("特殊铭牌", style = MaterialTheme.typography.titleMedium)
                        if (data.items.isEmpty()) BadgeHint(if (isSelf) "暂未获得特殊铭牌。" else "这位成员还没有特殊铭牌。")
                    }
                    items(data.items, key = { "badge:${it.id}" }) { badge ->
                        val worn = badge.worn || data.wearing == badge.name
                        BadgeEntry(
                            name = badge.name,
                            subtitle = null,
                            worn = worn,
                            action = {
                                Column(horizontalAlignment = Alignment.End) {
                                    if (isSelf && !worn) {
                                        TextButton(enabled = !busy && toRevoke == null, onClick = { wear(badge) }) { Text("佩戴") }
                                    }
                                    if (mayGrant) {
                                        TextButton(enabled = !busy && toRevoke == null, onClick = { toRevoke = badge }) { Text("收回") }
                                    }
                                }
                            },
                        )
                        if (toRevoke?.id == badge.id && mayGrant) {
                            BadgeHint(if (worn) "收回「${badge.name}」后，将自动切回等级铭牌。" else "确认收回「${badge.name}」？")
                            Row {
                                TextButton(enabled = !saving, onClick = { toRevoke = null }) { Text("取消") }
                                TextButton(enabled = !busy, onClick = {
                                    runChange(mayGrant) {
                                        controller.revoke(groupId, badge.id)
                                        badges = badges?.let { before ->
                                            before.copy(items = before.items.filterNot { it.id == badge.id })
                                                .withWearing(before.wearing?.takeUnless { it == badge.name })
                                        }
                                        toRevoke = null
                                        "已收回「${badge.name}」。"
                                    }
                                }) { Text("确认收回", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                    if (mayGrant) item("grant") {
                        val name = validGroupBadgeName(draftName)
                        OutlinedTextField(draftName, {
                            if (it.codePointCount(0, it.length) <= GROUP_BADGE_NAME_LIMIT) draftName = it
                        }, Modifier.fillMaxWidth(), enabled = !busy && toRevoke == null, singleLine = true,
                            label = { Text("特殊铭牌名称") }, supportingText = { Text("1～32 个字") })
                        TextButton(enabled = !busy && toRevoke == null && name != null, onClick = {
                            runChange(mayGrant) {
                                val created = controller.grant(groupId, memberId, draftName)
                                draftName = ""
                                // Response lacks the newly granted badge's ID; re-read before presenting it.
                                loading = true
                                retry++
                                if (created) "已授予「$name」。" else "这位成员已拥有「$name」。"
                            }
                        }) { Text("授予铭牌") }
                    }
                }
            }
        }
    }
}

private fun MemberBadgesDto.withWearing(selected: String?): MemberBadgesDto =
    copy(wearing = selected, items = items.map { it.copy(worn = selected != null && it.name == selected) })

@Composable
private fun BadgeEntry(name: String, subtitle: String?, worn: Boolean, action: (@Composable () -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().communityRow().heightIn(min = 54.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.MilitaryTech, null, tint = if (worn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) BadgeHint(subtitle)
            if (worn) BadgeHint("佩戴中", highlight = true)
        }
        action?.invoke()
    }
}

@Composable
private fun BadgeHint(message: String, highlight: Boolean = false) {
    Text(
        message, style = MaterialTheme.typography.bodySmall,
        color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
