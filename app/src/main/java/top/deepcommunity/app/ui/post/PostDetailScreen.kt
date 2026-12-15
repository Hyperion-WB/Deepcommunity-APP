package top.deepcommunity.app.ui.post

import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.common.keepCommentVisible
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import top.deepcommunity.app.core.designsystem.component.dockSource
import top.deepcommunity.app.core.designsystem.component.rememberDockBackdrop
import top.deepcommunity.app.core.designsystem.component.DockVisibility
import top.deepcommunity.app.core.designsystem.component.DockVisibilityFrame
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.graphics.Color
import top.deepcommunity.app.data.model.OfficialStickerCatalog
import top.deepcommunity.app.data.model.StickerItemDto
import top.deepcommunity.app.data.model.StickerListResponse
import top.deepcommunity.app.data.model.commentImagePath
import top.deepcommunity.app.ui.chat.OfficialStickerGrid
import androidx.compose.material.icons.outlined.FavoriteBorder
import top.deepcommunity.app.ui.post.component.PostSharePosterDialog
import top.deepcommunity.app.ui.post.component.QaBountyCard
import top.deepcommunity.app.ui.post.component.ReportDialog
import top.deepcommunity.app.ui.profile.UserProfileBottomSheet
import top.deepcommunity.app.core.designsystem.component.GlassContextAction
import top.deepcommunity.app.core.designsystem.component.GlassContextMenu
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import coil.request.repeatCount
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.designsystem.component.ImageViewerDialog
import top.deepcommunity.app.core.designsystem.component.ArticleBlockView
import top.deepcommunity.app.core.designsystem.component.ArticleParser
import top.deepcommunity.app.core.designsystem.component.rememberArticleBlocks
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.AccentLike
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.CommentDto
import top.deepcommunity.app.data.model.PollDetailDto
import top.deepcommunity.app.data.model.ReactionSummaryDto

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun PostDetailScreen(
    onBackClick: () -> Unit,
    viewModel: PostDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var writing by rememberSaveable { mutableStateOf(false) }
    val composerMotion = updateTransition(targetState = writing, label = "article-dock-to-editor")
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val receiptFeedback = LocalHapticFeedback.current

    fun minimize() {
        writing = false
        keyboard?.hide()
        focus.clearFocus()
        viewModel.toggleStickerPanel(false)
    }

    BackHandler(enabled = writing) {
        if (uiState.showStickerPanel) viewModel.toggleStickerPanel(false) else minimize()
    }

    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is PostDetailEvent.ShowToast -> launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(event.message)
                }
                PostDetailEvent.CommentSent -> {
                    receiptFeedback.givePulse(Pulse.ToggleOn)
                    // A late receipt must not close a new draft or a different reply.
                    val current = viewModel.uiState.value
                    if (writing && current.commentInput.isEmpty() &&
                        current.replyingToCommentId == null && current.attachedImageUrl == null) minimize()
                }
            }
        }
    }

    val pickerState = rememberSaveableStateHolder()
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.uploadCommentImage(uri)
    }
    // The editor is a sibling, not Scaffold's bottom bar. IME, sticker drawer and
    // multiline growth never change the reading viewport or its trailing padding.
    Box(Modifier.fillMaxSize()) {
        PostDetailPage(uiState, viewModel, snackbar, writing, composerMotion, onBackClick, onWrite = { writing = true })
        ArticleCommentEditor(
            visible = writing,
            composerMotion = composerMotion,
            state = uiState,
            viewModel = viewModel,
            pickerState = pickerState,
            onDismiss = { minimize() },
            onPhoto = {
                if (viewModel.canAddAttachment()) photos.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
        // Validation, upload and submission errors must stay above the keyboard.
        if (writing) SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).statusBarsPadding())
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun PostDetailPage(
    uiState: PostDetailUiState,
    viewModel: PostDetailViewModel,
    snackbarHostState: SnackbarHostState,
    writing: Boolean,
    composerMotion: Transition<Boolean>,
    onBackClick: () -> Unit,
    onWrite: () -> Unit
) {
    val post = uiState.post
    val article = post?.let { rememberArticleBlocks(it.contentMd, it.contentHtml, it.contentType) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var showSharePosterDialog by remember { mutableStateOf(false) }
    var showReportPostDialog by remember { mutableStateOf(false) }
    var reportCommentTarget by remember { mutableStateOf<Pair<String, String>?>(null) } // id to content
    var selectedUserId by remember { mutableStateOf<String?>(null) }
    var selectedUsername by remember { mutableStateOf<String?>(null) }

    val comments = rememberLazyListState()
    val anchor = uiState.commentAnchor
    val anchorRequester = remember(anchor?.targetId) { BringIntoViewRequester() }
    var anchorPlaced by remember(anchor?.targetId, anchor?.rootId) { mutableStateOf(false) }
    var highlightedComment by remember(anchor?.targetId) { mutableStateOf<String?>(null) }
    var positionedAnchor by rememberSaveable(anchor?.targetId) { mutableStateOf<String?>(null) }
    LaunchedEffect(post?.id, article != null, anchor?.targetId, anchor?.rootId, anchor?.locating, writing) {
        val state = anchor ?: return@LaunchedEffect
        val blocks = article ?: return@LaunchedEffect
        if (post == null || state.locating || writing || positionedAnchor == state.targetId) return@LaunchedEffect
        val heading = commentHeadingIndex(blocks.size)
        val rootIndex = uiState.comments.indexOfFirst { it.id == state.rootId }
        if (rootIndex < 0) {
            comments.scrollToItem(heading)
            return@LaunchedEffect
        }
        // The lazy list first mounts the owning thread (including a deep reply).
        // Only then ask the exact row to become visible, not the entire thread.
        highlightedComment = state.targetId
        try {
            comments.scrollToItem(heading + 1 + rootIndex)
            if (withTimeoutOrNull(1800) { snapshotFlow { anchorPlaced }.first { it } } == true) {
                anchorRequester.bringIntoView()
                positionedAnchor = state.targetId
            }
            delay(2200)
        } finally {
            highlightedComment = null
        }
    }
    val anchorAccent by animateColorAsState(
        MaterialTheme.colorScheme.primary.copy(alpha = if (highlightedComment != null &&
            highlightedComment == anchor?.targetId) .16f else 0f),
        label = "comment-notification-highlight"
    )
    val anchorModifier = Modifier.bringIntoViewRequester(anchorRequester)
        .onGloballyPositioned { anchorPlaced = true }
        .semantics { stateDescription = "通知中的评论" }
        .background(anchorAccent, DeepCorners.Control)
    val commentGlass = rememberDockBackdrop()
    LaunchedEffect(writing) { if (writing) comments.stopScroll() }
    val atEdge by remember(comments) { derivedStateOf { !comments.canScrollBackward || !comments.canScrollForward } }
    val density = LocalDensity.current.density
    val context = LocalContext.current
    // Keep one nested-scroll connection across IME/attachment changes so child focus is not lost.
    val composer = remember(density, context) {
        DockVisibility(density, context.getSystemService(AccessibilityManager::class.java), imeVisible = false)
    }
    val pinned = keepCommentVisible(
        atEdge, WindowInsets.isImeVisible, uiState.commentInput, uiState.replyingToCommentId != null,
        uiState.attachedImageUrl != null, uiState.showStickerPanel, uiState.isUploadingCommentImage,
        uiState.isSendingComment
    )
    SideEffect { composer.touch(writing || pinned) }

    Scaffold(
        modifier = if (writing) Modifier.clearAndSetSemantics { } else Modifier,
        snackbarHost = { if (!writing) SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassBackButton(onClick = onBackClick)
                    Text(
                        text = "动态详情",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                GlassIconButton(onClick = { showReportPostDialog = true }) {
                    Icon(
                        imageVector = Icons.Outlined.Flag,
                        contentDescription = "举报帖子",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        },
        bottomBar = {
            if (post != null) DockVisibilityFrame(composer, Modifier.fillMaxWidth()) {
                ArticleCommentDock(
                    post = post,
                    count = uiState.discussionCount,
                    hasDraft = uiState.commentInput.isNotEmpty() || uiState.attachedImageUrl != null ||
                        uiState.isUploadingCommentImage,
                    replying = uiState.replyingToCommentId != null,
                    writing = writing,
                    composerMotion = composerMotion,
                    backdrop = commentGlass,
                    onWrite = onWrite,
                    onLike = viewModel::toggleLike,
                    onComments = article?.let { blocks ->
                        { scope.launch { comments.animateScrollToItem(commentHeadingIndex(blocks.size)) }; Unit }
                    },
                    onCollect = viewModel::toggleCollect,
                    onShare = { showSharePosterDialog = true }
                )
            }
        }
    ) { paddingValues ->
        if ((uiState.isLoading && post == null) || (post != null && article == null)) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            // Move only the overlay while reading. Reserve its measured space at the tail,
            // not below every viewport, so the last reply / retry action stays reachable.
            LazyColumn(
                state = comments,
                modifier = Modifier.fillMaxSize().padding(top = paddingValues.calculateTopPadding())
                    .nestedScroll(composer).dockSource(commentGlass),
                contentPadding = PaddingValues(bottom = paddingValues.calculateBottomPadding() + 16.dp)
            ) {
                if (post != null) {
                    item {
                        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                            // 作者横条
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val authorName = post.authorNickname ?: post.authorUsername ?: post.author?.nickname ?: "居民"
                                val targetAuthorUsername = post.authorUsername?.takeIf { it.isNotBlank() } ?: authorName
                                val postAvatarInteractionSource = remember { MutableInteractionSource() }
                                val isPostAvatarPressed by postAvatarInteractionSource.collectIsPressedAsState()
                                val postAvatarScale by animateFloatAsState(
                                    targetValue = if (isPostAvatarPressed) 0.92f else 1f,
                                    animationSpec = DeepMotion.bouncy(),
                                    label = "post_avatar_press"
                                )

                                Box(
                                    modifier = Modifier
                                        .scale(postAvatarScale)
                                        .clip(CircleShape)
                                        .combinedClickable(
                                            interactionSource = postAvatarInteractionSource,
                                            indication = null,
                                            onClick = {
                                                selectedUsername = post.effectiveAuthorUsername
                                                selectedUserId = post.effectiveAuthorId
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewModel.appendText("@$targetAuthorUsername ")
                                                onWrite()
                                            }
                                        )
                                ) {
                                    UserAvatar(
                                        avatarUrl = post.finalAvatarUrl,
                                        displayName = authorName,
                                        size = 42.dp
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(
                                    modifier = Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        selectedUsername = post.effectiveAuthorUsername
                                        selectedUserId = post.effectiveAuthorId
                                    }
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = authorName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "Lv.${post.authorLevel}",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Text(
                                        text = post.createdAt.take(16).replace("T", " "),
                                        fontSize = 11.sp,
                                        color = DeepTheme.extended.textTertiary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // 问答广场悬赏卡片
                            uiState.qaState?.let { qa ->
                                if (qa.isQa) {
                                    QaBountyCard(qaState = qa)
                                    Spacer(modifier = Modifier.height(14.dp))
                                }
                            }

                            // 标题
                            Text(
                                text = post.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )

                            Spacer(modifier = Modifier.height(2.dp))
                        }
                    }

                    // Keep article blocks in this LazyColumn: only visible paragraphs and images are composed.
                    val blocks = article.orEmpty()
                    items(count = blocks.size, key = { "article:${post.id}:$it" },
                        contentType = { blocks[it].content.javaClass }) { index ->
                        ArticleBlockView(blocks[index], Modifier.padding(horizontal = 20.dp)) { previewImageUrl = it }
                    }
                    item(key = "actions:${post.id}") {
                        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                            val gallery = remember(post.imageUrls) {
                                post.imageUrls.orEmpty().mapNotNull(ArticleParser::webUrl)
                            }
                            if (gallery.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                PostDetailImageGallery(
                                    images = gallery,
                                    onImageClick = { previewImageUrl = it }
                                )
                            }

                            // 随帖投票模块
                            if (uiState.poll != null) {
                                Spacer(modifier = Modifier.height(18.dp))
                                PollCard(
                                    poll = uiState.poll!!,
                                    selectedOptionIds = uiState.selectedOptionIds,
                                    isVoting = uiState.isVoting,
                                    onOptionClick = viewModel::toggleOptionSelect,
                                    onSubmitVote = viewModel::submitVote
                                )
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            // 表情回应 Reactions 极客态度条（展示实时数量与高亮已选）
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DeepTheme.extended.surfaceElevated.copy(alpha = 0.5f))
                                    .border(0.8.dp, DeepTheme.extended.border, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "极客态度",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DeepTheme.extended.textTertiary
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val emojis = listOf("👍", "❤️", "🚀", "💡", "🎉", "🔥")
                                    val summary = uiState.postReactions
                                    emojis.forEach { emoji ->
                                        val count = summary.counts[emoji] ?: 0
                                        val isSelected = summary.userReactions.contains(emoji)
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                                    else MaterialTheme.colorScheme.surface
                                                )
                                                .border(
                                                    0.8.dp,
                                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                                    else DeepTheme.extended.border.copy(alpha = 0.5f),
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    viewModel.toggleReaction(emoji)
                                                }
                                                .padding(horizontal = 7.dp, vertical = 3.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(text = emoji, fontSize = 13.sp)
                                                if (count > 0) {
                                                    Text(
                                                        text = "$count",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else DeepTheme.extended.textSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                        }
                    }
                    // Independent target so the jump skips a tall gallery or ballot.
                    item(key = "comments:${post.id}") {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                            HorizontalDivider(color = DeepTheme.extended.border.copy(alpha = .55f))
                            Row(
                                Modifier.padding(top = 17.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("评论", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground)
                                Text("${uiState.discussionCount} 条", style = MaterialTheme.typography.labelMedium,
                                    color = DeepTheme.extended.textSecondary)
                            }
                            when {
                                anchor?.locating == true -> Text("正在定位评论…", Modifier.padding(top = 7.dp),
                                    style = MaterialTheme.typography.labelMedium, color = DeepTheme.extended.textSecondary)
                                anchor?.unavailable == true -> Text("该评论已删除或不可查看", Modifier.padding(top = 7.dp),
                                    style = MaterialTheme.typography.bodySmall, color = DeepTheme.extended.textSecondary)
                                anchor?.retryable == true -> Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("暂时无法定位评论", Modifier.weight(1f), color = DeepTheme.extended.textSecondary,
                                        style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = viewModel::retryCommentAnchor) { Text("重试") }
                                }
                            }
                        }
                    }

                    // 评论列表
                    items(uiState.comments, key = { it.id }) { comment ->
                        CommentItem(
                            comment = comment,
                            reactions = uiState.commentReactions[comment.id],
                            loadingReplies = comment.id in uiState.loadingReplies,
                            anchorId = anchor?.targetId?.takeIf { comment.id == anchor?.rootId },
                            anchorModifier = anchorModifier,
                            anchorCanFetch = anchor?.rootId == comment.id && anchor?.hasUnloadedReplies == true,
                            onExpand = { viewModel.expandReplies(comment.id) },
                            onReplyClick = { commentId, authorName ->
                                viewModel.setReplyTo(commentId, authorName)
                                onWrite()
                            },
                            onCommentLikeClick = viewModel::toggleCommentLike,
                            onCommentReactionClick = { emoji ->
                                viewModel.toggleCommentReaction(comment.id, emoji)
                            },
                            onImageClick = { previewImageUrl = it },
                            onAvatarLongClick = { username ->
                                viewModel.appendText("@$username ")
                                onWrite()
                            },
                            onUserClick = { uName, uId ->
                                selectedUsername = uName
                                selectedUserId = uId
                            },
                            onAcceptClick = { cId -> viewModel.acceptComment(cId) },
                            onFeatureClick = { cId -> viewModel.featureComment(cId) },
                            onReportClick = { cId, cText -> reportCommentTarget = cId to cText }
                        )
                    }
                    item {
                        val retry = uiState.commentsError != null
                        if (uiState.loadingComments || retry || uiState.hasMoreComments) {
                            androidx.compose.material3.TextButton(
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !uiState.loadingComments,
                                onClick = { viewModel.loadComments(append = uiState.commentPage > 0 && uiState.hasMoreComments) }
                            ) {
                                Text(when {
                                    uiState.loadingComments -> "正在加载评论…"
                                    retry -> "评论加载失败，点此重试"
                                    else -> "加载更多评论"
                                })
                            }
                        } else if (uiState.comments.isEmpty()) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                                Text("还没有评论", style = MaterialTheme.typography.bodyMedium,
                                    color = DeepTheme.extended.textSecondary)
                                TextButton(onClick = onWrite) { Text("写第一条评论") }
                            }
                        }
                    }
                } else {
                    item {
                        Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                            androidx.compose.material3.TextButton(onClick = viewModel::loadPostDetail) {
                                Text("正文加载失败，点此重试")
                            }
                        }
                    }
                }
            }
        }

        // 行业级全功能沉浸式大图浏览器（捏合缩放/双击放大/下拉阻尼退出/长按或一键保存到本地相册）
        ImageViewerDialog(
            imageUrl = previewImageUrl,
            onDismissRequest = { previewImageUrl = null }
        )

        // 极客动态高清海报生成与分享弹窗
        if (showSharePosterDialog) {
            PostSharePosterDialog(
                post = uiState.post,
                onDismissRequest = { showSharePosterDialog = false }
            )
        }

        // 举报帖子弹窗
        if (showReportPostDialog) {
            uiState.post?.let { p ->
                ReportDialog(
                    targetType = "POST",
                    targetId = p.id,
                    targetTitle = p.title,
                    postRepository = viewModel.postRepo,
                    onDismissRequest = { showReportPostDialog = false }
                )
            }
        }

        // 举报评论弹窗
        reportCommentTarget?.let { (cId, cText) ->
            ReportDialog(
                targetType = "COMMENT",
                targetId = cId,
                targetTitle = cText.take(30),
                postRepository = viewModel.postRepo,
                onDismissRequest = { reportCommentTarget = null }
            )
        }

        // 他人个人主页
        (selectedUsername ?: selectedUserId)?.let { _ ->
            UserProfileBottomSheet(
                username = selectedUsername,
                userId = selectedUserId,
                userRepository = viewModel.userRepo,
                onDismissRequest = {
                    selectedUserId = null
                    selectedUsername = null
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun CommentItem(
    comment: CommentDto,
    reactions: ReactionSummaryDto? = null,
    loadingReplies: Boolean,
    anchorId: String?,
    anchorModifier: Modifier,
    anchorCanFetch: Boolean,
    onExpand: () -> Unit,
    onReplyClick: (String, String) -> Unit,
    onCommentLikeClick: (String) -> Unit,
    onCommentReactionClick: (String) -> Unit = {},
    onImageClick: (String) -> Unit,
    onAvatarLongClick: (String) -> Unit,
    onUserClick: (username: String?, userId: String?) -> Unit,
    onAcceptClick: (String) -> Unit,
    onFeatureClick: (String) -> Unit,
    onReportClick: (String, String) -> Unit
) {
    var shownReplies by rememberSaveable(comment.id) { mutableStateOf(2) }
    var isMenuExpanded by remember { mutableStateOf(false) }
    var showReactionPicker by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = DeepTheme.extended.textSecondary
    val targetName = if (comment.isAnonymous) comment.displayAuthorName
        else comment.effectiveAuthorUsername ?: comment.displayAuthorName

    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        if (comment.isDeleted) {
            Text("该评论已删除", Modifier.padding(vertical = 12.dp), color = muted,
                style = MaterialTheme.typography.bodySmall)
        } else {
            Row(
                Modifier.fillMaxWidth().then(if (comment.id == anchorId) anchorModifier else Modifier),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CommentAvatar(comment, 38, onUserClick, onAvatarLongClick)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(comment.displayAuthorName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                        color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val timestamp = comment.createdAt.take(16).replace("T", " ")
                    val note = listOfNotNull(timestamp.takeIf { it.isNotBlank() },
                        "已采纳".takeIf { comment.isAccepted }, "置顶".takeIf { comment.isFeatured }).joinToString(" · ")
                    if (note.isNotEmpty()) Text(note, fontSize = 11.sp, color = muted,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Box {
                    IconButton(onClick = { isMenuExpanded = true }) {
                        Icon(Icons.Outlined.MoreVert, "更多评论操作", tint = muted, modifier = Modifier.size(18.dp))
                    }
                    GlassContextMenu(
                        expanded = isMenuExpanded, onDismissRequest = { isMenuExpanded = false }, title = "评论操作"
                    ) {
                        GlassContextAction("设为最佳答案",
                            icon = { Icon(Icons.Filled.CheckCircle, null, Modifier.size(16.dp)) },
                            onClick = {
                                isMenuExpanded = false
                                onAcceptClick(comment.id)
                            })
                        GlassContextAction("精选置顶该评论",
                            icon = { Icon(Icons.Outlined.BookmarkBorder, null, Modifier.size(16.dp)) },
                            onClick = {
                                isMenuExpanded = false
                                onFeatureClick(comment.id)
                            })
                        GlassContextAction("举报违规评论",
                            icon = { Icon(Icons.Outlined.Flag, null, Modifier.size(16.dp)) }, separate = true,
                            onClick = {
                                isMenuExpanded = false
                                onReportClick(comment.id, comment.content)
                            })
                    }
                }
            }

            Column(Modifier.fillMaxWidth().padding(start = 46.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (comment.content.isNotBlank()) {
                    Text(comment.content, fontSize = 15.sp, lineHeight = 23.sp, color = ink)
                }
                CommentMedia(comment.imageUrl, comment.imageKind,
                    Modifier.padding(top = 4.dp).size(if (comment.imageKind == "sticker") 88.dp else 120.dp)
                        .clip(DeepCorners.Media), onImageClick)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.Center) {
                    CommentAction("回复", MaterialTheme.colorScheme.primary) { onReplyClick(comment.id, targetName) }
                    CommentLikeAction(comment, onCommentLikeClick)
                    CommentAction(if (showReactionPicker) "收起态度" else "态度", muted) {
                        showReactionPicker = !showReactionPicker
                    }
                }
                androidx.compose.animation.AnimatedVisibility(visible = showReactionPicker) {
                    FlowRow(
                        Modifier.clip(DeepCorners.Card).background(DeepTheme.extended.surfaceElevated)
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf("👍", "❤️", "🚀", "💡", "🎉", "🔥").forEach { emoji ->
                            CommentAction(emoji, ink) {
                                haptic.givePulse(Pulse.Selection)
                                onCommentReactionClick(emoji)
                                showReactionPicker = false
                            }
                        }
                    }
                }
                if (reactions != null && reactions.counts.any { it.value > 0 }) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        reactions.counts.filter { it.value > 0 }.forEach { (emoji, count) ->
                            CommentAction("$emoji $count",
                                if (emoji in reactions.userReactions) MaterialTheme.colorScheme.primary else muted) {
                                haptic.givePulse(Pulse.Selection)
                                onCommentReactionClick(emoji)
                            }
                        }
                    }
                }
            }
        }

        val available = comment.replies.size
        val needsFetch = comment.replyTotal > available || anchorCanFetch
        if (available > 0 || needsFetch) {
            Column(
                Modifier.fillMaxWidth().padding(start = 30.dp, bottom = 10.dp)
                    .clip(DeepCorners.Card).background(DeepTheme.extended.surfaceElevated.copy(alpha = .68f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                previewAnchoredReplies(comment.replies, shownReplies, anchorId).forEachIndexed { index, reply ->
                    key(reply.id) {
                        if (index > 0) HorizontalDivider(color = DeepTheme.extended.border.copy(alpha = .36f))
                        SubCommentItem(
                            reply, onReplyClick, onCommentLikeClick, onImageClick, onUserClick, onAvatarLongClick,
                            modifier = if (reply.id == anchorId) anchorModifier else Modifier
                        )
                    }
                }
                if (loadingReplies || needsFetch || available > shownReplies || shownReplies > 2) {
                    val hiddenLoaded = (available - shownReplies).coerceAtLeast(0)
                    TextButton(
                        enabled = !loadingReplies, onClick = {
                            when {
                                hiddenLoaded > 0 -> shownReplies += minOf(10, hiddenLoaded)
                                needsFetch -> {
                                    shownReplies = maxOf(shownReplies, 10)
                                    onExpand()
                                }
                                else -> shownReplies = 2
                            }
                        }
                    ) {
                        Text(when {
                            loadingReplies -> "正在加载回复…"
                            hiddenLoaded > 0 -> "查看更多回复（$hiddenLoaded）"
                            needsFetch && anchorCanFetch -> "查看本楼回复"
                            needsFetch -> "展开回复 · ${comment.replyTotal} 条"
                            else -> "收起回复"
                        })
                    }
                }
            }
        }
        HorizontalDivider(color = DeepTheme.extended.border.copy(alpha = .42f))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CommentAvatar(
    comment: CommentDto, diameter: Int,
    onUserClick: (username: String?, userId: String?) -> Unit,
    onAvatarLongClick: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val target = comment.effectiveAuthorUsername
    val hasProfile = !comment.isAnonymous && !comment.isDeleted &&
        (target != null || comment.effectiveAuthorId != null)
    Box(
        modifier = if (hasProfile) Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp)
            .clip(CircleShape).combinedClickable(
                onClickLabel = "查看 ${comment.displayAuthorName} 的主页",
                onClick = { onUserClick(target, comment.effectiveAuthorId) },
                onLongClick = target?.let { username ->
                    {
                        haptic.givePulse(Pulse.Selection)
                        onAvatarLongClick(username)
                    }
                }
            ) else Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp),
        contentAlignment = Alignment.Center
    ) {
        UserAvatar(comment.displayAuthorAvatar, comment.displayAuthorName, size = diameter.dp)
    }
}

@Composable
private fun CommentAction(label: String, tint: Color, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
        Text(label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = tint)
    }
}

@Composable
private fun CommentLikeAction(comment: CommentDto, onLike: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val tint = if (comment.isLiked) AccentLike else DeepTheme.extended.textSecondary
    TextButton(
        onClick = {
            haptic.givePulse(if (comment.isLiked) Pulse.ToggleOff else Pulse.ToggleOn)
            onLike(comment.id)
        }, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Icon(if (comment.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            if (comment.isLiked) "取消赞" else "点赞", tint = tint, modifier = Modifier.size(16.dp))
        if (comment.likeCount > 0) Text(
            " ${if (comment.likeCount > 999) "999+" else comment.likeCount.toString()}", fontSize = 11.sp, color = tint
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubCommentItem(
    subComment: CommentDto, onReplyClick: (String, String) -> Unit, onCommentLikeClick: (String) -> Unit,
    onImageClick: (String) -> Unit, onUserClick: (username: String?, userId: String?) -> Unit,
    onAvatarLongClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (subComment.isDeleted) {
        Text("该回复已删除", Modifier.padding(vertical = 8.dp), color = DeepTheme.extended.textSecondary,
            style = MaterialTheme.typography.bodySmall)
        return
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        CommentAvatar(subComment, 28, onUserClick, onAvatarLongClick)
        Column(Modifier.weight(1f).padding(start = 5.dp, top = 8.dp)) {
            Text(subComment.displayAuthorName, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subComment.content.isNotBlank()) Text(
                subComment.content, fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurface
            )
            CommentMedia(subComment.imageUrl, subComment.imageKind,
                Modifier.padding(top = 4.dp).size(if (subComment.imageKind == "sticker") 68.dp else 95.dp)
                    .clip(DeepCorners.Media), onImageClick)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                CommentAction("回复", MaterialTheme.colorScheme.primary) {
                    val name = if (subComment.isAnonymous) subComment.displayAuthorName
                        else subComment.effectiveAuthorUsername ?: subComment.displayAuthorName
                    onReplyClick(subComment.id, name)
                }
                CommentLikeAction(subComment, onCommentLikeClick)
            }
        }
    }
}

@Composable
private fun PollCard(
    poll: PollDetailDto,
    selectedOptionIds: Set<Int>,
    isVoting: Boolean,
    onOptionClick: (Int) -> Unit,
    onSubmitVote: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DeepTheme.extended.surfaceElevated)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "随帖投票",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = if (poll.pending) "尚未开放" else if (poll.isMultiple) "最多可选 ${poll.maxChoices} 项" else "单选",
                fontSize = 11.sp,
                color = DeepTheme.extended.textTertiary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = poll.title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 选项列表
        poll.options.forEach { option ->
            val isSelected = selectedOptionIds.contains(option.id)
            val showStats = poll.hasVoted || poll.isExpired

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                        else MaterialTheme.colorScheme.surface
                    )
                    .clickable(enabled = !poll.pending && !poll.hasVoted && !poll.isExpired) {
                        onOptionClick(option.id)
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = (if (option.isVoted) "✓ " else "") + option.optionText,
                        fontSize = 13.sp,
                        fontWeight = if (option.isVoted || isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )

                    if (showStats) {
                        Text(
                            text = "${option.voteCount} 票 (${(option.percentage).toInt()}%)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DeepTheme.extended.textTertiary
                        )
                    }
                }

                if (showStats) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (option.percentage / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (option.isVoted) MaterialTheme.colorScheme.primary else DeepTheme.extended.textTertiary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }

        // 提交投票按钮
        if (!poll.pending && !poll.hasVoted && !poll.isExpired && selectedOptionIds.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(enabled = !isVoting, onClick = onSubmitVote),
                contentAlignment = Alignment.Center
            ) {
                if (isVoting) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(
                        text = "提交投票",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun PostDetailImageGallery(
    images: List<String>,
    onImageClick: (String) -> Unit
) {
    val displayImages = images.take(9)
    val columns = when {
        displayImages.size == 1 -> 1
        displayImages.size in 2..4 -> 2
        else -> 3
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        displayImages.chunked(columns).forEach { rowImages ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowImages.forEach { fullUrl ->
                    AsyncImage(
                        model = fullUrl,
                        contentDescription = "相册配图",
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(if (columns == 1) 1.6f else 1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(DeepTheme.extended.surfaceElevated)
                            .clickable { onImageClick(fullUrl) },
                        contentScale = ContentScale.Crop
                    )
                }
                repeat(columns - rowImages.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun CommentMedia(
    imageUrl: String?,
    imageKind: String?,
    modifier: Modifier,
    onImageClick: ((String) -> Unit)? = null
) {
    val path = remember(imageUrl) { imageUrl.commentImagePath() } ?: return
    val url = Constants.BASE_URL.trimEnd('/') + path
    val sticker = imageKind == "sticker"
    val context = LocalContext.current
    val model = remember(context, url, sticker) {
        ImageRequest.Builder(context).data(url).apply {
            // Decode only the actual selected/sent sticker; thumbnails, normal
            // photos and other app images retain their inexpensive static path.
            if (sticker && Build.VERSION.SDK_INT >= 28) {
                decoderFactory(ImageDecoderDecoder.Factory())
                repeatCount(1)
                memoryCacheKey("comment-sticker:$url")
            }
        }.build()
    }
    AsyncImage(
        model = model,
        contentDescription = if (sticker) "评论表情" else "评论配图",
        modifier = if (onImageClick == null) modifier else modifier.clickable { onImageClick(url) },
        contentScale = ContentScale.Fit
    )
}

private val COMMENT_EMOJIS = listOf(
    "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂", "🙂", "😉", "😊", "😇",
    "🥰", "😍", "🤩", "😘", "😋", "😜", "🤪", "🤑", "🤗", "🤭", "🤫", "🤔",
    "🤐", "🤨", "😐", "😑", "😶", "😏", "😒", "🙄", "😬", "😌", "😴", "😷",
    "👍", "👎", "👊", "✊", "✌️", "👌", "🤌", "👏", "🙌", "🎉", "🔥", "❤️"
)

@Composable
internal fun CommentStickerDrawer(
    selectedTab: Int,
    onTabChange: (Int) -> Unit,
    onEmojiClick: (String) -> Unit,
    pickerState: SaveableStateHolder,
    stickers: Resource<StickerListResponse>?,
    officialStickers: Resource<OfficialStickerCatalog>?,
    onStickerClick: (StickerItemDto) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(DeepCorners.Panel)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = .96f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        GlassTabs(
            tabs = listOf("常用表情", "我的表情", "官方表情"),
            selectedIndex = selectedTab,
            onSelect = onTabChange
        )
        Spacer(Modifier.height(6.dp))
        // Preserve pack selection and scroll when switching tabs or reopening
        // the drawer, without putting bitmaps or the catalog into the Bundle.
        pickerState.SaveableStateProvider(selectedTab) {
            when (selectedTab) {
                0 -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(44.dp),
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(COMMENT_EMOJIS) { emoji ->
                        Box(
                            modifier = Modifier.aspectRatio(1f).clip(RoundedCornerShape(6.dp))
                                .clickable { onEmojiClick(emoji) },
                            contentAlignment = Alignment.Center
                        ) { Text(text = emoji, fontSize = 22.sp) }
                    }
                }
                1 -> PersonalCommentStickers(stickers, { onTabChange(1) }, onStickerClick)
                2 -> OfficialStickerGrid(
                    series = (officialStickers as? Resource.Success)?.data?.series.orEmpty(),
                    loading = officialStickers == null || officialStickers is Resource.Loading,
                    error = (officialStickers as? Resource.Error)?.message,
                    retry = { onTabChange(2) },
                    onStickerClick = onStickerClick
                )
            }
        }
    }
}

@Composable
private fun PersonalCommentStickers(
    result: Resource<StickerListResponse>?,
    retry: () -> Unit,
    onStickerClick: (StickerItemDto) -> Unit
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (result) {
            null, Resource.Loading -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            is Resource.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(result.message, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = retry) { Text("重试") }
            }
            is Resource.Success -> if (result.data.items.isEmpty()) {
                Text("暂无个人表情", fontSize = 12.sp, color = DeepTheme.extended.textTertiary)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(result.data.items, key = { it.id }) { sticker ->
                        Box(
                            modifier = Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                                .background(DeepTheme.extended.surfaceElevated)
                                .clickable { onStickerClick(sticker) }.padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = sticker.finalThumbUrl,
                                contentDescription = "我的表情",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
            }
        }
    }
}
