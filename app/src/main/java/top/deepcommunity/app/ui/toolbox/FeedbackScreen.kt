package top.deepcommunity.app.ui.toolbox

import androidx.compose.foundation.interaction.MutableInteractionSource
import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
import top.deepcommunity.app.core.designsystem.component.MicroIcon
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import android.widget.Toast
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import top.deepcommunity.app.core.designsystem.component.GlassChassis
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.dockSource
import top.deepcommunity.app.core.designsystem.component.rememberDockBackdrop
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton as MaterialTextButton
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.common.clickWithFeedback
import top.deepcommunity.app.core.designsystem.component.ControlFaceStyle
import top.deepcommunity.app.core.designsystem.component.controlFaceFeedback
import top.deepcommunity.app.core.designsystem.component.controlMotionAllowed
import top.deepcommunity.app.core.designsystem.component.rememberControlPressure
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.FeedbackCommentDto
import top.deepcommunity.app.data.model.FeedbackItemDto

private fun feedbackStatusLabel(status: String): String = when (status) {
    "open" -> "待排查"
    "investigating" -> "排查中"
    "fixed" -> "已修复"
    "wontfix" -> "暂不修复"
    "pending" -> "待评估"
    "under_consideration" -> "评估中"
    "accepted" -> "已采纳"
    "completed" -> "已上线"
    "cancelled" -> "已取消"
    else -> status
}

/** The two form actions become disabled together on submission and return to
 * enabled after a validation error. Keep the Material interaction source and
 * press state stable across those transitions, not conditionally remembered
 * by enabled status. Text-only actions do not need an animated glyph scope. */
@Composable
private fun FeedbackCreateAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val motion = controlMotionAllowed()
    val pressure = rememberControlPressure(source, motionAllowed = motion)
    val haptic = LocalHapticFeedback.current
    MaterialTextButton(
        onClick = { haptic.clickWithFeedback(onClick) },
        modifier = Modifier.widthIn(min = 96.dp).heightIn(min = 48.dp)
            .controlFaceFeedback(pressure, ControlFaceStyle.Text, motion),
        enabled = enabled,
        shape = DeepCorners.Control,
        interactionSource = source
    ) { Text(label) }
}

