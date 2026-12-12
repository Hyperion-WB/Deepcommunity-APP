package top.deepcommunity.app.ui.toolbox

import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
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
    var selectedTab by remember { mutableIntStateOf(0) }
    var sortBy by remember { mutableStateOf("hot") }
    var itemsList by remember { mutableStateOf<List<FeedbackItemDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var activeFeedback by remember { mutableStateOf<FeedbackItemDto?>(null) }
    var comments by remember { mutableStateOf<List<FeedbackCommentDto>>(emptyList()) }
    var isLoadingComments by remember { mutableStateOf(false) }

    fun loadFeedbacks() {
        scope.launch {
            isLoading = true
            val typeParam = tabs[selectedTab].first.takeIf { it != "all" }
            repo.getFeedbacks(type = typeParam, sortBy = sortBy).collect { res ->
                if (res !is Resource.Loading) isLoading = false
                if (res is Resource.Success) itemsList = res.data
            }
        }
    }

    fun openComments(item: FeedbackItemDto) {
        activeFeedback = item
        scope.launch {
            isLoadingComments = true
            repo.getFeedbackComments(item.id).collect { res ->
                if (res !is Resource.Loading) isLoadingComments = false
                if (res is Resource.Success) comments = res.data
            }
        }
    }

    LaunchedEffect(selectedTab, sortBy) {
        loadFeedbacks()
    }

    ToolboxPageScaffold(
        title = "反馈与建议",
        subtitle = "谏言堂 · 社区共建渠道",
        onBackClick = onBackClick,
        onRefreshClick = { loadFeedbacks() },
        trailingAction = {
            IconButton(onClick = { showCreateDialog = true }) {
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
                onSelect = { selectedTab = it }
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                listOf("hot" to "最热支持", "latest" to "最新发布").forEach { (key, label) ->
                    val active = sortBy == key
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) MaterialTheme.colorScheme.primary else DeepTheme.extended.textTertiary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { sortBy = key }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            if (isLoading) {
                ToolboxLoadingBox()
            } else if (itemsList.isEmpty()) {
                ToolboxEmptyBox("暂无反馈记录，点击右上角 + 提交第一条建议吧")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(itemsList, key = { it.id }) { fb ->
                        FeedbackCard(
                            item = fb,
                            onClick = { openComments(fb) },
                            onUpvoteClick = {
                                ThemeManager.hapticIfEnabled(haptic)
                                scope.launch {
                                    repo.upvoteFeedback(fb.id).collect { res ->
                                        if (res is Resource.Success) {
                                            itemsList = itemsList.map {
                                                if (it.id == fb.id) {
                                                    it.copy(
                                                        hasUpvoted = res.data.hasUpvoted,
                                                        upvotesCount = res.data.upvotesCount
                                                    )
                                                } else it
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var fbType by remember { mutableStateOf("feature") }
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var submitting by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!submitting) showCreateDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("提交反馈或建议", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("feature" to "功能建议", "bug" to "Bug 反馈").forEach { (key, label) ->
                            val selected = fbType == key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primary else DeepTheme.extended.surfaceElevated)
                                    .clickable { fbType = key }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("标题（至少 2 个字）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("详细描述（至少 5 个字）") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !submitting && title.trim().length >= 2 && content.trim().length >= 5,
                    onClick = {
                        scope.launch {
                            submitting = true
                            repo.createFeedback(fbType, title.trim(), content.trim()).collect { res ->
                                if (res !is Resource.Loading) submitting = false
                                when (res) {
                                    is Resource.Success -> {
                                        showCreateDialog = false
                                        Toast.makeText(context, "感谢你的反馈！", Toast.LENGTH_SHORT).show()
                                        loadFeedbacks()
                                    }
                                    is Resource.Error -> Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                    else -> Unit
                                }
                            }
                        }
                    }
                ) {
                    Text(if (submitting) "提交中…" else "提交")
                }
            },
            dismissButton = {
                TextButton(enabled = !submitting, onClick = { showCreateDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    activeFeedback?.let { fb ->
        var commentInput by remember { mutableStateOf("") }
        var sendingComment by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { activeFeedback = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .heightIn(max = 580.dp)
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(fb.title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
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
                Text("讨论区 (${comments.size})", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))

                Box(modifier = Modifier.weight(1f, fill = false)) {
                    if (isLoadingComments) {
                        Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                        }
                    } else if (comments.isEmpty()) {
                        Text("暂无评论", fontSize = 12.sp, color = DeepTheme.extended.textTertiary)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = commentInput,
                        onValueChange = { commentInput = it },
                        placeholder = { Text("发表你的看法…", fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        enabled = !sendingComment && commentInput.isNotBlank(),
                        onClick = {
                            val txt = commentInput.trim()
                            scope.launch {
                                sendingComment = true
                                repo.addFeedbackComment(fb.id, txt).collect { res ->
                                    if (res !is Resource.Loading) sendingComment = false
                                    if (res is Resource.Success) {
                                        commentInput = ""
                                        comments = comments + res.data
                                    } else if (res is Resource.Error) {
                                        Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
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

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (item.hasUpvoted) MaterialTheme.colorScheme.primary
                            else DeepTheme.extended.surfaceElevated
                        )
                        .border(0.6.dp, DeepTheme.extended.border, RoundedCornerShape(10.dp))
                        .clickable(onClick = onUpvoteClick)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (item.hasUpvoted) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        contentDescription = "支持",
                        tint = if (item.hasUpvoted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(13.dp)
                    )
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
