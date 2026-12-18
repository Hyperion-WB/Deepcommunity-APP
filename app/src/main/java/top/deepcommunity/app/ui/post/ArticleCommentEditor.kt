package top.deepcommunity.app.ui.post

import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import androidx.compose.animation.*
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.ui.stickers.StickerPicker
import top.deepcommunity.app.core.common.composerCanSend
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.ComposerGlyph
import top.deepcommunity.app.core.designsystem.component.ComposerSendFeedback
import top.deepcommunity.app.core.designsystem.component.rememberSendGlyphFlight
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.mutableIntStateOf
import top.deepcommunity.app.core.designsystem.component.ComposerToolGlyph
import top.deepcommunity.app.core.designsystem.component.GlassChassis
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** Height here is measured after system insets and the keyboard/picker slot. */
internal data class ArticleComposerFit(val compact: Boolean, val showSendLabel: Boolean)

internal fun articleComposerFit(availableWidth: Float, availableHeight: Float, fontScale: Float): ArticleComposerFit {
    val scale = if (fontScale.isFinite()) fontScale.coerceIn(1f, 3f) else 1f
    val compact = availableWidth < 260f || availableHeight < 164f + (scale - 1f) * 56f
    return ArticleComposerFit(compact, showSendLabel = !compact && availableWidth >= 316f && scale <= 1.35f)
}

