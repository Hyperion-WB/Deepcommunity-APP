package top.deepcommunity.app.ui.profile

import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon

import top.deepcommunity.app.core.designsystem.component.GlyphIconButton as IconButton

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.decode.SvgDecoder
import top.deepcommunity.app.core.designsystem.component.DeepConfirmDialog
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.GlyphOutlinedButton as OutlinedButton
import top.deepcommunity.app.core.designsystem.component.LiquidDialog
import top.deepcommunity.app.core.designsystem.component.LiquidDialogButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import java.text.NumberFormat
import kotlinx.coroutines.launch

private fun coinText(value: Long): String = NumberFormat.getIntegerInstance(java.util.Locale.CHINA).format(value)
private fun tierText(tier: String): String = when(tier) {
    "standard" -> "经典"; "entry" -> "精工"; "rare" -> "稀有"; "elite" -> "高级"
    "legend" -> "典藏"; "mythic" -> "至尊"; "seasonal" -> "节日限定"; else -> "收藏"
}

@Composable
internal fun IdentityCardBackground(
    code: String, modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val request = remember(code, context) {
        ImageRequest.Builder(context).data(identityArtPath(code))
            .decoderFactory(SvgDecoder.Factory())
            .crossfade(false).build()
    }
    Box(modifier.background(Color(0xFF172439))) {
        AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize())
    }
}