/**
 * 原生反馈与建议（谏言堂）页面
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackScreen(
    onBackClick: () -> Unit,
    viewModel: ToolboxViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val repo = viewModel.communityRepo

    val tabs = listOf("all" to "全部", "feature" to "功能建议", "bug" to "Bug 反馈")
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var sortBy by rememberSaveable { mutableStateOf("hot") }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    val feedbackListState = rememberLazyListState()
    // A successful POST is an authoritative receipt, even if the follow-up GET
    // is briefly stale or fails. Retain it only for that refresh.
    var createdReceipt by remember { mutableStateOf<FeedbackItemDto?>(null) }
    var discussion by rememberSaveable { mutableStateOf<String?>(null) }
    val activeItem = remember(discussion) {
        discussion?.let { encoded ->
            runCatching { kotlinx.serialization.json.Json.decodeFromString(FeedbackItemDto.serializer(), encoded) }.getOrNull()
        }
    }
    val votes = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    val confirmed = remember { androidx.compose.runtime.mutableStateMapOf<String, top.deepcommunity.app.data.model.FeedbackUpvoteResponse>() }
    var itemsList by remember(selectedTab, sortBy) { mutableStateOf<List<FeedbackItemDto>>(emptyList()) }
    var page by remember(selectedTab, sortBy) { mutableIntStateOf(1) }
    var retry by remember { mutableIntStateOf(0) }
    var more by remember(selectedTab, sortBy) { mutableStateOf(false) }
    var isLoading by remember(selectedTab, sortBy) { mutableStateOf(true) }
    var error by remember(selectedTab, sortBy) { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedTab, sortBy, page, retry) {
        isLoading = true
        error = null
        val type = tabs[selectedTab].first.takeIf { it != "all" }
        repo.getFeedbacks(type, sortBy, page).collect { res ->
            val receipt = createdReceipt?.takeIf {
                page == 1 && sortBy == "latest" && (type == null || it.feedbackType == type)
            }
            when (res) {
                is Resource.Success -> {
                    val previous = if (page == 1) emptyList() else itemsList
                    val refreshed = (previous + res.data).distinctBy { it.id }
                    more = res.data.size == 30 && refreshed.size > previous.size
                    itemsList = if (receipt != null && refreshed.none { it.id == receipt.id }) {
                        listOf(receipt) + refreshed
                    } else refreshed
                }
                is Resource.Error -> {
                    error = res.message
                    if (receipt != null) itemsList = listOf(receipt) + itemsList.filterNot { it.id == receipt.id }
                }
                else -> Unit
            }
            if (res !is Resource.Loading) {
                isLoading = false
                if (receipt != null) {
                    // Stable lazy keys normally keep the old first visible card
                    // in view when inserting another card above it. Explicitly
                    // reveal this one on the next remeasure, including a short
                    // landscape viewport where it would not even be composed.
                    val index = itemsList.indexOfFirst { it.id == receipt.id }
                    if (index >= 0) feedbackListState.requestScrollToItem(index)
                    createdReceipt = null
                }
            }
        }
    }

    ToolboxPageScaffold(
        title = "反馈与建议",
        subtitle = "谏言堂 · 社区共建渠道",
        onBackClick = onBackClick,
        onRefreshClick = { page = 1; retry++ },
        trailingAction = {
            GlassIconButton(liveGlass = true, onClick = { showCreateDialog = true }) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "提交反馈",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            ToolboxSegmentedTabs(
                tabs = tabs.map { it.second },
                selectedIndex = selectedTab,
                onSelect = { if (selectedTab != it) { createdReceipt = null; selectedTab = it } }
            )
            Spacer(modifier = Modifier.height(8.dp))

            ToolboxSegmentedTabs(
                tabs = listOf("最热支持", "最新发布"),
                selectedIndex = if (sortBy == "hot") 0 else 1,
                onSelect = {
                    val next = if (it == 0) "hot" else "latest"
                    if (sortBy != next) { createdReceipt = null; sortBy = next }
                }
            )
            Spacer(modifier = Modifier.height(6.dp))

            if (itemsList.isEmpty() && isLoading) {
                ToolboxLoadingBox()
            } else if (itemsList.isEmpty() && error != null) {
                FeedbackPageAction(false, error, false) { retry++ }
            } else if (itemsList.isEmpty()) {
                ToolboxEmptyBox("暂无反馈记录，点击右上角 + 提交第一条建议吧")
            } else {
                FeatheredLazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("feedback-list"),
                    state = feedbackListState,
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(itemsList, key = { it.id }) { fb ->
                        val vote = confirmed[fb.id]
                        val item = if (vote == null) fb else fb.copy(
                            hasUpvoted = vote.hasUpvoted, upvotesCount = vote.upvotesCount
                        )
                        FeedbackCard(
                            item = item,
                            onClick = {
                                discussion = kotlinx.serialization.json.Json.encodeToString(FeedbackItemDto.serializer(), item)
                            },
                            onUpvoteClick = voteClick@{
                                if (votes.put(fb.id, true) != null) return@voteClick
                                ThemeManager.hapticIfEnabled(haptic)
                                scope.launch {
                                    try {
                                        repo.upvoteFeedback(fb.id).collect { res ->
                                            when (res) {
                                                is Resource.Success -> confirmed[fb.id] = res.data
                                                is Resource.Error -> Handler(Looper.getMainLooper()).post { Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show() }
                                                else -> Unit
                                            }
                                        }
                                    } finally {
                                        votes.remove(fb.id)
                                    }
                                }
                            }
                        )
                    }
                    item {
                        FeedbackPageAction(isLoading, error, more) {
                            if (!isLoading) { if (error != null) retry++ else page++ }
                            isLoading = true
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var fbType by rememberSaveable { mutableStateOf("feature") }
        var title by rememberSaveable { mutableStateOf("") }
        var content by rememberSaveable { mutableStateOf("") }
        var submitting by remember { mutableStateOf(false) }
        var submitError by remember { mutableStateOf<String?>(null) }

        GlassAlertDialog(
            onDismissRequest = { if (!submitting) showCreateDialog = false },

            title = { Text("提交反馈或建议", fontWeight = FontWeight.Bold) },
            text = {
                // GlassAlertDialog already owns the bounded scrolling text region.
                // A second verticalScroll here receives infinite maxHeight and
                // throws at first measure, before the form can even be drawn.
                Column(Modifier.testTag("feedback-create-form"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToolboxSegmentedTabs(
                        tabs = listOf("功能建议", "Bug 反馈"),
                        selectedIndex = if (fbType == "feature") 0 else 1,
                        onSelect = { if (!submitting) fbType = if (it == 0) "feature" else "bug" }
                    )
                    OutlinedTextField(
                        value = title, enabled = !submitting,
                        onValueChange = { title = it },
                        label = { Text("标题（至少 2 个字）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("feedback-create-title")
                    )
                    OutlinedTextField(
                        value = content, enabled = !submitting,
                        onValueChange = { content = it },
                        label = { Text("详细描述（至少 5 个字）") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("feedback-create-content")
                    )
                    submitError?.let { message ->
                        Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                FeedbackCreateAction(
                    label = if (submitting) "提交中…" else "提交",
                    enabled = !submitting && title.trim().length >= 2 && content.trim().length >= 5,
                    onClick = submit@{
                        val submittedTitle = title.trim()
                        val submittedContent = content.trim()
                        if (submitting || submittedTitle.length < 2 || submittedContent.length < 5) return@submit
                        val submittedType = fbType
                        // Lock synchronously, not after the coroutine is scheduled.
                        submitting = true
                        submitError = null
                        scope.launch {
                            try {
                                repo.createFeedback(submittedType, submittedTitle, submittedContent).collect { res ->
                                    when (res) {
                                        is Resource.Success -> {
                                            showCreateDialog = false
                                            // The newly created feedback may not be in the
                                            // current filter or first page of the hot sort.
                                            if (selectedTab != 0 && tabs[selectedTab].first != res.data.feedbackType) {
                                                selectedTab = tabs.indexOfFirst { it.first == res.data.feedbackType }.coerceAtLeast(0)
                                            }
                                            sortBy = "latest"
                                            createdReceipt = res.data
                                            page = 1
                                            retry++
                                            // A native toast is posted on the main looper,
                                            // preserving the tiny landscape list viewport.
                                            Handler(Looper.getMainLooper()).post {
                                                Toast.makeText(context.applicationContext, "感谢你的反馈！已成功提交。", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        is Resource.Error -> submitError = res.message
                                        else -> Unit
                                    }
                                }
                            } finally {
                                submitting = false
                            }
                        }
                    }
                )
            },
            dismissButton = {
                FeedbackCreateAction("取消", enabled = !submitting, onClick = { showCreateDialog = false })
            }
        )
    }

    activeItem?.let { fb ->
        key(fb.id) {
            val discussionScope = rememberCoroutineScope()
            var commentInput by rememberSaveable { mutableStateOf("") }
            var revision by remember { mutableIntStateOf(0) }
            var sendingComment by remember { mutableStateOf(false) }
            var comments by remember { mutableStateOf<List<FeedbackCommentDto>>(emptyList()) }
            var commentPage by remember { mutableIntStateOf(1) }
            var commentRetry by remember { mutableIntStateOf(0) }
            var loading by remember { mutableStateOf(true) }
            var hasMore by remember { mutableStateOf(false) }
            var commentError by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(commentPage, commentRetry) {
                loading = true
                commentError = null
                repo.getFeedbackComments(fb.id, commentPage).collect { res ->
                    when (res) {
                        is Resource.Success -> {
                            val oldSize = comments.size
                            comments = (comments + res.data.items).distinctBy { it.id }
                            hasMore = res.data.hasMore && comments.size > oldSize
                        }
                        is Resource.Error -> commentError = res.message
                        else -> Unit
                    }
                    if (res !is Resource.Loading) loading = false
                }
            }

            GlassBottomSheet(
                onDismissRequest = { discussion = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                val motion = rememberThemeMotionAllowed()
                val scene = if (motion) rememberDockBackdrop() else null
                var composerHeight by remember { mutableIntStateOf(0) }
                var focused by remember { mutableStateOf(false) }
                val clearance = with(LocalDensity.current) { composerHeight.toDp() } + 10.dp
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .heightIn(max = 680.dp)
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    FeatheredLazyColumn(
                        modifier = Modifier.fillMaxWidth().dockSource(scene),
                        contentPadding = PaddingValues(bottom = clearance),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Column {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(fb.title, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    GlassIconButton(onClick = { discussion = null }) {
                                        Icon(Icons.Default.Close, contentDescription = "关闭讨论")
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(fb.content, fontSize = 13.sp, color = DeepTheme.extended.textSecondary)
                                if (!fb.adminReply.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = "站方回复：${fb.adminReply}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("讨论区 · 已加载 ${comments.size} 条", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                        items(comments, key = { it.id }) { c ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DeepTheme.extended.surfaceElevated)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = c.nickname ?: c.username,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DeepTheme.extended.textTertiary
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(text = c.content, fontSize = 13.sp)
                            }
                        }
                        item {
                            if (!loading && commentError == null && comments.isEmpty()) {
                                Text("暂无评论", color = DeepTheme.extended.textTertiary)
                            }
                            FeedbackPageAction(loading, commentError, hasMore) {
                                if (!loading) { if (commentError != null) commentRetry++ else commentPage++ }
                                loading = true
                            }
                        }
                    }

                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .onSizeChanged { composerHeight = it.height }) {
                        GlassChassis(Modifier.matchParentSize(), GlassPlane.Composer, scene, active = focused && motion)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = commentInput,
                                onValueChange = { revision++; commentInput = it },
                                placeholder = { Text("发表你的看法…", fontSize = 13.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            GlassIconButton(
                                enabled = !sendingComment && commentInput.isNotBlank(),
                                onClick = {
                                    if (sendingComment) return@GlassIconButton
                                    val txt = commentInput.trim()
                                    val sentRevision = revision
                                    sendingComment = true
                                    discussionScope.launch {
                                        repo.addFeedbackComment(fb.id, txt).collect { res ->
                                            if (res !is Resource.Loading) sendingComment = false
                                            if (res is Resource.Success) {
                                                if (revision == sentRevision) commentInput = ""
                                                comments = (comments + res.data).distinctBy { it.id }
                                            } else if (res is Resource.Error) {
                                                Handler(Looper.getMainLooper()).post { Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show() }
                                            }
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "发送评论",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackPageAction(loading: Boolean, error: String?, more: Boolean, onClick: () -> Unit) {
    if (!loading && error == null && !more) return
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (loading) GlassWaitingMark(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
        else {
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onClick) { Text(if (error != null) "重试" else "加载更多") }
        }
    }
}

@Composable
private fun FeedbackCard(
    item: FeedbackItemDto,
    onClick: () -> Unit,
    onUpvoteClick: () -> Unit
) {
    GlassBox(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (item.feedbackType == "bug") "Bug" else "建议",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(DeepTheme.extended.surfaceElevated)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = feedbackStatusLabel(item.status),
                            fontSize = 10.sp,
                            color = DeepTheme.extended.textSecondary
                        )
                    }
                }

                val upvoteTouch = remember { MutableInteractionSource() }
                val upvoteInk = rememberMicroIconPress(upvoteTouch)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (item.hasUpvoted) MaterialTheme.colorScheme.primary
                            else DeepTheme.extended.surfaceElevated
                        )
                        .border(0.6.dp, DeepTheme.extended.border, RoundedCornerShape(10.dp))
                        .clickable(interactionSource = upvoteTouch, indication = null, onClick = onUpvoteClick)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MicroIcon(Icons.Outlined.ThumbUp, "支持", Modifier.size(13.dp),
                        if (item.hasUpvoted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        upvoteInk, filled = Icons.Filled.ThumbUp, selected = item.hasUpvoted)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${item.upvotesCount}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.hasUpvoted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = item.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.content,
                fontSize = 12.sp,
                color = DeepTheme.extended.textSecondary,
                maxLines = 3
            )
            if (!item.adminReply.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "站方回复：${item.adminReply}",
                    fontSize = 11.sp,
                    color = Color(0xFF10B981),
                    maxLines = 2
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${item.authorNickname ?: item.authorUsername} · ${item.createdAt.take(10)}",
                fontSize = 11.sp,
                color = DeepTheme.extended.textTertiary
            )
        }
    }
}
