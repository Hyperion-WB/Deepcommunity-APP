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
import androidx.compose.foundation.rememberScrollState
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.GlassProgress

@Composable
internal fun GroupLevelsSheet(
    roomId: String,
    onDismiss: () -> Unit,
    vm: GroupLevelViewModel = hiltViewModel(),
) {
    val session = vm.session.collectAsState().value
    var board by remember(roomId, session) { mutableStateOf<GroupLevels?>(null) }
    var error by remember(roomId, session) { mutableStateOf<String?>(null) }
    var loading by remember(roomId, session) { mutableStateOf(true) }
    var refresh by remember(roomId, session) { mutableIntStateOf(0) }
    LaunchedEffect(roomId, session, refresh) {
        loading = true
        error = null
        try {
            board = vm.levels(roomId, session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "等级榜加载失败。"
        } finally {
            loading = false
        }
    }
    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("群等级榜", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(enabled = !loading, onClick = { refresh++ }) { Text(if (error != null) "重试" else "刷新") }
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
            Text("本群前 20 名 · 不计入全站等级", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (loading) GlassProgress()
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            board?.own?.let { result ->
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("我的群等级 · Lv." + result.level)
                        GroupLevelSummary(result)
                    }
                }
            }
            val rows = board?.items.orEmpty().distinctBy { it.userId }
            if (!loading && error == null && board != null && rows.isEmpty()) Text("暂无排行。")
            FeatheredLazyColumn(Modifier.fillMaxWidth().heightIn(max = 400.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(rows, key = { it.userId }) { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("#" + row.rank, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(row.nickname?.ifBlank { row.username } ?: row.username, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("@" + row.username + (row.badge?.takeIf { it.isNotBlank() }?.let { " · " + it } ?: ""),
                                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        }
                        Text("Lv." + row.progress.level + " · " + row.progress.displayXp,
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupLevelSummary(progress: GroupLevelProgress) {
    val fraction = progress.fraction
    if (fraction != null) {
        GlassProgress(progress = fraction)
        Text("本级 " + progress.inLevel + " / " + progress.need + " XP · 还差 " + progress.remaining + " XP",
            style = MaterialTheme.typography.bodySmall)
    } else {
        Text("已达最高级 · 累计 " + progress.displayXp, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun GroupCheckinSettingsSheet(
    roomId: String,
    canManage: Boolean,
    onDismiss: () -> Unit,
    onSaved: () -> Unit = {},
    vm: GroupLevelViewModel = hiltViewModel(),
) {
    val session = vm.session.collectAsState().value
    val scope = rememberCoroutineScope()
    val latestRoom by rememberUpdatedState(roomId)
    val latestCanManage by rememberUpdatedState(canManage)
    val latestSaved by rememberUpdatedState(onSaved)
    var server by remember(roomId, session) { mutableStateOf<GroupCheckinSettings?>(null) }
    var text by remember(roomId, session) { mutableStateOf("") }
    var slots by remember(roomId, session) { mutableStateOf<List<GroupCheckinSlot>>(emptyList()) }
    var error by remember(roomId, session) { mutableStateOf<String?>(null) }
    var saving by remember(roomId, session) { mutableStateOf(false) }
    var loaded by remember(roomId, session) { mutableStateOf(false) }
    var refresh by remember(roomId, session) { mutableIntStateOf(0) }
    var saved by remember(roomId, session) { mutableStateOf(false) }

    LaunchedEffect(roomId, session, refresh, canManage) {
        if (!canManage) {
            server = null
            text = ""
            slots = emptyList()
            return@LaunchedEffect
        }
        loaded = false
        error = null
        try {
            val current = vm.settings(roomId, session)
            server = current
            text = current.text
            slots = current.slots
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "未能读取签到规则。"
        } finally {
            loaded = true
        }
    }

    fun updateSlot(index: Int, slot: GroupCheckinSlot) {
        slots = slots.mapIndexed { row, item -> if (row == index) slot else item }
        saved = false
        error = null
    }

    fun save() {
        if (!canManage || saving || server == null) return
        val payload = try {
            GroupCheckinRules.payload(text, slots)
        } catch (e: IllegalArgumentException) {
            error = e.message
            return
        }
        saving = true
        error = null
        saved = false
        scope.launch {
            try {
                val result = vm.save(roomId, session, payload)
                if (latestRoom != roomId || session != vm.session.value || !latestCanManage) return@launch
                server = result
                text = result.text
                slots = result.slots
                saved = true
                latestSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (latestRoom == roomId && session == vm.session.value) error = e.message ?: "保存失败。"
            } finally {
                saving = false
            }
        }
    }

    GlassBottomSheet(onDismissRequest = { if (!saving) onDismiss() }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("群签到规则", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(enabled = !saving, onClick = onDismiss) { Text("关闭") }
            }
            if (!canManage) {
                Text("只有群主、群管理员或站内管理员可以修改。", Modifier.padding(bottom = 20.dp))
            } else {
                if (!loaded || saving) GlassProgress()
                if (error != null && server == null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { refresh++ }) { Text("重试") }
                }
                server?.let { rule ->
                    Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).featheredVerticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("成员在群内发送签到语即可打卡。所有时段按北京时间。")
                        Text("平台固定：每天最多 " + rule.times + " 次，每次 " + rule.exp + " XP，每日最多获得 " + rule.expCap + " XP。",
                            style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(text, { text = it; saved = false; error = null },
                            label = { Text("签到语（1–32 字）") }, modifier = Modifier.fillMaxWidth(),
                            singleLine = true, enabled = !saving)
                        Text(if (slots.isEmpty()) "未设置时段：全天均可打卡。"
                            else "每个时段每天限一次；支持跨午夜，重叠时按列表中首个时段。")
                        slots.forEachIndexed { index, slot ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("时段 " + (index + 1), Modifier.weight(1f))
                                TextButton(enabled = !saving, onClick = {
                                    slots = slots.filterIndexed { row, _ -> row != index }
                                    saved = false
                                    error = null
                                }) { Text("移除") }
                            }
                            OutlinedTextField(slot.name, { updateSlot(index, slot.copy(name = it)) },
                                label = { Text("时段名称") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(slot.start, { updateSlot(index, slot.copy(start = it.take(5))) },
                                    label = { Text("开始 HH:mm") }, modifier = Modifier.weight(1f), singleLine = true, enabled = !saving)
                                OutlinedTextField(slot.end, { updateSlot(index, slot.copy(end = it.take(5))) },
                                    label = { Text("结束 HH:mm") }, modifier = Modifier.weight(1f), singleLine = true, enabled = !saving)
                            }
                        }
                        TextButton(enabled = !saving && slots.size < 5, onClick = {
                            slots = slots + GroupCheckinSlot("", "09:00", "12:00")
                            saved = false
                            error = null
                        }) { Text("添加时段") }
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (saved) Text("已保存群签到规则。", color = MaterialTheme.colorScheme.primary)
                    Button(enabled = !saving && loaded, modifier = Modifier.padding(bottom = 14.dp), onClick = { save() }) {
                        Text(if (saving) "正在保存…" else "保存规则")
                    }
                }
            }
        }
    }
}