/** The reading page stays mounted behind this modal, including its lazy scroll anchor. */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun ArticleCommentEditor(
    visible: Boolean,
    composerMotion: Transition<Boolean>,
    state: PostDetailUiState,
    viewModel: PostDetailViewModel,
    pickerState: SaveableStateHolder,
    onDismiss: () -> Unit,
    onPhoto: () -> Unit
) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    val requester = remember { FocusRequester() }
    val panel = state.showStickerPanel
    val sending = state.isSendingComment
    val ready = composerCanSend(state.commentInput, state.attachedImageUrl != null,
        state.isUploadingCommentImage, sending)

    // The VM owns the draft. Keep just the live editing session here, including
    // Chinese IME composition and a caret that survives switching to the picker.
    var field by remember { mutableStateOf(TextFieldValue(state.commentInput, TextRange(state.commentInput.length))) }
    LaunchedEffect(state.commentInput) {
        val text = viewModel.uiState.value.commentInput
        if (text != field.text) field = TextFieldValue(text, TextRange(text.length))
    }
    fun edit(next: TextFieldValue) {
        field = next
        viewModel.onCommentInputChange(next.text)
    }
    fun send() {
        if (ready && visible) {
            haptic.givePulse(Pulse.Click)
            viewModel.sendComment()
        }
    }
    fun switchPanel() {
        if (!panel) {
            focus.clearFocus()
            keyboard?.hide()
        }
        viewModel.toggleStickerPanel(!panel)
    }
    composerMotion.AnimatedVisibility(visible = { it }, enter = EnterTransition.None, exit = ExitTransition.None) {
        val glass = rememberArticleGlassContact(enabled = visible)
        val dark = DeepTheme.extended.dark
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.matchParentSize()
                    .animateEnterExit(enter = fadeIn(tween(185, easing = DeepMotion.glide)), exit = fadeOut(tween(165)))
                    .background(Color.Black.copy(alpha = if (DeepTheme.extended.dark) .5f else .32f))
                    .clickable(
                        indication = null, interactionSource = remember { MutableInteractionSource() },
                        role = Role.Button, onClickLabel = "收起评论框", onClick = onDismiss
                    )
            )
            BoxWithConstraints(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                val pickerHeight = maxHeight
                Column(
                    Modifier.widthIn(max = 680.dp).fillMaxWidth()
                        .semantics { paneTitle = "写评论" }
                        .animateEnterExit(
                            enter = fadeIn(tween(175, easing = DeepMotion.glide)) + scaleIn(
                                animationSpec = tween(240, easing = DeepMotion.glide),
                                initialScale = .82f, transformOrigin = TransformOrigin(.2f, 1f)
                            ) + slideInVertically(tween(240, easing = DeepMotion.glide)) { it / 5 },
                            exit = fadeOut(tween(160, easing = DeepMotion.glide)) + scaleOut(
                                animationSpec = tween(190, easing = DeepMotion.glide),
                                targetScale = .88f, transformOrigin = TransformOrigin(.2f, 1f)
                            ) + slideOutVertically(tween(190, easing = DeepMotion.glide)) { it / 7 }
                        )
                        // Blank glass is not part of the dismissible background.
                        .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                ) {
                    BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth().observeArticleGlass(glass)) {
                        val fit = articleComposerFit(maxWidth.value, maxHeight.value, LocalDensity.current.fontScale)
                        val tools: @Composable () -> Unit = {
                            GlassIconButton(onClick = onPhoto, enabled = !sending && !state.isUploadingCommentImage) {
                                ComposerToolGlyph(ComposerGlyph.Photo, "选择图片", Modifier.size(22.dp))
                            }
                            GlassIconButton(onClick = { switchPanel() }, enabled = !sending) {
                                ComposerToolGlyph(ComposerGlyph.InputMode,
                                    if (panel) "切换到键盘" else "选择表情", Modifier.size(24.dp), keyboard = panel)
                            }
                            GlassIconButton(onClick = onDismiss) {
                                ComposerToolGlyph(ComposerGlyph.Collapse, "收起评论框", Modifier.size(23.dp))
                            }
                        }
                        val optical = Modifier.matchParentSize().articleGlassDeform(glass, ArticleGlassFace.Editor)
                        // Separate reading and typing planes: do not let sharp
                        // text from the article compete with the draft or keys.
                        // Keep the existing glass shell, edge and contact glow.
                        Box(optical.clip(DeepCorners.Panel).background(
                            MaterialTheme.colorScheme.surface.copy(alpha = if (dark) .70f else .76f)
                        ))
                        GlassChassis(optical, GlassPlane.Composer, active = visible)
                        Box(optical.articleGlassGlint(glass, dark, ArticleGlassFace.Editor))
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = if (fit.compact) 4.dp else 7.dp)
                        ) {
                            // Keep the recipient out of the draft scroller. In a short
                            // viewport it shares the fixed send rail, saving one row.
                            if (!fit.compact) state.replyingToAuthorName?.let { name ->
                                ArticleReplyContext(name, sending, viewModel::cancelReply)
                            }
                            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                                // Request focus from the same subcomposition as the editor,
                                // after BoxWithConstraints has attached the requester.
                                LaunchedEffect(visible, panel) {
                                    if (visible && !panel && !sending) {
                                        // Submit focus after the first editor frame so the rail can
                                        // start its morph before IME insets begin to animate.
                                        withFrameNanos { }
                                        requester.requestFocus()
                                        keyboard?.show()
                                    }
                                }
                                BasicTextField(
                                    value = field, onValueChange = { edit(it) },
                                    minLines = if (fit.compact) 1 else 2,
                                    maxLines = if (fit.compact) 3 else 5,
                                    readOnly = sending || !visible,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth().focusRequester(requester)
                                        .semantics { contentDescription = "评论内容" }
                                        .onFocusChanged { if (it.isFocused && panel) viewModel.toggleStickerPanel(false) }
                                        .onPreviewKeyEvent { key ->
                                            val shortcut = key.key == Key.Enter && (key.isCtrlPressed || key.isMetaPressed)
                                            val dismiss = key.key == Key.Escape
                                            if (key.type == KeyEventType.KeyUp) {
                                                if (shortcut) send()
                                                if (dismiss) onDismiss()
                                            }
                                            shortcut || dismiss
                                        },
                                    decorationBox = { inner ->
                                        Box(Modifier.padding(horizontal = 9.dp, vertical = if (fit.compact) 5.dp else 10.dp)) {
                                            if (field.text.isEmpty()) Text(
                                                if (state.replyingToCommentId != null) "写回复…" else "写评论…",
                                                color = DeepTheme.extended.textSecondary, fontSize = 16.sp
                                            )
                                            inner()
                                        }
                                    }
                                )
                                if (state.attachedImageUrl != null || state.isUploadingCommentImage) {
                                    Row(Modifier.padding(start = 8.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (state.isUploadingCommentImage) {
                                            GlassWaitingMark(Modifier.size(20.dp), strokeWidth = 2.dp)
                                            Text("正在上传…", Modifier.padding(start = 8.dp), fontSize = 13.sp)
                                        } else {
                                            CommentMedia(state.attachedImageUrl, state.attachedImageKind,
                                                Modifier.size(56.dp).clip(DeepCorners.Media))
                                            GlassIconButton(onClick = viewModel::removeAttachedImage, enabled = !sending) {
                                                ComposerToolGlyph(ComposerGlyph.Close, "移除评论配图", Modifier.size(19.dp))
                                            }
                                        }
                                    }
                                }
                                if (fit.compact) Row(verticalAlignment = Alignment.CenterVertically) { tools() }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                if (fit.compact) {
                                    val name = state.replyingToAuthorName
                                    if (name != null) {
                                        ArticleReplyContext(name, sending, viewModel::cancelReply, Modifier.weight(1f))
                                    } else Spacer(Modifier.weight(1f))
                                } else {
                                    tools()
                                    Spacer(Modifier.weight(1f))
                                }
                                var sendSequence by remember { mutableIntStateOf(0) }
                                val sendFlight = rememberSendGlyphFlight(sendSequence)
                                Button(
                                    onClick = { sendSequence++; send() }, enabled = ready,
                                    shape = DeepCorners.Pill,
                                    modifier = if (fit.showSendLabel) Modifier.padding(end = 4.dp).heightIn(min = 48.dp)
                                        else Modifier.size(48.dp).semantics { contentDescription = "发送" },
                                    contentPadding = if (fit.showSendLabel) PaddingValues(horizontal = 15.dp, vertical = 8.dp)
                                        else PaddingValues(0.dp)
                                ) {
                                    ComposerSendFeedback(sending, sendFlight, LocalContentColor.current,
                                        Modifier.size(21.dp), label = null)
                                    if (fit.showSendLabel) {
                                        Spacer(Modifier.width(5.dp))
                                        Text("发送", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                    // Occupy max(IME, picker), not their sum. The two can overlap
                    // for several frames as Android animates the keyboard out.
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Spacer(Modifier.fillMaxWidth().imePadding())
                        androidx.compose.animation.AnimatedVisibility(
                            panel, enter = fadeIn(tween(125)) + slideInVertically(tween(175, easing = DeepMotion.glide)) { it / 8 },
                            exit = fadeOut(tween(140))
                        ) {
                            Box(Modifier.padding(top = 8.dp)) {
                                val official = state.officialStickers
                                StickerPicker(
                                    windowHeight = pickerHeight, reserve = 140.dp, forComment = true,
                                    emoji = COMMENT_EMOJIS, shelf = viewModel.stickerShelf,
                                    selectedTab = state.stickerTab,
                                    onTabChange = viewModel::setStickerTab,
                                    onEmojiClick = { emoji ->
                                        if (panel && !sending) {
                                            haptic.givePulse(Pulse.Tick)
                                            val change = insertCommentEmoji(field.text, field.selection.start, field.selection.end, emoji)
                                            edit(TextFieldValue(change.text, TextRange(change.cursor)))
                                        }
                                    },
                                    pickerState = pickerState,
                                    official = (official as? Resource.Success)?.data?.series.orEmpty(),
                                    officialLoading = official == null || official is Resource.Loading,
                                    officialError = (official as? Resource.Error)?.message,
                                    retryOfficial = { viewModel.setStickerTab(2) },
                                    onStickerClick = {
                                        if (panel && !sending && !state.isUploadingCommentImage) {
                                            haptic.givePulse(Pulse.Selection)
                                            viewModel.attachSticker(it)
                                        }
                                    }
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
private fun ArticleReplyContext(
    name: String,
    sending: Boolean,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("回复 @$name", Modifier.weight(1f), maxLines = 1,
            overflow = TextOverflow.Ellipsis, fontSize = 13.sp,
            color = MaterialTheme.colorScheme.primary)
        GlassIconButton(onClick = onCancel, enabled = !sending) {
            ComposerToolGlyph(ComposerGlyph.Close, "取消回复", Modifier.size(18.dp))
        }
    }
}