@Composable
internal fun IdentityPreview(item: IdentityItemDto, profile: IdentityProfileDto, fields: List<String>) {
    val shape = RoundedCornerShape(18.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(shape)
        .background(Color(0xff101e30))) {
        IdentityCardBackground(item.code, Modifier.matchParentSize())
        // Separate the credentials from decorative art; tiny visual share snapshots remain legible.
        Box(Modifier.fillMaxHeight().fillMaxWidth(.75f).background(
            Brush.horizontalGradient(listOf(Color(0x33101828), Color.Transparent))))
        val compact = maxWidth < 330.dp
        val pad = if (compact) 12.dp else 17.dp
        val headerSize = if (compact) 17.sp else 20.sp
        val smallSize = if (compact) 10.sp else 12.sp
        val rows = buildList {
            if ("level" in fields) profile.level?.let { add("社区等级 · Lv.$it") }
            if ("joined" in fields) profile.joinedOn?.takeIf { it.isNotBlank() }?.let { add("入站 · $it") }
            if ("title" in fields) profile.title?.takeIf { it.isNotBlank() }?.let { add("称号 · $it") }
            if ("medal" in fields) profile.medal?.name?.takeIf { it.isNotBlank() }?.let { add("勋章 · $it") }
            if ("frame" in fields && !profile.frameCode.isNullOrBlank()) add("已佩戴头像框")
        }
        Column(Modifier.fillMaxHeight().fillMaxWidth(.71f).padding(pad),
            verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if ("avatar" in fields) UserAvatar(profile.avatarUrl, profile.name, size = if (compact) 34.dp else 42.dp,
                    frameCode = profile.frameCode.takeIf { "frame" in fields })
                Column(Modifier.weight(1f)) {
                    Text(profile.name.ifBlank { "社区用户" }, color = Color.White, fontWeight = FontWeight.SemiBold,
                        fontSize = headerSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if ("username" in fields && !profile.username.isNullOrBlank())
                        Text("@"+profile.username, color = Color(0xffd8e5ee), fontSize = smallSize,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                rows.forEach { row -> Text(row, color = Color(0xffe9eef4), fontSize = smallSize,
                    maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Text("DEEP COMMUNITY · " + tierText(item.tier), color = Color(0xffebd3a3),
                    fontSize = if (compact) 8.sp else 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
private data class IdentityConfirmation(val title: String, val description: String, val label: String, val action: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IdentityCardStudioDialog(
    state: IdentityStudioState, viewModel: IdentityCardStudioViewModel,
    onOpenDraft: ((String) -> Unit)? = null,
) {
    var category by remember { mutableStateOf("all") }
    var confirmation by remember { mutableStateOf<IdentityConfirmation?>(null) }
    var groupPicker by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val scrollScope = rememberCoroutineScope()
    val data = state.data
    val item = state.selectedItem
    val visibleItems = remember(data?.items, category) {
        data?.items.orEmpty().filter {
            when (category) {
                "owned" -> it.owned || it.category == "standard"
                "paid" -> it.category == "paid"
                "festival" -> it.category == "festival"
                else -> true
            }
        }
    }
    Dialog(onDismissRequest = viewModel::close,
        properties = DialogProperties(usePlatformDefaultWidth = false,
            dismissOnBackPress = !state.busy, dismissOnClickOutside = false)) {
        Surface(Modifier.fillMaxSize().systemBarsPadding().imePadding(), color = colors.background) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = viewModel::close, enabled = !state.busy) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回个人主页")
                    }
                    Column(Modifier.weight(1f)) {
                        Text("社区身份卡", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("背景收藏 · 展示内容 · 身份分享", fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                    if (data != null) Text(coinText(data.coins) + " 金币", color = colors.primary,
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                LazyColumn(state = listState, contentPadding = PaddingValues(16.dp, 10.dp, 16.dp, 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (state.message != null) item("message") {
                        Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(state.message, color = colors.onSurfaceVariant, fontSize = 13.sp)
                                val draftId = state.recentDraftId
                                if (draftId != null && onOpenDraft != null) TextButton(enabled = !state.busy,
                                    onClick = { viewModel.close(); onOpenDraft(draftId) }) { Text("打开草稿") }
                            }
                        }
                    }
                    if (data == null || item == null) {
                        item("loading") {
                            Column(Modifier.fillMaxWidth().heightIn(min = 200.dp), verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                if (state.busy) CircularProgressIndicator(Modifier.size(28.dp))
                                Text(if (state.busy) "正在读取身份卡收藏…" else "身份卡暂不可读取",
                                    Modifier.padding(12.dp), color = colors.onSurfaceVariant)
                                if (!state.busy) Button(onClick = viewModel::refresh) { Text("重试") }
                            }
                        }
                    } else {
                        item("preview") {
                            IdentityPreview(item, data.profile, state.fields)
                        }
                        item("details") {
                            GlassBox(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(), elevation = 0.dp) {
                                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(item.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                            Text(tierText(item.tier) + if (data.backgroundCode == item.code) " · 正在使用" else "",
                                                fontSize = 12.sp, color = colors.onSurfaceVariant)
                                        }
                                        Text(when {
                                            item.category == "festival" -> if (item.eligible) "节日免费使用" else "尚未开放"
                                            item.owned || item.category == "standard" -> "已拥有"
                                            else -> coinText(item.price) + " 金币"
                                        }, color = colors.primary, fontSize = 12.sp)
                                    }
                                    if (item.requirement.isNotBlank()) Text(item.requirement, fontSize = 12.sp, color = colors.onSurfaceVariant)
                                    if (item.category == "festival" && item.windowStart != null && item.windowEnd != null)
                                        Text("免费佩戴期：${item.windowStart.take(10)} 至 ${item.windowEnd.take(10)}",
                                            fontSize = 12.sp, color = colors.onSurfaceVariant)
                                    if (item.category == "paid" && !item.owned) {
                                        Button(enabled = state.fresh && !state.busy && mayBuyIdentity(item, data.coins),
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = {
                                                confirmation = IdentityConfirmation("购买并使用「${item.name}」",
                                                    "将消耗 ${coinText(item.price)} 菜园金币，购买后永久拥有。",
                                                    "确认购买") { viewModel.save(true) }
                                            }) {
                                            Text(when {
                                                !item.eligible -> "尚未满足购买条件"
                                                data.coins < item.price -> "金币不足"
                                                else -> "购买并使用 · ${coinText(item.price)} 金币"
                                            })
                                        }
                                    } else {
                                        val dirty = item.code != data.backgroundCode || normalizedIdentityFields(data.fields) != state.fields
                                        Button(enabled = state.fresh && !state.busy && dirty && mayEquipIdentity(item),
                                            modifier = Modifier.fillMaxWidth(), onClick = { viewModel.save(false) }) {
                                            Text(if (item.category == "festival" && !item.eligible) "节日尚未开放" else if (!dirty) "已保存" else "保存并使用")
                                        }
                                    }
                                    if (!state.fresh && !state.busy) OutlinedButton(onClick = viewModel::refresh, modifier = Modifier.fillMaxWidth()) { Text("刷新价格及资格") }
                                }
                            }
                        }
                        item("fields") {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("选择展示内容", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text("只分享昵称和你选中的资料。不包含邮箱、IP 或生日。", fontSize = 12.sp, color = colors.onSurfaceVariant)
                                identityFields.entries.toList().chunked(2).forEach { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row.forEach { (field, name) ->
                                            FilterChip(modifier = Modifier.weight(1f), enabled = state.fresh && !state.busy,
                                                selected = field in state.fields, onClick = { viewModel.toggleField(field) },
                                                label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        item("share") {
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("分享身份卡", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text("先保存选中的背景，再选择分享对象；不会自动发送或发布。",
                                    fontSize = 12.sp, color = colors.onSurfaceVariant)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton({ groupPicker = true; viewModel.loadGroups() }, Modifier.weight(1f),
                                        enabled = state.canShare && !state.groupsLoading) { Text("分享到群聊", maxLines = 1) }
                                    OutlinedButton({
                                        confirmation = IdentityConfirmation("生成帖子草稿",
                                            "只创建你自己的独立帖子草稿，不会自动发布；发布后选中的资料可公开查看。",
                                            "生成草稿") { viewModel.share("post") }
                                    }, Modifier.weight(1f), enabled = state.canShare) { Text("生成草稿", maxLines = 1) }
                                }
                                TextButton({ showHistory = !showHistory; if (showHistory) viewModel.loadHistory() }) {
                                    Text(if (showHistory) "收起分享记录" else "查看与撤回分享记录")
                                }
                            }
                        }
                        if (showHistory) {
                            item("history-head") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("分享记录", Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    TextButton(onClick = viewModel::loadHistory, enabled = !state.historyLoading) { Text("刷新") }
                                }
                                if (state.historyLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                                else if (state.history.isNullOrEmpty()) Text("暂无可撤回的身份卡分享", fontSize = 12.sp)
                            }
                            items(state.history.orEmpty(), key = { "history-${it.id}" }) { record ->
                                val target = if (record.scope == "group") "群聊身份卡" else "帖子身份卡"
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(target, fontWeight = FontWeight.Medium)
                                        Text(record.createdAt.take(19).replace('T',' '), fontSize = 12.sp, color = colors.onSurfaceVariant)
                                    }
                                    if (record.revokedAt == null) TextButton(enabled = !state.busy, onClick = {
                                        confirmation = IdentityConfirmation("撤回身份卡", "原消息或帖子会保留，但其他人将无法继续查看卡片内容。",
                                            "确认撤回") { viewModel.revoke(record.id) }
                                    }) { Text("撤回", color = colors.error) }
                                }
                            }
                        }
                        item("gallery-filter") {
                            Column {
                                Text("背景展览", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    listOf("all" to "全部", "owned" to "已收藏", "paid" to "金币典藏", "festival" to "节日限定").forEach { (code,label) ->
                                        FilterChip(selected = category == code, onClick = { category = code }, label = { Text(label) })
                                    }
                                }
                            }
                        }
                        if (visibleItems.isEmpty()) item("empty-gallery") { Text("此分类暂无背景", color = colors.onSurfaceVariant) }
                        items(visibleItems.chunked(2), key = { row -> "gallery-"+row.first().code }) { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { card ->
                                    val selected = card.code == state.selected
                                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                        .background(colors.surfaceVariant.copy(alpha = .45f))
                                        .border(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant,
                                            RoundedCornerShape(14.dp))
                                        .clickable(enabled = !state.busy) { viewModel.select(card.code); scrollScope.launch { listState.animateScrollToItem(0) } }.padding(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IdentityCardBackground(card.code, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(9.dp)))
                                        Text(card.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(when {
                                            card.code == data.backgroundCode -> "使用中"
                                            card.category == "festival" -> if (card.eligible) "免费限时" else "限时未开放"
                                            card.owned || card.category == "standard" -> "已收藏"
                                            else -> coinText(card.price) + " 金币"
                                        }, fontSize = 11.sp, color = if (selected) colors.primary else colors.onSurfaceVariant,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
    if (groupPicker) {
        LiquidDialog(onDismissRequest = { groupPicker = false }) {
            Text("选择已加入的群聊", style = MaterialTheme.typography.titleLarge)
            val groups = state.groups
            if (state.groupsLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (groups.isNullOrEmpty()) Text("暂无已加入的群聊，或本次读取失败。")
            else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                items(groups, key = { it.id }) { group ->
                    TextButton(onClick = {
                        groupPicker = false
                        confirmation = IdentityConfirmation("发送至「${group.name}」",
                            "仅群内成员可查看选中的资料。之后可从分享记录撤回卡片内容。",
                            "确认发送") { viewModel.share("group", group.id) }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(group.name, Modifier.fillMaxWidth(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            LiquidDialogButton("取消", true, { groupPicker = false })
        }
    }
    confirmation?.let { confirm ->
        DeepConfirmDialog(onDismissRequest = { confirmation = null },
            title = confirm.title, message = confirm.description, confirmText = confirm.label,
            dismissText = "取消", isDanger = false,
            onConfirm = { confirmation = null; confirm.action() })
    }
}
