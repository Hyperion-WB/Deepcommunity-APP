package top.deepcommunity.app.ui.blessings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.ui.toolbox.*
import java.time.Instant
import java.time.temporal.ChronoUnit

@Composable
internal fun BlessingAdminScreen(onBack: () -> Unit, vm: BlessingViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsState()
    var editing by remember { mutableStateOf<BlessingEvent?>(null) }
    var formOpen by rememberSaveable { mutableStateOf(false) }
    var boardId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.events(admin = true) }
    LaunchedEffect(ui.eventSaved) { if (ui.eventSaved > 0) formOpen = false }
    ToolboxPageScaffold("限时祝福管理", "仅超级管理员", onBack, onRefreshClick = {
        if (boardId == null) vm.events(admin = true) else vm.board(boardId.orEmpty(), admin = true)
    }) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 760.dp).fillMaxSize().padding(14.dp)) {
                if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                ui.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                if (formOpen) {
                    BlessingEditor(editing, !ui.busy, onCancel = { formOpen = false }) { vm.save(editing, it) }
                } else if (boardId != null) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("留言审核", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        GlyphTextButton(onClick = { boardId = null; vm.events(admin = true) }, enabled = !ui.busy) { Text("返回活动") }
                    }
                    FeatheredLazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(ui.wishes.takeIf { ui.event?.id == boardId }.orEmpty(), key = { it.id }) { wish ->
                            GlassSettingsSurface {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(wish.author, style = MaterialTheme.typography.titleSmall)
                                        Text(wish.content)
                                        Text(if (wish.hidden) "已隐藏" else "公开显示", style = MaterialTheme.typography.labelSmall)
                                    }
                                    GlyphTextButton(onClick = { vm.moderate(boardId.orEmpty(), wish) }, enabled = !ui.busy) {
                                        Text(if (wish.hidden) "恢复" else "隐藏")
                                    }
                                }
                            }
                        }
                        if (ui.before != null) item { GlyphTextButton(onClick = { vm.board(boardId.orEmpty(), more = true, admin = true) }, enabled = !ui.busy) { Text("更多留言") } }
                    }
                } else {
                    GlyphButton(onClick = { editing = null; formOpen = true }, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) { Text("新建祝福横幅") }
                    FeatheredLazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
                        items(ui.events, key = { it.id }) { event ->
                            GlassSettingsSurface {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(event.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${blessingThemes[event.style] ?: event.style} · " + when {
                                        event.active -> "进行中"; event.closedAt != null -> "已归档"; event.enabled -> "已计划/已结束"; else -> "草稿"
                                    })
                                    Text("${blessingDate(event.startsAt)} 至 ${blessingDate(event.endsAt)}", style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        GlyphTextButton(onClick = { editing = event; formOpen = true }, enabled = !ui.busy && event.closedAt == null) { Text("编辑") }
                                        GlyphTextButton(onClick = { boardId = event.id; vm.board(event.id, admin = true) }, enabled = !ui.busy) { Text("留言") }
                                    }
                                }
                            }
                        }
                        if (ui.moreEvents) item { GlyphTextButton(onClick = { vm.events(admin = true, more = true) }, enabled = !ui.busy) { Text("更多活动") } }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlessingEditor(event: BlessingEvent?, enabled: Boolean, onCancel: () -> Unit, save: (BlessingEventInput) -> Unit) {
    val now = remember { Instant.now().truncatedTo(ChronoUnit.MINUTES) }
    var title by rememberSaveable(event?.id) { mutableStateOf(event?.title.orEmpty()) }
    var subtitle by rememberSaveable(event?.id) { mutableStateOf(event?.subtitle.orEmpty()) }
    var style by rememberSaveable(event?.id) { mutableStateOf(event?.style ?: "festive") }
    var start by rememberSaveable(event?.id) { mutableStateOf(blessingDate(event?.startsAt ?: now.toString())) }
    var end by rememberSaveable(event?.id) { mutableStateOf(blessingDate(event?.endsAt ?: now.plus(1, ChronoUnit.DAYS).toString())) }
    var published by rememberSaveable(event?.id) { mutableStateOf(event?.enabled ?: false) }
    var allow by rememberSaveable(event?.id) { mutableStateOf(event?.allowWishes ?: true) }
    var danmu by rememberSaveable(event?.id) { mutableStateOf(event?.showDanmu ?: true) }
    var speed by rememberSaveable(event?.id) { mutableStateOf(event?.speed ?: "normal") }
    var quick by rememberSaveable(event?.id) { mutableStateOf(event?.quickWishes?.joinToString("\n").orEmpty()) }
    var confirming by remember { mutableStateOf(false) }
    val periodOk = blessingPeriod(start, end)
    val choices = quickBlessings(quick)
    val isValid = enabled && title.isNotBlank() && periodOk && choices.all { it.length <= 100 }
    FeatheredLazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 20.dp)) {
        item {
            BlessingBannerContent(BlessingEvent("preview", title.ifBlank { "祝福预览" }, subtitle, style,
                blessingDateInput(start).orEmpty(), blessingDateInput(end).orEmpty(), allowWishes = allow, showDanmu = danmu,
                speed = speed, revision = 1, quickWishes = choices), emptyList(), true, {}, {}, {}, {}, preview = true)
        }
        item { OutlinedTextField(title, { title = it.take(48) }, label = { Text("标题（必填）") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
        item { OutlinedTextField(subtitle, { subtitle = it.take(140) }, label = { Text("副标题") }, modifier = Modifier.fillMaxWidth()) }
        item {
            Text("主题")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(blessingThemes.entries.toList(), key = { it.key }) { (key, name) ->
                    GlassChoicePill(style == key, style == key, { style = key }, compact = true) { Text(name) }
                }
            }
        }
        item {
            OutlinedTextField(start, { start = it.take(16) }, label = { Text("开始 · 北京时间") },
                supportingText = { Text("格式 yyyy-MM-dd HH:mm") }, singleLine = true,
                enabled = event?.publishedAt == null, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(end, { end = it.take(16) }, label = { Text("结束 · 北京时间") },
                supportingText = { Text("显示时长 1 分钟至 60 天") }, isError = !periodOk,
                singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        item {
            listOf(Triple("启用横幅", published, { v: Boolean -> published = v }),
                Triple("允许祝福", allow, { v: Boolean -> allow = v }),
                Triple("动态弹幕", danmu, { v: Boolean -> danmu = v })).forEach { (label, checked, change) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f)); Switch(checked, change)
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("slow" to "慢速", "normal" to "正常", "fast" to "快速")) { (key, label) ->
                    GlassChoicePill(speed == key, speed == key, { speed = key }, compact = true) { Text(label) }
                }
            }
        }
        item {
            OutlinedTextField(quick, { quick = it.take(2020) }, label = { Text("预设祝福") }, modifier = Modifier.fillMaxWidth(),
                supportingText = { Text("每条最多100字，换行或分号隔开，最多20条（${choices.size}/20）") }, minLines = 3)
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlyphTextButton(onClick = onCancel, enabled = enabled) { Text("取消") }
                GlyphButton(onClick = { confirming = true }, enabled = isValid, modifier = Modifier.weight(1f)) { Text("保存横幅") }
            }
        }
    }
    if (confirming) GlassAlertDialog(onDismissRequest = { confirming = false }, title = { Text("保存活动设置？") },
        text = { Text(if (published) "横幅将在设定时间向全站展示。" else "横幅将以停用状态保存。已发布活动可能归档。") },
        confirmButton = { GlyphTextButton(onClick = {
            confirming = false
            val a = blessingDateInput(start) ?: return@GlyphTextButton
            val b = blessingDateInput(end) ?: return@GlyphTextButton
            // Preserve exact start seconds of an already published event.
            save(BlessingEventInput(title.trim(), subtitle.trim(), style, if (event?.publishedAt != null) event.startsAt else a, b,
                published, allow, danmu, speed, choices, event?.revision))
        }, enabled = isValid) { Text("确认保存") } },
        dismissButton = { GlyphTextButton(onClick = { confirming = false }) { Text("取消") } })
}
