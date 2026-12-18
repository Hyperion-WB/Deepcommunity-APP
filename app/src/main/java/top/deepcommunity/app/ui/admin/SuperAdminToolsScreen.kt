package top.deepcommunity.app.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.ui.toolbox.ToolboxPageScaffold

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SuperAdminToolsScreen(
    onBack: () -> Unit,
    viewModel: SuperAdminToolsViewModel = hiltViewModel(),
) {
    val generation by viewModel.generation.collectAsState()
    val observed by viewModel.state.collectAsState()
    val state = observed.takeIf { it.generation == generation } ?: AdminMemberUi()
    val focus = LocalFocusManager.current
    var input by remember(generation) { mutableStateOf("") }
    var filter by remember(generation) { mutableStateOf<String?>(null) }
    var selected by remember(generation) { mutableStateOf<String?>(null) }
    var action by remember(generation, selected) { mutableStateOf<AdminMemberAction?>(null) }
    var typed by remember(generation, selected, action) { mutableStateOf("") }
    val member = state.rows.firstOrNull { it.id == selected }
    val actor = state.identity

    LaunchedEffect(generation) { viewModel.enter() }
    val writingOrChecking = state.loading && member != null
    BackHandler(enabled = writingOrChecking) {}
    val submitSearch = {
        focus.clearFocus()
        selected = null
        viewModel.search(input, filter)
    }

    ToolboxPageScaffold(title = "成员管理", subtitle = "仅超级管理员", onBackClick = { if (!writingOrChecking) onBack() }) {
        FeatheredLazyColumn(
            modifier = Modifier.weight(1f).navigationBarsPadding().imePadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (actor == null) {
                item {
                    if (state.loading) GlassProgress()
                    else {
                        AdminMemberNotice(state)
                        AdminGlassAction(onClick = viewModel::enter) { Text("重新验证") }
                    }
                }
                return@FeatheredLazyColumn
            }
            item {
                Text("按用户名或昵称搜索。此处不显示邮箱和登录信息。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(input, { input = it.take(AdminMemberQueryLimit + 1) },
                        modifier = Modifier.weight(1f), label = { Text("用户名或昵称") },
                        enabled = !state.loading, singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { if (!state.loading) submitSearch() }))
                    AdminGlassAction(enabled = adminMemberKeyword(input) != null && !state.loading, onClick = submitSearch) {
                        Text("搜索")
                    }
                }
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(null to "全部", "active" to "正常", "probation" to "见习", "banned" to "封禁")
                        .forEach { (value, label) ->
                            AdminGlassFilter(selected = filter == value, enabled = !state.loading, onClick = {
                                if (filter != value) {
                                    filter = value
                                    if (adminMemberKeyword(input) != null) submitSearch()
                                }
                            }, label = { Text(label) })
                        }
                }
            }
            if (state.loading) item { GlassProgress() }
            if (state.failure != null || state.notice != null) item { AdminMemberNotice(state) }
            if (!state.loading && state.query != null && state.rows.isEmpty() && state.failure == null) item {
                Text(if (state.nextOffset == null) "没有匹配的成员。" else "这一页没有用户名或昵称匹配。可以继续查找下一页。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(state.rows, key = { it.id }) { row ->
                AdminGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.loading,
                    onClick = { selected = row.id },
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(row.nickname?.takeIf(String::isNotBlank) ?: row.username,
                                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("@${row.username} · ${adminMemberRoleLabel(row.role)}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(adminMemberStatusLabel(row.status),
                            color = if (row.status == "banned") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (!state.loading && (state.failedOffset != null || state.nextOffset != null)) item {
                AdminGlassAction(onClick = viewModel::loadMore) {
                    Text(if (state.failedOffset != null) "重试这一页" else "继续查找")
                }
            }
        }
    }
    if (member != null && actor != null) {
        GlassBottomSheet(onDismissRequest = { if (!state.loading) selected = null }, dragHandle = null) {
            Column(Modifier.fillMaxWidth().imePadding().featheredVerticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(member.nickname?.takeIf(String::isNotBlank) ?: member.username,
                    style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("@${member.username}", style = MaterialTheme.typography.bodyMedium)
                Text("${adminMemberRoleLabel(member.role)} · ${adminMemberStatusLabel(member.status)}",
                    style = MaterialTheme.typography.titleSmall)
                val extra = listOfNotNull(
                    member.level?.let { "等级 $it" },
                    member.activeDays?.let { "活跃 $it 天" },
                    member.createdAt?.let(::joinedAdminMemberOn)?.let { "$it 加入" },
                ).joinToString(" · ")
                if (extra.isNotEmpty()) Text(extra, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.loading) GlassProgress()
                AdminMemberNotice(state)
                if (state.mustRefresh) {
                    AdminGlassAction(enabled = !state.loading, onClick = { action = null; viewModel.refresh() }) { Text("重新核对账号") }
                } else {
                    val pending = action
                    if (pending != null && pending in permittedMemberActions(actor.id, member)) {
                        Text(pending.title, style = MaterialTheme.typography.titleMedium,
                            color = if (pending.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        Text(pending.effect, style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(typed, { typed = it.take(64) }, modifier = Modifier.fillMaxWidth(),
                            enabled = !state.loading, singleLine = true, label = { Text("输入准确用户名 ${member.username}") })
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AdminGlassAction(enabled = !state.loading, onClick = { action = null }) { Text("取消") }
                            AdminGlassAction(
                                enabled = !state.loading && canConfirmMemberAction(actor.id, member, pending, typed),
                                onClick = {
                                    focus.clearFocus()
                                    val confirmed = typed
                                    action = null
                                    viewModel.moderate(member, pending, confirmed)
                                },
                            ) {
                                Text("确认${pending.title}",
                                    color = if (pending.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    } else {
                        val available = permittedMemberActions(actor.id, member)
                        available.forEach { choice ->
                            AdminGlassAction(enabled = !state.loading, onClick = { action = choice }) {
                                Text(choice.title, color = if (choice.destructive) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (available.isEmpty()) Text("此账号在移动端仅可查看。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private val memberJoinDate = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.of("Asia/Shanghai"))

private fun joinedAdminMemberOn(value: String): String? = runCatching { memberJoinDate.format(Instant.parse(value)) }.getOrNull()

@Composable
private fun AdminMemberNotice(state: AdminMemberUi) {
    val message = when (state.failure) {
        AdminMemberFailure.SessionChanged -> "账号或登录状态已变化，请重新验证。"
        AdminMemberFailure.Forbidden -> "此操作仅限仍具有超级管理员权限的账号。"
        AdminMemberFailure.InitialPassword -> "请先在账号安全修改初始密码，再进入成员管理。"
        AdminMemberFailure.InvalidSearch -> "请输入至少两个字符的用户名或昵称，不使用邮箱查询。"
        AdminMemberFailure.TargetChanged -> "成员信息已变化，未执行操作。请重新查询并核对状态。"
        AdminMemberFailure.Throttled -> "请求太频繁，请稍后重新核对。"
        AdminMemberFailure.Unavailable -> "暂时无法读取服务器，稍后可重试。"
        AdminMemberFailure.NotConfirmed -> "未确认是否已更新。请先重新查询状态，不要重复提交。"
        null -> state.notice
    } ?: return
    Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = if (state.failure == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium)
}
