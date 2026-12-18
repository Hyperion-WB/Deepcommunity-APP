package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.component.GlassSearchField
import top.deepcommunity.app.data.model.GroupMemberDto

@Composable
internal fun GroupDiscoverySheet(
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
    onChanged: () -> Unit,
    onOpenDirectory: (() -> Unit)? = null,
    vm: GroupLifecycleViewModel = hiltViewModel(),
) {
    val generation = vm.session.collectAsState().value
    val scope = rememberCoroutineScope()
    var rooms by remember(generation) { mutableStateOf<List<DiscoverGroup>>(emptyList()) }
    var quota by remember(generation) { mutableStateOf<GroupQuota?>(null) }
    var busy by remember(generation) { mutableStateOf(false) }
    var loaded by remember(generation) { mutableStateOf(false) }
    var error by remember(generation) { mutableStateOf<String?>(null) }
    var creating by rememberSaveable(generation) { mutableStateOf(false) }
    var query by rememberSaveable(generation) { mutableStateOf("") }
    var name by rememberSaveable(generation) { mutableStateOf("") }
    var description by rememberSaveable(generation) { mutableStateOf("") }
    var public by rememberSaveable(generation) { mutableStateOf(false) }
    var application by remember(generation) { mutableStateOf<DiscoverGroup?>(null) }
    var reason by remember(generation) { mutableStateOf("") }

    fun perform(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                block()
            } catch (failure: GroupLifecycleError) {
                if (generation == vm.session.value) error = failure.message
            } finally {
                if (generation == vm.session.value) busy = false
            }
        }
    }
    fun refresh() = perform {
        quota = vm.request(generation, vm.api::quota)
        rooms = vm.request(generation, vm.api::rooms).filter(GroupLifecyclePolicy::canDiscover)
        loaded = true
    }

    LaunchedEffect(generation) { refresh() }

    GlassBottomSheet(onDismissRequest = { if (!busy) onDismiss() }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (creating) "创建群聊" else "发现群聊", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge)
                if (creating) TextButton(enabled = !busy, onClick = { creating = false; error = null }) { Text("返回发现") }
                else TextButton(enabled = !busy && quota != null, onClick = { creating = true; error = null }) { Text("新建群") }
                TextButton(enabled = !busy, onClick = onDismiss) { Text("关闭") }
            }
            if (busy) GlassProgress()
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (creating) {
                val limits = quota
                OutlinedTextField(name, { name = it.take(50) }, label = { Text("群名称（2–50 字）") },
                    singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it.take(200) }, label = { Text("简介（可选）") },
                    minLines = 2, maxLines = 3, enabled = !busy, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!public, { public = false }, { Text("私密群") }, enabled = !busy)
                    if (limits?.canCreatePublic == true) FilterChip(public, { public = true }, { Text("公开群") }, enabled = !busy)
                }
                if (limits != null) {
                    Text(if (public) "公开群配额：${limits.publicCount}/${limits.publicLimit}"
                         else "私密群配额：${limits.privateCount}/${limits.privateLimit}",
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(enabled = !busy && GroupLifecyclePolicy.validName(name) && limits?.canCreate(public) == true,
                    onClick = { perform {
                        val room = vm.request(generation) { vm.api.create(CreateGroup(name.trim(), description.trim(), public)) }
                        onChanged()
                        onOpen(room.id)
                    } }) { Text("创建") }
            } else {
                GlassSearchField(query, { query = it.take(64) }, hint = "搜索群名或简介", modifier = Modifier.fillMaxWidth())
                val keyword = query.trim()
                val available = rooms.filter {
                    GroupLifecyclePolicy.entry(it, quota?.role) != GroupEntry.Hidden &&
                        (keyword.isBlank() || it.name.contains(keyword, ignoreCase = true) ||
                            it.description.orEmpty().contains(keyword, ignoreCase = true))
                }
                if (loaded && available.isEmpty()) Text(if (keyword.isBlank()) "暂无可发现的群聊" else "没有匹配的群聊")
                // Keep directory access inside this tool, sharing the existing refresh row.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = !busy, onClick = { refresh() }) { Text(if (error == null) "刷新群聊" else "重试") }
                    if (onOpenDirectory != null) {
                        TextButton(enabled = !busy, onClick = onOpenDirectory) { Text("全部群聊") }
                    }
                }
                FeatheredLazyColumn(Modifier.heightIn(max = 400.dp), contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(available, key = { it.id }) { room ->
                        val entry = GroupLifecyclePolicy.entry(room, quota?.role)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(room.name, style = MaterialTheme.typography.titleMedium)
                                Text((if (room.public) "公开群" else "私密群") + " · " + room.memberCount + " 人",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (!room.description.isNullOrBlank()) Text(room.description, maxLines = 2)
                            }
                            TextButton(enabled = !busy && entry != GroupEntry.Pending, onClick = {
                                when (entry) {
                                    GroupEntry.Open -> onOpen(room.id)
                                    GroupEntry.Request -> { application = room; reason = "" }
                                    GroupEntry.Join -> perform {
                                        vm.request(generation) { vm.api.join(room.id) }
                                        onChanged()
                                        onOpen(room.id)
                                    }
                                    else -> Unit
                                }
                            }) {
                                Text(when (entry) {
                                    GroupEntry.Open -> "进入"
                                    GroupEntry.Request -> "申请入群"
                                    GroupEntry.Pending -> "等待审核"
                                    GroupEntry.Join -> "直接加入"
                                    GroupEntry.Hidden -> ""
                                })
                            }
                        }
                    }
                }
            }
        }
    }
    application?.let { room ->
        GlassAlertDialog(onDismissRequest = { if (!busy) application = null },
            title = { Text("申请加入「" + room.name + "」") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("审核通过后才能发言。")
                    OutlinedTextField(reason, { reason = it.take(200) }, label = { Text("申请理由（可选）") },
                        minLines = 2, maxLines = 3, enabled = !busy, modifier = Modifier.fillMaxWidth())
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { application = null; error = null }) { Text("取消") } },
            confirmButton = { TextButton(enabled = !busy, onClick = { perform {
                vm.request(generation) { vm.api.apply(room.id, GroupApplication(reason.trim())) }
                rooms = rooms.map { if (it.id == room.id) it.copy(pending = true) else it }
                application = null
                onChanged()
            } }) { Text("提交申请") } })
    }
}

