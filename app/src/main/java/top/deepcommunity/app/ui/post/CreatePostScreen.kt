package top.deepcommunity.app.ui.post

import top.deepcommunity.app.ui.navigation.LocalSharedImageHandoff
import top.deepcommunity.app.ui.navigation.SharedImageReview
import top.deepcommunity.app.ui.navigation.SharedImageTarget

import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import androidx.compose.material3.FilterChip
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material.icons.Icons
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.ExperimentalMaterial3Api
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.MarkdownContent
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.DraftItemDto
import top.deepcommunity.app.ui.navigation.ExternalLaunch
import top.deepcommunity.app.ui.navigation.LaunchRequest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreatePostScreen(
    onBackClick: () -> Unit,
    onPostSuccess: () -> Unit,
    active: Boolean,
    share: LaunchRequest?,
    resolveShare: (Long, (String) -> Boolean) -> Unit,
    initialWorkMode: Boolean = false,
    initialBookId: String? = null,
    initialDraftId: String? = null,
    viewModel: CreatePostViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(initialWorkMode, initialBookId) {
        if (initialWorkMode) viewModel.startWritingWork(initialBookId)
    }
    LaunchedEffect(active, initialDraftId) {
        if (active && !initialWorkMode) initialDraftId?.let(viewModel::openLinkedDraft)
    }
    val writingWork = initialWorkMode || uiState.bookDraft != null
    val editorReady = !initialWorkMode || uiState.bookDraft != null
    val visibleDrafts = if (initialWorkMode) uiState.drafts.filter { it.book != null || it.bookId != null } else uiState.drafts
    val snackbarHostState = remember { SnackbarHostState() }
    val sheetState = rememberModalBottomSheetState()
    var editorTab by remember { mutableIntStateOf(0) } // 0: 源码编辑, 1: 实时预览

    var replacement by remember { mutableStateOf<DraftItemDto?>(null) }
    var confirmExit by remember { mutableStateOf(false) }
    fun requestExit() {
        if (uiState.busy) return
        if (uiState.hasContent) confirmExit = true else onBackClick()
    }
    BackHandler(enabled = active && !uiState.showDraftsSheet) { requestExit() }
    if (active && (confirmExit || replacement != null)) {
        val draft = replacement
        GlassAlertDialog(
            onDismissRequest = { confirmExit = false; replacement = null },
            title = { Text(if (draft == null) "离开编辑器？" else "打开另一份草稿？") },
            text = { Text("未保存的修改会丢失。可先取消，再点顶部保存按钮同步到云端。") },
            dismissButton = {
                TextButton(onClick = { confirmExit = false; replacement = null }) { Text("取消") }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    replacement = null
                    if (draft == null) onBackClick() else viewModel.applyDraft(draft)
                }) { Text(if (draft == null) "离开" else "打开") }
            }
        )
    }

    val imageHandoff = LocalSharedImageHandoff.current
    if (active && !writingWork && imageHandoff != null && imageHandoff.target == SharedImageTarget.Post &&
        !confirmExit && replacement == null && !uiState.showDraftsSheet && share == null
    ) {
        SharedImageReview(
            handoff = imageHandoff,
            title = "预览分享图片",
            description = if (uiState.imageUrls.size >= 10) "草稿已有 10 张图片，请先移除一张。"
                else "确认后将上传图片并追加到当前草稿，保留原正文与图片，不会发布帖子。",
            confirmLabel = "上传并添加到草稿",
            enabled = !uiState.busy && uiState.imageUrls.size < 10,
            accept = { selected, owned ->
                if (uiState.busy || uiState.imageUrls.size >= 10) false
                else {
                    viewModel.uploadSelectedImage(selected, ownedPreviewFile = owned)
                    editorTab = 0
                    true
                }
            }
        )
    }
    val shared = share?.launch as? ExternalLaunch.Share
    val sharePlan = if (shared != null && !confirmExit && replacement == null) {
        uiState.sharedTextPlan(shared.text)
    } else ShareImportPlan.WAIT

    LaunchedEffect(share?.id, sharePlan) {
        if (share != null && sharePlan == ShareImportPlan.PREFILL) {
            resolveShare(share.id) { text ->
                viewModel.importSharedText(text, appendConfirmed = false).also { if (it) editorTab = 0 }
            }
        }
    }
    if (share != null && (sharePlan == ShareImportPlan.CONFIRM_APPEND || sharePlan == ShareImportPlan.TOO_LONG)) {
        val discard = { resolveShare(share.id) { true } }
        GlassAlertDialog(
            onDismissRequest = discard,
            title = { Text("导入分享的文本？") },
            text = {
                Text(
                    if (sharePlan == ShareImportPlan.TOO_LONG) "追加后会超过正文上限，原稿不会改动。"
                    else "当前有正在编辑的草稿。追加会把分享放在正文末尾，不会保存或发布。"
                )
            },
            dismissButton = { TextButton(onClick = discard) { Text("忽略分享") } },
            confirmButton = {
                if (sharePlan == ShareImportPlan.CONFIRM_APPEND) {
                    TextButton(onClick = {
                        resolveShare(share.id) { text ->
                            viewModel.importSharedText(text, appendConfirmed = true).also { if (it) editorTab = 0 }
                        }
                    }) { Text("追加到正文") }
                }
            }
        )
    }
    LaunchedEffect(active, uiState.postSubmitted) {
        if (active && uiState.postSubmitted) onPostSuccess()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.uploadSelectedImage(uri)
            }
        }
    )

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { cover ->
        if (cover != null) viewModel.uploadSelectedImage(cover, cover = true)
    }

    LaunchedEffect(key1 = true) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is CreatePostEvent.ShowToast -> snackbarHostState.showSnackbar(event.message)
                is CreatePostEvent.ManualCheck -> {
                    val answer = snackbarHostState.showSnackbar(message = event.message,
                        actionLabel = "已人工核对", withDismissAction = true,
                        duration = androidx.compose.material3.SnackbarDuration.Long)
                    if (answer == androidx.compose.material3.SnackbarResult.ActionPerformed)
                        viewModel.acknowledgeManualCheck(event.receiptId)
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                    GlassBackButton(onClick = { requestExit() }, enabled = !uiState.busy)
                    Text(
                        text = if (uiState.bookDraft?.kind == "chapter") "续写章节" else if (writingWork) "写作品" else "发布动态",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 存草稿按钮
                    GlassIconButton(liveGlass = true, onClick = viewModel::saveAsDraft, enabled = !uiState.busy && editorReady) {
                        if (uiState.isSavingDraft) {
                            GlassWaitingMark(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Save,
                                contentDescription = "存为草稿",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    // 草稿箱按钮
                    GlassIconButton(liveGlass = true, onClick = { viewModel.toggleDraftsSheet(true) }, enabled = !uiState.busy) {
                        Icon(
                            imageVector = Icons.Outlined.Drafts,
                            contentDescription = "草稿箱",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .featheredVerticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // 标题输入框
            OutlinedTextField(
                value = uiState.title,
                onValueChange = viewModel::onTitleChange,
                readOnly = writingWork && uiState.isSubmitting,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(if (uiState.bookDraft?.kind == "short") "短篇作品名" else if (writingWork) "章节标题" else "清晰醒目的标题",
                    fontSize = 16.sp, color = DeepTheme.extended.textTertiary) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = DeepTheme.extended.border,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (uiState.loadingCategories) {
                Text("正在读取分区…", style = MaterialTheme.typography.bodySmall)
            } else if (uiState.categoryError != null) {
                TextButton(onClick = viewModel::loadCategories) { Text("分区加载失败，点此重试") }
            } else if (!writingWork) {
                ChoiceRow("发布分区", uiState.categories.map { it.id to it.name }, uiState.categoryId, viewModel::setCategory)
            } else if (uiState.shareCategoryId == null) {
                TextButton(onClick = viewModel::loadCategories) { Text("未能取得好文分享分区，重试") }
            }
            if (writingWork && editorReady) {
                BookWritingFields(uiState, viewModel) {
                    coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                Spacer(Modifier.height(8.dp))
            }
            ChoiceRow("内容声明", listOf("" to "无声明", "original" to "原创", "repost" to "转载",
                "ai_assisted" to "AI 辅助"), uiState.declaration, viewModel::setDeclaration)
            OutlinedTextField(
                value = uiState.tagsText,
                onValueChange = viewModel::setTags,
                label = { Text("标签（选填，用逗号分隔）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.height(14.dp))

            GlassTabs(
                tabs = listOf("源码编辑", "实时预览"),
                selectedIndex = editorTab,
                onSelect = { editorTab = it }
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (editorTab == 0) {
                // Markdown 快捷语法插入工具条
                if (uiState.contentType != "plain") MarkdownQuickToolbar(
                    onInsertSyntax = { prefix, suffix ->
                        val current = uiState.content
                        if (!writingWork || !uiState.isSubmitting) viewModel.onContentChange(current + prefix + suffix)
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // 正文 Markdown 编辑框
                OutlinedTextField(
                    value = uiState.content,
                    onValueChange = viewModel::onContentChange,
                    readOnly = writingWork && uiState.isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    placeholder = { Text(if (uiState.contentType == "plain") "纯文本草稿，保留换行与原文…" else "记录日常，分享热爱（支持 Markdown 语法与代码块）…", fontSize = 14.sp, color = DeepTheme.extended.textTertiary) },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = DeepTheme.extended.border,
                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            } else {
                // 实时渲染对照预览卡片
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(DeepTheme.extended.surfaceElevated)
                        .border(1.dp, DeepTheme.extended.border, RoundedCornerShape(14.dp))
                        .padding(16.dp)
                ) {
                    if (uiState.title.isNotBlank()) {
                        Text(
                            text = uiState.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (uiState.content.isNotBlank()) {
                        MarkdownContent(markdown = uiState.content, contentType = uiState.contentType)
                    } else {
                        Text(
                            text = "暂无正文内容，可以在「源码编辑」中输入 Markdown 文本或代码…",
                            fontSize = 13.sp,
                            color = DeepTheme.extended.textTertiary,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 图片相册展示
            Text(
                text = "相册附图 (${uiState.imageUrls.size}/10)",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 九宫格图片排布
            FeatheredLazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(uiState.imageUrls) { index, imgUrl ->
                    val fullUrl = if (!imgUrl.startsWith("http")) Constants.BASE_URL + imgUrl.removePrefix("/") else imgUrl
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        AsyncImage(
                            model = fullUrl,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .padding(4.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f))
                                .clickable { viewModel.removeImage(index) }
                                .align(Alignment.TopEnd),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "删除",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                if (uiState.imageUrls.size < 10) {
                    item {
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, DeepTheme.extended.border, RoundedCornerShape(8.dp))
                                .background(DeepTheme.extended.surfaceElevated)
                                .clickable(enabled = !uiState.busy) {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (uiState.isUploadingImage) {
                                GlassWaitingMark(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(24.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = "添加图片",
                                    tint = DeepTheme.extended.textTertiary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 随帖投票卡片 (Poll Section)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(DeepTheme.extended.surfaceElevated)
                    .border(1.dp, DeepTheme.extended.border, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Poll,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "附加随帖投票",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Switch(
                        checked = uiState.attachPoll,
                        onCheckedChange = viewModel::toggleAttachPoll,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = DeepTheme.extended.textTertiary,
                            uncheckedTrackColor = DeepTheme.extended.surfaceElevated
                        )
                    )
                }

                if (uiState.attachPoll) {
                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = uiState.pollTitle,
                        onValueChange = viewModel::onPollTitleChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("投票主题 (选填，默认使用动态标题)") },
                        shape = RoundedCornerShape(10.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = DeepTheme.extended.border
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // 选项输入列表
                    uiState.pollOptions.forEachIndexed { index, optText ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = optText,
                                onValueChange = { viewModel.onPollOptionChange(index, it) },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("选项 ${index + 1}") },
                                shape = RoundedCornerShape(10.dp),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = DeepTheme.extended.border
                                )
                            )

                            if (uiState.pollOptions.size > 2) {
                                Spacer(modifier = Modifier.width(6.dp))
                                GlassIconButton(
                                    onClick = { viewModel.removePollOption(index) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "删除选项",
                                        tint = DeepTheme.extended.textTertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.pollOptions.size < 8) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = viewModel::addPollOption)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "添加选项 (${uiState.pollOptions.size}/8)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "允许参与者多选",
                            fontSize = 13.sp,
                            color = DeepTheme.extended.textSecondary
                        )
                        Switch(
                            checked = uiState.pollIsMultiple,
                            onCheckedChange = viewModel::togglePollIsMultiple,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                    if (uiState.pollIsMultiple) {
                        ChoiceRow("最多选择", (2..uiState.pollOptions.size).map { it to "$it 项" },
                            uiState.pollMaxChoices.coerceIn(2, uiState.pollOptions.size), viewModel::setMaxChoices)
                    }
                    ChoiceRow("有效期", (listOf(1, 3, 7, 14, 30) + uiState.pollDays).distinct().sorted().map { it to "$it 天" },
                        uiState.pollDays, viewModel::setDuration)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            DeepButton(
                text = if (uiState.bookDraft?.kind == "chapter") "发布本章" else if (writingWork) "发布作品" else "立即发布",
                isLoading = uiState.isSubmitting,
                enabled = !uiState.busy && editorReady,
                onClick = viewModel::submitPost
            )
        }

        // 草稿箱抽屉
        if (uiState.showDraftsSheet) {
            GlassBottomSheet(
                onDismissRequest = { viewModel.toggleDraftsSheet(false) },
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "草稿箱 (${visibleDrafts.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    if (uiState.loadingDrafts) {
                        GlassWaitingMark(modifier = Modifier.padding(20.dp))
                    } else if (uiState.draftError != null) {
                        TextButton(onClick = viewModel::loadDrafts) { Text("草稿加载失败，点此重试") }
                    } else if (visibleDrafts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "暂无草稿记录", color = DeepTheme.extended.textTertiary, fontSize = 13.sp)
                        }
                    } else {
                        FeatheredLazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(visibleDrafts, key = { it.id }) { draft ->
                                DraftCard(draft = draft, onClick = {
                                    if (uiState.hasContent) replacement = draft else viewModel.applyDraft(draft)
                                })
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun <T> ChoiceRow(label: String, options: List<Pair<T, String>>, selected: T?, choose: (T) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = DeepTheme.extended.textSecondary)
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, name) ->
                FilterChip(selected = selected == value, onClick = { choose(value) }, label = { Text(name) })
            }
        }
    }
}

@Composable
private fun DraftCard(draft: DraftItemDto, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DeepTheme.extended.surfaceElevated)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Text(
            text = (if (draft.book != null) "作品 · " else "") + draft.title?.takeIf(String::isNotBlank).orEmpty().ifBlank { "无标题草稿" },
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = draft.contentMd?.take(80) ?: "暂无正文",
            fontSize = 12.sp,
            color = DeepTheme.extended.textTertiary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "更新于 ${draft.updatedAt?.take(16)?.replace("T", " ") ?: ""}",
            fontSize = 10.sp,
            color = DeepTheme.extended.textTertiary
        )
    }
}

@Composable
private fun MarkdownQuickToolbar(
    onInsertSyntax: (prefix: String, suffix: String) -> Unit
) {
    val items = listOf(
        Triple("B", "粗体", Icons.Default.FormatBold) to ("**" to "**"),
        Triple("I", "斜体", Icons.Default.FormatItalic) to ("*" to "*"),
        Triple("H", "标题", Icons.Default.Title) to ("### " to "\n"),
        Triple("`", "行内代码", Icons.Default.Code) to ("`" to "`"),
        Triple("```", "代码块", Icons.Default.Code) to ("```\n" to "\n```\n"),
        Triple(">", "引用", Icons.Default.FormatQuote) to ("> " to "\n"),
        Triple("-", "列表", Icons.Default.FormatListBulleted) to ("- " to "\n"),
        Triple("🔗", "链接", Icons.Default.Link) to ("[" to "](https://)")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (meta, syntax) ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(DeepTheme.extended.surfaceElevated)
                    .border(1.dp, DeepTheme.extended.border, RoundedCornerShape(8.dp))
                    .clickable { onInsertSyntax(syntax.first, syntax.second) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = meta.third,
                        contentDescription = meta.second,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = meta.second,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