@Composable
internal fun GroupManagementSheet(
    groupId: String,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
    onDissolved: () -> Unit,
    vm: GroupLifecycleViewModel = hiltViewModel(),
) {
    val generation = vm.session.collectAsState().value
    val scope = rememberCoroutineScope()
    var room by remember(groupId, generation) { mutableStateOf<DiscoverGroup?>(null) }
    var role by remember(groupId, generation) { mutableStateOf<String?>(null) }
    var actor by remember(groupId, generation) { mutableStateOf<String?>(null) }
    var busy by remember(groupId, generation) { mutableStateOf(false) }
    var error by remember(groupId, generation) { mutableStateOf<String?>(null) }
    var notice by remember(groupId, generation) { mutableStateOf<String?>(null) }
    var members by remember(groupId, generation) { mutableStateOf<List<GroupMemberDto>?>(null) }
    var invite by rememberSaveable(groupId, generation) { mutableStateOf("") }
    var memberQuery by rememberSaveable(groupId, generation) { mutableStateOf("") }
    var transfer by remember(groupId, generation) { mutableStateOf<GroupMemberDto?>(null) }
    var confirmDissolve by remember(groupId, generation) { mutableStateOf(false) }

    fun runTask(block: suspend () -> Unit) {
        if (busy) return
        error = null
        busy = true
        scope.launch {
            try {
                block()
            } catch (failure: GroupLifecycleError) {
                if (generation == vm.session.value) error = failure.message
            } finally {
                if (generation == vm.session.value) busy = false
            }
        }
    }

    suspend fun loadRoleAndRoom() {
        room = null
        role = vm.request(generation, vm.api::quota).role
        actor = vm.actorId()
        room = vm.request(generation, vm.api::rooms).firstOrNull { it.id == groupId && it.member }
            ?: throw GroupLifecycleError("未找到群聊或已无访问权限。")
    }

    LaunchedEffect(groupId, generation) { runTask { loadRoleAndRoom() } }
    val current = room
    val canInvite = current?.let { GroupLifecyclePolicy.canInvite(it, role) } == true
    val canTransfer = actor != null && current?.let { GroupLifecyclePolicy.canTransfer(it, role) } == true
    val canDissolve = current?.let { GroupLifecyclePolicy.canDissolve(it, role, actor) } == true

    GlassBottomSheet(onDismissRequest = { if (!busy) onDismiss() }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(current?.name ?: "群管理", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(enabled = !busy, onClick = onDismiss) { Text("关闭") }
            }
            if (busy) GlassProgress()
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (current == null && !busy) TextButton(onClick = { runTask { loadRoleAndRoom() } }) { Text("重新加载") }
            if (current != null && !canInvite && !canTransfer && !canDissolve) Text("当前账号没有这些群管理权限。")
            if (canInvite) {
                Text("群主和管理员可将用户直接加入群聊。")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(invite, { invite = it.take(51) }, label = { Text("对方的账号名") },
                        singleLine = true, enabled = !busy, modifier = Modifier.weight(1f))
                    TextButton(enabled = !busy && GroupLifecyclePolicy.inviteUsername(invite).length in 1..50, onClick = { runTask {
                        notice = vm.request(generation) { vm.api.invite(groupId, InviteGroupUser(GroupLifecyclePolicy.inviteUsername(invite))) }.message
                        invite = ""
                        members = null
                        onChanged()
                    } }) { Text("邀请") }
                }
            }
            if (canTransfer) {
                TextButton(enabled = !busy, onClick = { runTask { members = vm.request(generation) { vm.api.members(groupId) } } }) {
                    Text(if (members == null) "选择新群主" else "刷新成员")
                }
                members?.let { people ->
                    GlassSearchField(memberQuery, { memberQuery = it.take(50) }, hint = "筛选已有成员", modifier = Modifier.fillMaxWidth())
                    val candidates = people.filter { it.userId != actor && it.role != "owner" &&
                        (it.displayName.contains(memberQuery, ignoreCase = true) || it.username.contains(memberQuery, ignoreCase = true)) }
                    if (candidates.isEmpty()) Text("没有符合条件的群成员。")
                    FeatheredLazyColumn(Modifier.heightIn(max = 200.dp)) {
                        items(candidates, key = { it.userId }) { user ->
                            TextButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = { transfer = user }) {
                                Text(user.displayName + " · @" + user.username)
                            }
                        }
                    }
                }
            }
            if (canDissolve) TextButton(enabled = !busy, onClick = { confirmDissolve = true }) {
                Text("解散群聊", color = MaterialTheme.colorScheme.error)
            }
        }
    }
    transfer?.takeIf { canTransfer }?.let { target ->
        GlassAlertDialog(onDismissRequest = { if (!busy) transfer = null }, title = { Text("转让群主") },
            text = {
                Column {
                    Text("确定将群主转让给 @" + target.username + "？原群主不再具有群主权限。")
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { transfer = null; error = null }) { Text("取消") } },
            confirmButton = { TextButton(enabled = !busy, onClick = { runTask {
                notice = vm.request(generation) { vm.api.transfer(groupId, TransferGroupOwner(target.userId)) }.message
                transfer = null
                members = null
                onChanged()
                loadRoleAndRoom()
            } }) { Text("确认转让") } })
    }
    if (confirmDissolve && canDissolve) {
        GlassAlertDialog(onDismissRequest = { if (!busy) confirmDissolve = false }, title = { Text("解散「" + current?.name.orEmpty() + "」？") },
            text = {
                Column {
                    Text("群聊及其消息将被删除。此操作无法撤销。")
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { confirmDissolve = false; error = null }) { Text("取消") } },
            confirmButton = { TextButton(enabled = !busy, onClick = { runTask {
                vm.request(generation) { vm.api.dissolve(groupId) }
                confirmDissolve = false
                room = null
                onChanged()
                onDissolved()
            } }) { Text("确认解散", color = MaterialTheme.colorScheme.error) } })
    }
}
