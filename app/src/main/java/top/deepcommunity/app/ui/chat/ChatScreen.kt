package top.deepcommunity.app.ui.chat

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableLongStateOf
import top.deepcommunity.app.core.designsystem.component.CheckmarkTrace
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import top.deepcommunity.app.ui.navigation.LocalSharedImageHandoff
import top.deepcommunity.app.ui.navigation.SharedImageReview
import top.deepcommunity.app.ui.navigation.SharedImageTarget

import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import top.deepcommunity.app.core.designsystem.component.GlassOperationSheet
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.component.dockSource
import top.deepcommunity.app.core.designsystem.component.rememberDockBackdrop
import top.deepcommunity.app.core.designsystem.component.viewportEdgeFeather
import top.deepcommunity.app.core.designsystem.component.GlassChoicePill
import top.deepcommunity.app.core.common.messageIndex
import top.deepcommunity.app.core.notification.initialMessageIndex
import kotlinx.coroutines.flow.first
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import top.deepcommunity.app.core.navigation.LocalExternalLinks
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.withLink
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import top.deepcommunity.app.core.common.findMentionQuery
import top.deepcommunity.app.core.common.MENTION_ALL_NAME
import top.deepcommunity.app.core.common.MentionAllStatus
import top.deepcommunity.app.core.common.mayOfferMentionAll
import top.deepcommunity.app.core.common.replaceMention
import top.deepcommunity.app.core.designsystem.component.GlassSwitch
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.glassFaceLighting
import top.deepcommunity.app.core.designsystem.component.glassNeutralBody
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import top.deepcommunity.app.core.common.ThemeManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import top.deepcommunity.app.ui.navigation.LocalNavigationMotion
import top.deepcommunity.app.ui.navigation.LocalTabletWindow
import top.deepcommunity.app.ui.navigation.TabletMasterToggleButton
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import top.deepcommunity.app.ui.post.insertCommentEmoji
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Article
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Visibility
import top.deepcommunity.app.ui.chat.component.DiceCube
import top.deepcommunity.app.ui.chat.component.EnvelopeCard
import top.deepcommunity.app.ui.chat.component.envelopeSurface
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import java.time.Instant
import top.deepcommunity.app.core.designsystem.component.DeepConfirmDialog
import top.deepcommunity.app.core.designsystem.component.DeepActionDialog
import top.deepcommunity.app.core.designsystem.component.DialogActionItem
import top.deepcommunity.app.core.designsystem.component.GlassContextMenu
import top.deepcommunity.app.core.designsystem.component.GlassContextAction
import androidx.compose.material3.ExperimentalMaterial3Api
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.MicroIcon
import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.conflate
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.ChatContentParser
import top.deepcommunity.app.core.common.ARTIST_USERNAME
import top.deepcommunity.app.core.common.COMPANION_USERNAME
import top.deepcommunity.app.core.common.ARTIST_MESSAGE_TYPE
import top.deepcommunity.app.core.common.botMentionHandle
import top.deepcommunity.app.core.common.displayConfiguredBotMentions
import top.deepcommunity.app.ui.stickers.StickerPicker
import top.deepcommunity.app.ui.common.AnnouncementRail
import top.deepcommunity.app.ui.common.announcementDismissalKey
import top.deepcommunity.app.ui.common.rememberAnnouncementDismissal
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalConfiguration
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.designsystem.component.GlassComposer
import top.deepcommunity.app.core.designsystem.component.ImageViewerDialog
import top.deepcommunity.app.core.designsystem.component.ViewerMedia
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.theme.AccentLike
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.GroupCheckinStatusDto
import top.deepcommunity.app.data.model.GroupMemberDto
import top.deepcommunity.app.ui.chat.GroupRequestsBottomSheet
import top.deepcommunity.app.ui.profile.UserProfileBottomSheet

// 预设高频常用 Emoji
private val DEFAULT_EMOJIS = listOf(
    "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂", "🙂", "😉", "😊", "😇",
    "🥰", "😍", "🤩", "😘", "😗", "😚", "😋", "😛", "😜", "🤪", "😝", "🤑",
    "🤗", "🤭", "🤫", "🤔", "🤐", "🤨", "😐", "😑", "😶", "😏", "😒", "🙄",
    "😬", "🤥", "😌", "😔", "😪", "🤤", "😴", "😷", "🤒", "🤕", "🤢", "🤮",
    "🤧", "🥵", "🥶", "🥴", "😵", "🤯", "🤠", "🥳", "😎", "🤓", "🧐", "😕",
    "👍", "👎", "👊", "✊", "✌️", "👌", "🤌", "🤏", "👈", "👉", "👆", "👇",
    "✋", "🤚", "🖐️", "👋", "🤙", "💪", "🙏", "❤️", "🔥", "✨", "🌟", "🎉"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    lifecycle: Lifecycle,
    onBackClick: () -> Unit,
    onSearch: (String, Boolean) -> Unit = { _, _ -> },
    onGroupsChanged: () -> Unit = {},
    onPostClick: (String) -> Unit = {},
    viewModel: ChatViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val groupEntryLayout = uiState.isGroupChat || uiState.entryGroupHint
    val allowChatMotion = rememberThemeMotionAllowed()
    val landscapeChat = LocalTabletWindow.current.compactLandscape
    val wideChatMotion = LocalTabletWindow.current.medium || landscapeChat
    val focusSurface = MaterialTheme.colorScheme.background
    val focusVeil = remember(focusSurface) {
        Brush.verticalGradient(listOf(focusSurface.copy(alpha = .16f),
            focusSurface.copy(alpha = .31f), focusSurface.copy(alpha = .16f)))
    }
    val expressiveReply = allowChatMotion && LocalGlyphMotionEnabled.current
    var replyFocusId by remember(viewModel) { mutableStateOf<String?>(null) }
    var replyFocusRequest by remember(viewModel) { mutableStateOf(0) }
    var replyOrigin by remember(viewModel) { mutableStateOf<Rect?>(null) }
    var replyDestination by remember(viewModel) { mutableStateOf<Rect?>(null) }
    val replyMotionMemory = remember(viewModel) { ReplyArrivalMemory(uiState.arrivingMessageIds) }
    val focusMessage = uiState.replyingToMessage?.takeIf { expressiveReply && !it.isRecalled && it.id == replyFocusId }
    LaunchedEffect(uiState.arrivingMessageIds, expressiveReply, uiState.isLoading) {
        replyMotionMemory.observe(uiState.arrivingMessageIds, expressiveReply && !uiState.isLoading)
    }
    LaunchedEffect(uiState.replyingToMessage?.id, expressiveReply) {
        if (uiState.replyingToMessage == null || !expressiveReply) {
            replyFocusId = null
            replyOrigin = null
            replyDestination = null
        }
    }

    // Capture all row/key inputs together, not live uiState reads from inside a lazy measure.
    val snapshot = uiState
    val timeline = remember(snapshot.messages, snapshot.queuedMessages, snapshot.currentUserId,
        snapshot.hasMoreHistory, snapshot.isLoadingOlder, snapshot.viewingMentionHistory) { snapshot.renderTimeline() }
    val latestTimeline by rememberUpdatedState(timeline)
    // Lazy items and the draw pass must not individually subscribe to all ChatUiState
    // writes (each keystroke, composing region and transfer update included).
    val rowAccount = snapshot.currentUserId
    val rowIsGroup = snapshot.isGroupChat
    val rowArrivalIds = snapshot.arrivingMessageIds
    val rowLoading = snapshot.isLoading
    val rowLoadingOlder = snapshot.isLoadingOlder
    val rowActiveSendId = snapshot.activeSendId
    val rowCanAct = !snapshot.isSending && !snapshot.isUploadingImage
    DisposableEffect(lifecycle, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.setChatRouteActive(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> viewModel.setChatRouteActive(false)
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        viewModel.setChatRouteActive(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        onDispose {
            lifecycle.removeObserver(observer)
            viewModel.setChatRouteActive(false)
        }
    }
    val handoff = LocalSharedImageHandoff.current
    val target = handoff?.target as? SharedImageTarget.Chat
    val isImageDestination = handoff != null && target?.id == viewModel.convId
    val shareLifecycle by lifecycle.currentStateFlow.collectAsState()
    val groupAccessNotice = uiState.groupAccessNotice
    if (groupAccessNotice != null) {
        top.deepcommunity.app.ui.toolbox.ToolboxPageScaffold(title = "群聊", onBackClick = onBackClick) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(groupAccessNotice, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = viewModel::reloadChatHistory, enabled = !uiState.isLoading) {
                    Text(if (uiState.isLoading) "验证中…" else "重新验证")
                }
                if (isImageDestination && handoff != null && shareLifecycle.isAtLeast(Lifecycle.State.RESUMED)) {
                    TextButton(onClick = handoff.consume) { Text("取消分享图片") }
                }
            }
        }
        return
    }
    val showingSharedPreview = isImageDestination && shareLifecycle.isAtLeast(Lifecycle.State.RESUMED) && !uiState.isLoading
    if (handoff != null && target != null && showingSharedPreview) {
        SharedImageReview(
            handoff = handoff,
            title = "预览分享图片",
            description = if (uiState.photoDraft != null)
                "这段会话还有一张待发图片。现有预览不会被覆盖；可取消这次分享后先处理原图片。"
            else "图片只会加入当前会话的发送预览，不会自动发送。",
            confirmLabel = "加入发送预览",
            enabled = viewModel.canStageSharedChatPhoto(target.group),
            accept = { selected, owned -> viewModel.stageSharedChatPhoto(selected, target.group, owned) }
        )
    }
    val pickerState = rememberSaveableStateHolder()
    val pickerHeight = LocalConfiguration.current.screenHeightDp.dp
    var draftField by remember(viewModel) { mutableStateOf(TextFieldValue(uiState.inputText, TextRange(uiState.inputText.length))) }
    var composerFocused by remember(viewModel) { mutableStateOf(false) }
    // The local field updates immediately; collectAsState can be a frame behind
    // the synchronous ViewModel write. Compare against its current value.
    val currentDraft = viewModel.currentComposerText()
    val displayedDraft = if (draftField.text == currentDraft) draftField
        else TextFieldValue(currentDraft, TextRange(currentDraft.length))
    val keyboard = LocalSoftwareKeyboardController.current
    val trayInsets = chatTrayInsets()
    var trayHandoff by remember(viewModel) { mutableStateOf<ChatTrayHandoff>(ChatTrayHandoff.None) }
    val activeMention = remember(uiState.isGroupChat, uiState.showStickerPanel, displayedDraft, composerFocused) {
        if (uiState.isGroupChat && composerFocused && !uiState.showStickerPanel) {
            findMentionQuery(displayedDraft.text, displayedDraft.selection.start, displayedDraft.selection.end,
                displayedDraft.composition != null)
        } else null
    }
    LaunchedEffect(activeMention != null, viewModel) {
        if (activeMention != null) { viewModel.ensureGroupMembers(); viewModel.ensureArtistProfile() }
    }
    val mentionRepository = rememberChatMentionsRepository()
    val mentionGeneration by mentionRepository.sessionGeneration.collectAsState()
    val mentionAll = rememberMentionAllStatus(
        roomId = viewModel.convId.takeIf { uiState.isGroupChat },
        active = activeMention != null,
        eligible = mayOfferMentionAll(uiState.myRole, viewModel.siteChatRole),
        sessionKey = mentionGeneration,
        load = mentionRepository::getAllQuota
    )
    fun chooseMention(username: String) {
        val mention = activeMention ?: return
        replaceMention(displayedDraft.text, mention, username)?.let { result ->
            draftField = TextFieldValue(result.text, TextRange(result.cursor))
            viewModel.onInputTextChange(result.text)
            keyboard?.show()
        }
    }
    val mentionText = activeMention?.query.orEmpty()
    fun occupiedMentionNames(id: String) = uiState.groupMembers.filter { it.userId!=id }
        .flatMap { listOf(it.username,it.displayName) }
    val artistKnownName = remember(uiState.artistProfile,uiState.messages) {
        uiState.artistProfile?.takeIf { it.enabled }?.nickname
            ?: uiState.messages.asReversed().firstOrNull { it.senderUsername==ARTIST_USERNAME }?.senderNickname
    }
    val companionKnownName = remember(uiState.groupMembers,uiState.messages) {
        uiState.groupMembers.firstOrNull { it.username==COMPANION_USERNAME }?.nickname
            ?: uiState.messages.asReversed().firstOrNull { it.senderUsername==COMPANION_USERNAME }?.senderNickname
    }
    val mentionMatches = remember(activeMention != null, mentionText, uiState.groupMembers, uiState.currentUserId, uiState.artistProfile) {
        if (activeMention == null) return@remember emptyList()
        val members = uiState.groupMembers.asSequence()
            .filter { it.userId != uiState.currentUserId && it.username.isNotBlank() && it.username != ARTIST_USERNAME }
            .distinctBy { it.userId }.toList()
        val bots=members.filter { it.isBot || it.username==COMPANION_USERNAME }
        val humans=members.filterNot { it.isBot || it.username==COMPANION_USERNAME }
        fun matches(username:String,name:String)=mentionText.isEmpty()||username.contains(mentionText,true)||name.contains(mentionText,true)
        fun suggestion(member:GroupMemberDto)=MentionSuggestion(member.userId,member.username,member.displayName,member.finalAvatarUrl,
            mentionName=if(member.isBot||member.username==COMPANION_USERNAME) botMentionHandle(member.username,member.nickname,true,occupiedMentionNames(member.userId)) else member.username,
            subtitle=if(member.isBot||member.username==COMPANION_USERNAME) "AI 助手" else null)
        val suggestions=mutableListOf<MentionSuggestion>()
        suggestions.addAll(bots.filter { matches(it.username,it.displayName) }.map(::suggestion))
        val artist=uiState.artistProfile?.takeIf { it.enabled }
        val artistId=artist?.id; val artistUsername=artist?.username; val artistName=artist?.nickname
        if (artist!=null && artistId!=null && artistUsername==ARTIST_USERNAME && !artistName.isNullOrBlank() && matches(ARTIST_USERNAME,artistName)) {
            suggestions.add(MentionSuggestion(artistId,ARTIST_USERNAME,artistName,artist.finalAvatarUrl,
                mentionName=botMentionHandle(ARTIST_USERNAME,artistName,true,occupiedMentionNames(artistId)),
                subtitle=artist.hint))
        }
        suggestions.addAll(humans.filter { matches(it.username,it.displayName) }.sortedBy {
            if(it.username.startsWith(mentionText,true)) 0 else if(it.displayName.startsWith(mentionText,true)) 1 else 2
        }.take(40).map(::suggestion))
        suggestions.take(40)
    }
    val roomBadges = remember(uiState.showGroupBadges, uiState.groupMembers) {
        if (!uiState.showGroupBadges) emptyMap() else uiState.groupMembers.mapNotNull { member ->
            val label = member.badgeName?.trim()?.takeIf(String::isNotEmpty)
                ?: member.groupLevel?.takeIf { it > 0 }?.let { "群 Lv.$it" }
            label?.let { member.userId to it }
        }.toMap()
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    // Position the authoritative initial page before mounting/revealing its rows.
    // This is state-driven: an event emitted before navigation RESUMED is not lost.
    var timelinePrepared by rememberSaveable(viewModel.convId, uiState.timelineReset) { mutableStateOf(false) }
    var timelineReady by rememberSaveable(viewModel.convId, uiState.timelineReset) { mutableStateOf(false) }
    val entryMotion = LocalNavigationMotion.current
    val entryReveal = animateFloatAsState(if (timelineReady) 1f else 0f,
        tween(if (entryMotion) 190 else 0, easing = DeepMotion.glide), label = "chat-initial-page")
    LaunchedEffect(viewModel, uiState.timelineReset, uiState.isLoading, uiState.mentionToPosition) {
        if (uiState.isLoading || timelineReady) return@LaunchedEffect
        val loaded = viewModel.uiState.value
        if (!timelinePrepared) {
            val mentionIndex = loaded.mentionToPosition?.let { id ->
                loaded.messages.indexOfFirst { it.id == id }.takeIf { it >= 0 }
            }
            val row = chatEntryTargetRow(loaded.messages.size, loaded.unreadAtEntry,
                loaded.hasMoreHistory || loaded.isLoadingOlder, mentionIndex)
            if (row != null) listState.requestScrollToItem(row)
            timelinePrepared = true
        }
        // Mention positioning has its own measured-viewport effect and remains hidden
        // until it clears that guard. Ordinary entry only needs the first correct measure.
        if (loaded.mentionToPosition != null) return@LaunchedEffect
        if (loaded.messages.isNotEmpty()) {
            kotlinx.coroutines.withTimeoutOrNull(900) {
                snapshotFlow { listState.layoutInfo }.first { it.totalItemsCount > 0 && it.viewportSize.height > 0 }
            }
        }
        androidx.compose.runtime.withFrameNanos { }
        timelineReady = true
    }
    // Leave bandwidth and main-thread work to the initial timeline/animation first.
    var secondaryReady by remember(viewModel, uiState.timelineReset) { mutableStateOf(false) }
    LaunchedEffect(viewModel, lifecycle, timelineReady, uiState.isGroupChat) {
        if (timelineReady && uiState.isGroupChat) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(250)
            secondaryReady = true
            viewModel.refreshGroupCheckinOnResume()
            if (viewModel.uiState.value.showGroupBadges) viewModel.ensureGroupMembers()
        }
    }
    // Index visible keys once per viewport; each sticker observes only its own key.
    val visibleStickerKeys = remember(listState) {
        derivedStateOf<Set<Any>> {
            if (listState.isScrollInProgress) emptySet()
            else listState.layoutInfo.visibleItemsInfo.mapTo(HashSet()) { it.key }
        }
    }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val cardMode by CommunityCardPreferences.mode.collectAsState()
    LaunchedEffect(context.applicationContext) { CommunityCardPreferences.load(context.applicationContext) }
    val cardViewer: CommunityCardViewerViewModel = hiltViewModel()
    CommunityCardViewer(cardViewer, cardMode)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val composerHaptic = LocalHapticFeedback.current
    var showPrivateMenu by remember { mutableStateOf(false) }
    var showBlockConfirmDialog by remember { mutableStateOf(false) }
    var highlightedMsgId by remember(viewModel.convId) { mutableStateOf<String?>(null) }
    var quoteJump by remember(viewModel.convId) { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var liftedMessage by remember(viewModel.convId) { mutableStateOf<LiftedChatMessage?>(null) }
    var previewChatImageUrl by remember(viewModel.convId,uiState.currentUserId,uiState.viewerAccessGeneration) { mutableStateOf<String?>(null) }
    var previewChatMessageId by remember(viewModel.convId,uiState.currentUserId,uiState.viewerAccessGeneration) { mutableStateOf<String?>(null) }
    var previewChatAnchor by remember(viewModel.convId,uiState.currentUserId,uiState.viewerAccessGeneration) { mutableStateOf<(() -> Rect?)?>(null) }
    var showGroupRequestsSheet by remember { mutableStateOf(false) }
    var showAnnouncement by remember { mutableStateOf(false) }
    var showGroupGallery by remember(viewModel.convId, uiState.currentUserId) { mutableStateOf(false) }
    var showArtistReference by remember(viewModel.convId,uiState.currentUserId) { mutableStateOf(false) }
    val artistReferenceAvailable = uiState.isGroupChat && uiState.currentUserId != null &&
        uiState.groupAccessNotice == null && uiState.artistProfile?.let { it.enabled && it.intentEnabled && it.imageToImageEnabled } == true
    LaunchedEffect(viewModel.convId,uiState.isGroupChat,uiState.currentUserId,secondaryReady) {
        if(secondaryReady && uiState.isGroupChat && viewModel.convId == "0c47e3f2-9449-4da2-86be-57dd20b0fcc9") viewModel.ensureArtistProfile()
    }
    var socialPanel by remember(viewModel.convId,uiState.currentUserId,uiState.viewerAccessGeneration) { mutableStateOf<ChatSocialPanel?>(null) }
    var showGroupManagement by remember { mutableStateOf(false) }
    var showGroupLevels by remember(viewModel) { mutableStateOf(false) }
    var showGroupCheckinSettings by remember(viewModel) { mutableStateOf(false) }
    var showGroupBadgeSettings by remember(viewModel) { mutableStateOf(false) }
    val announcements = rememberGroupAnnouncements(viewModel.convId, viewModel.chatRepo, uiState.isGroupChat && (secondaryReady || showAnnouncement), lifecycle)
    val announcementState by announcements.state.collectAsState()
    val openAnnouncements: () -> Unit = { showAnnouncement = true }
    // Earlier unread entries are still in the history, not promoted back to
    // the banner after the most recent announcement is read.
    val latestAnnouncement = announcementState.items.firstOrNull()?.takeIf { uiState.isGroupChat && !it.isRead }
    val groupAnnouncementKey = remember(uiState.currentUserId, viewModel.convId, latestAnnouncement) {
        latestAnnouncement?.let { announcementDismissalKey(
            uiState.currentUserId, "group:${viewModel.convId}", it.id, it.createdAt, null, it.content
        ) }
    }
    val (groupAnnouncementHidden, hideGroupAnnouncement) = rememberAnnouncementDismissal(groupAnnouncementKey)
    val historyActions = rememberNativeChatHistoryActions(
        viewModel.convId, viewModel.chatRepo, uiState.isGroupChat, uiState.currentUserId,
        draft = { viewModel.uiState.value.inputText },
        onRestore = viewModel::restoreRecalledDraft,
        onCleared = viewModel::onDirectHistoryCleared,
        onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
    )
    var selectedChatUserId by remember { mutableStateOf<String?>(null) }
    var selectedChatUsername by remember { mutableStateOf<String?>(null) }
    var showDailyFortuneDialog by remember { mutableStateOf(false) }
    var showIdiomChainSheet by remember { mutableStateOf(false) }
    var showFeihuaSheet by remember { mutableStateOf(false) }
    // Chat route memory only: do not put unsent game text in SavedState or a disk cache.
    var savedGameResume by remember(viewModel.convId, uiState.currentUserId, uiState.isGroupChat) {
        mutableStateOf<ScopedGroupGameResume?>(null)
    }
    var openingGameResume by remember(viewModel.convId, uiState.currentUserId, uiState.isGroupChat) {
        mutableStateOf<GroupGameResumePoint?>(null)
    }
    var showDrawGuessSheet by remember(viewModel.convId, uiState.currentUserId) { mutableStateOf(false) }
    var showUndercoverSheet by remember(viewModel.convId, uiState.currentUserId) { mutableStateOf(false) }
    val gameToResume = savedGameResume?.takeIf {
        it.belongsTo(uiState.currentUserId, viewModel.convId, uiState.isGroupChat)
    }
    fun returnFromGame(point: GroupGameResumePoint) {
        // Drop callbacks that cross a room/account change during sheet exit.
        val latestAccount = viewModel.uiState.value.currentUserId
        if (latestAccount == uiState.currentUserId && viewModel.uiState.value.isGroupChat) {
            savedGameResume = scopedGroupGameResume(latestAccount, viewModel.convId, point)
        }
        openingGameResume = null
        showUndercoverSheet = false
        showDrawGuessSheet = false
    }
    var showGroupPollSheet by remember { mutableStateOf(false) }
    var showGroupActivities by remember(viewModel.convId) { mutableStateOf(false) }
    val groupGameHints = rememberGroupGameHints(
        viewModel.convId, viewModel.chatRepo, lifecycle,
        enabled = secondaryReady && uiState.isGroupChat && uiState.groupAccessNotice == null,
        readingGame = showUndercoverSheet || showDrawGuessSheet,
    )

    // The system picker only stages a local preview; the preview's primary
    // action is the sole route to a network upload and a durable outbox entry.
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(viewModel::stageChatPhoto) }
    val chooseChatPhoto: () -> Unit = {
        keyboard?.hide()
        runCatching { imagePickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        ) }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("暂时无法打开系统相册") }
        }
    }

    var unreadNewCount by remember(viewModel) { mutableIntStateOf(0) }

    // The history affordance occupies a lazy item but isn't a message.
    fun messageRow(index: Int) = messageIndex(index, uiState.hasMoreHistory || uiState.isLoadingOlder)

    // 判定用户是否正严格停留在列表最底部（没有向上翻看，且当前手势未在滑动）
    val isStrictlyAtBottom by remember {
        derivedStateOf {
            !listState.canScrollForward && !listState.isScrollInProgress
        }
    }

    val currentTimelineEdge by rememberUpdatedState(timeline.edge)
    LaunchedEffect(viewModel, listState, lifecycle, uiState.timelineReset, "composer-viewport-anchor") {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val anchor = ChatViewportAnchor()
            snapshotFlow {
                val layout = listState.layoutInfo
                val edge = currentTimelineEdge
                val stable = timelineReady && !uiState.isLoading && !uiState.isJumpingToUnread &&
                    !uiState.viewingMentionHistory && uiState.mentionToPosition == null &&
                    layout.totalItemsCount == edge.renderedCount
                ChatViewportSample(
                    measuredHeight = layout.viewportSize.height,
                    renderedCount = layout.totalItemsCount,
                    tailKey = edge.tailKey.takeIf { stable },
                    atEnd = !listState.canScrollForward,
                    scrolling = listState.isScrollInProgress
                )
            }.collect { frame ->
                if (anchor.update(frame) && !listState.isScrollInProgress) {
                    val edge = latestTimeline.edgeFor(viewModel.uiState.value)
                    if (edge.tailKey == frame.tailKey && edge.renderedCount == frame.renderedCount) {
                        listState.requestScrollToItem(frame.renderedCount - 1)
                    }
                }
            }
        }
    }

    // 当用户手动滑回最底部时，自动清除未读新消息提示计数
    LaunchedEffect(isStrictlyAtBottom) {
        if (isStrictlyAtBottom) {
            unreadNewCount = 0
        }
    }

    // Confirm only a visible latest message in the resumed chat. Loading
    // history, reading older messages or receiving events behind another
    // screen must not silently clear new private/group messages.
    LaunchedEffect(viewModel, lifecycle, listState, uiState.timelineReset) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                // History readers are not at the tail; a new message can still
                // notify. Only a resumed view of this exact group is suppressed.
                snapshotFlow {
                    val latest = latestTimeline
                    val newest = latest.messages.lastOrNull()
                    uiState.isGroupChat && timelineReady && !uiState.isLoading && isStrictlyAtBottom &&
                        !uiState.viewingMentionHistory && uiState.mentionToPosition == null &&
                        uiState.realtimeSync == ChatRealtimeSync.Idle && uiState.photoDraft == null &&
                        (newest == null || listState.layoutInfo.visibleItemsInfo.any { it.key == latest.messageKey(newest) })
                }
                    .collect { viewModel.setGroupAlertFocus(it) }
            } finally {
                viewModel.setGroupAlertFocus(false)
            }
        }
    }
    LaunchedEffect(viewModel, listState, lifecycle, uiState.timelineReset, "acknowledge-visible") {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow {
                val latest = latestTimeline
                val newest = latest.messages.lastOrNull()
                newest?.takeIf { last ->
                    timelineReady && isStrictlyAtBottom && !uiState.isLoading &&
                        !uiState.viewingMentionHistory && uiState.mentionToPosition == null &&
                        uiState.realtimeSync == ChatRealtimeSync.Idle && uiState.photoDraft == null &&
                        listState.layoutInfo.visibleItemsInfo.any {
                            it.key == latest.messageKey(last)
                        }
                }?.id
            }.conflate().collect { id ->
                if (id != null) {
                    viewModel.confirmVisibleTail(id)
                    delay(500) // conflate a busy thread without polling
                }
            }
        }
    }

    LaunchedEffect(viewModel, lifecycle, uiState.mentionToPosition, timelinePrepared) {
        val id = uiState.mentionToPosition ?: return@LaunchedEffect
        if (!timelinePrepared) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val state = viewModel.uiState.value
            if (state.mentionToPosition != id) return@repeatOnLifecycle
            val index = state.messages.indexOfFirst { it.id == id }
            if (index >= 0 && !state.messages[index].isRecalled) {
                val row = messageIndex(index, state.hasMoreHistory || state.isLoadingOlder)
                val height = snapshotFlow { listState.layoutInfo }
                    .first { it.totalItemsCount > row && it.viewportSize.height > 0 }.viewportSize.height
                listState.scrollToItem(row, scrollOffset = -(height * 0.40f).toInt())
                highlightedMsgId = id
                // Keep the positioning guard up while the new viewport is committed.
                androidx.compose.runtime.withFrameNanos { }
            }
            viewModel.mentionPositioned(id)
        }
    }
    LaunchedEffect(viewModel, highlightedMsgId, uiState.mentionToPosition) {
        val id = highlightedMsgId ?: return@LaunchedEffect
        if (uiState.mentionToPosition == null) {
            delay(1_550)
            if (highlightedMsgId == id) highlightedMsgId = null
        }
    }
    LaunchedEffect(viewModel, uiState.mentionUnavailable) {
        if (uiState.mentionUnavailable) snackbarHostState.showSnackbar("找不到这条 @我 消息，已打开群聊")
    }

    LaunchedEffect(viewModel, uiState.timelineReset) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is ChatEvent.ShowToast -> launch { snackbarHostState.showSnackbar(event.message) }
                is ChatEvent.ScrollToBottom -> {
                    if (uiState.messages.isNotEmpty()) {
                        listState.animateScrollToItem(messageRow(uiState.messages.lastIndex))
                    }
                }
                is ChatEvent.ScrollToIndex -> {
                    if (event.index in uiState.messages.indices) {
                        listState.animateScrollToItem(messageRow(event.index))
                    }
                }
                is ChatEvent.InitialScrollToBottom -> Unit // Entry is driven by timelinePrepared above.
                is ChatEvent.TimelineGrew -> {
                    val state = viewModel.uiState.value
                    val edge = state.timelineEdge()
                    val layout = listState.layoutInfo
                    val oldTail = layout.visibleItemsInfo.lastOrNull { it.key == event.previousTailKey }
                    val follows = timelineReady && !state.isLoading && !state.isJumpingToUnread &&
                        !state.viewingMentionHistory && state.mentionToPosition == null && shouldFollowChatArrival(
                        scrolling = listState.isScrollInProgress,
                        atPhysicalEnd = !listState.canScrollForward,
                        oldTailKey = event.previousTailKey,
                        renderedOldTailEnd = oldTail?.let { it.offset + it.size },
                        viewportContentEnd = layout.viewportEndOffset - layout.afterContentPadding,
                        layoutEmpty = layout.totalItemsCount == 0,
                    )
                    if (follows && edge.renderedCount > 0) {
                        // Schedule the final position for the next measure, not an animation that
                        // competes with the incoming row or chases the tail in multiple steps.
                        if (listState.canScrollForward || layout.totalItemsCount != edge.renderedCount) {
                            listState.requestScrollToItem(edge.renderedCount - 1)
                        }
                        unreadNewCount = 0
                    } else if (event.incomingCount > 0) {
                        unreadNewCount = (unreadNewCount + event.incomingCount).coerceAtMost(9_999)
                    }
                }
                // Stable message keys retain the visible anchor when history is prepended.
            }
        }
    }

    fun returnToLatest() {
        if (uiState.viewingMentionHistory) {
            viewModel.showLatestFromMention()
            return
        }
        scope.launch {
            val target = viewModel.uiState.value.timelineEdge().renderedCount - 1
            if (target < 0) return@launch
            if (allowChatMotion && target - listState.firstVisibleItemIndex <= 12 &&
                listState.layoutInfo.totalItemsCount > target) {
                listState.animateScrollToItem(target)
            } else {
                listState.requestScrollToItem(target)
            }
            unreadNewCount = 0
        }
    }

    // 往上滑动自动触发加载更早历史消息
    val shouldLoadOlder by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex <= 2 && listState.isScrollInProgress
        }
    }
    LaunchedEffect(shouldLoadOlder) {
        if (shouldLoadOlder && timelineReady && !uiState.isLoading && !uiState.isJumpingToUnread && uiState.messages.isNotEmpty()) {
            viewModel.loadOlderHistory()
        }
    }
    val stickerPanel: @Composable (Boolean) -> Unit = { fillPanel ->
                    Box(Modifier.padding(horizontal = if (fillPanel) 4.dp else 12.dp)
                .then(if (fillPanel) Modifier.fillMaxSize() else Modifier)) {
                        StickerPicker(
                            windowHeight = pickerHeight,
                            // Reply/banner changes must not retarget the picker.
                            // The tray also obeys the available parent constraints.
                            reserve = if (fillPanel) 0.dp else if (uiState.isGroupChat) 274.dp else 218.dp,
                            fillPanel = fillPanel,
                            pickerState = pickerState, emoji = DEFAULT_EMOJIS, shelf = viewModel.stickerShelf,
                            selectedTab = uiState.stickerTab,
                            onTabChange = viewModel::setStickerTab,
                            onEmojiClick = { emoji ->
                                if (viewModel.uiState.value.showStickerPanel) {
                                    val text = viewModel.uiState.value.inputText
                                    val range = if (draftField.text == text) draftField.selection else TextRange(text.length)
                                    val edit = insertCommentEmoji(text, range.start, range.end, emoji)
                                    viewModel.onInputTextChange(edit.text)
                                    if (viewModel.uiState.value.inputText == edit.text) {
                                        draftField = TextFieldValue(edit.text, TextRange(edit.cursor))
                                        composerHaptic.givePulse(Pulse.Tick)
                                    }
                                }
                            },
                            official = uiState.officialStickers,
                            officialLoading = uiState.loadingOfficial || (!uiState.officialLoaded && uiState.officialError == null),
                            officialError = uiState.officialError,
                            retryOfficial = { viewModel.loadOfficialStickers(refresh = true) },
                            onStickerClick = {
                                composerHaptic.givePulse(Pulse.Selection)
                                viewModel.sendSticker(it)
                            }
                        )
                    }
    }
    val messageScene = if (!uiState.viewingMentionHistory) rememberDockBackdrop() else null
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        GlassBackButton(onClick = onBackClick)
                        Text(
                            text = uiState.chatTitle,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    TabletMasterToggleButton()
                    GlassIconButton(liveGlass = true, enabled = !uiState.isLoading, onClick = { onSearch(viewModel.convId, uiState.isGroupChat) }) {
                        Icon(Icons.Default.Search, contentDescription = "查找聊天记录")
                    }
                    if (groupEntryLayout) {
                        GlassIconButton(liveGlass = true, enabled = uiState.isGroupChat && !uiState.isLoading && uiState.currentUserId != null, onClick = { showGroupGallery = true }) {
                            Icon(Icons.Outlined.Image, contentDescription = "群图片图库")
                        }
                        GlassIconButton(liveGlass = true, enabled = uiState.isGroupChat && !uiState.isLoading, onClick = openAnnouncements) {
                            Icon(Icons.Outlined.Campaign, contentDescription = "打开群公告")
                        }
                        GlassIconButton(liveGlass = true, enabled = uiState.isGroupChat && !uiState.isLoading, onClick = { viewModel.toggleGroupInfoSheet(true) }) {
                            Icon(
                                imageVector = Icons.Default.Group,
                                contentDescription = "群信息",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    } else if (!uiState.isLoading) {
                        Box {
                            GlassIconButton(liveGlass = true, onClick = { showPrivateMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "更多",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            GlassContextMenu(
                                expanded = showPrivateMenu,
                                onDismissRequest = { showPrivateMenu = false },
                                title = "会话操作"
                            ) {
                                if (!uiState.isLoading && uiState.currentUserId != null) {
                                    GlassContextAction(text="会话手册",icon={Icon(Icons.Outlined.Article,null,Modifier.size(18.dp))},onClick={showPrivateMenu=false;socialPanel=ChatSocialPanel.Notebook()})
                                    GlassContextAction(
                                        text = "清空我的聊天记录",
                                        icon = { Icon(Icons.Default.Undo, null, Modifier.size(18.dp)) },
                                        destructive = true,
                                        onClick = { showPrivateMenu = false; historyActions.requestClear() }
                                    )
                                }
                                GlassContextAction(
                                    text = "加入黑名单 / 屏蔽消息",
                                    icon = { Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    destructive = true,
                                    onClick = {
                                        showPrivateMenu = false
                                        showBlockConfirmDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
                var lastBanner by remember(viewModel) { mutableStateOf(latestAnnouncement) }
                if (latestAnnouncement != null) SideEffect { lastBanner = latestAnnouncement }
                AnimatedVisibility(
                    visible = groupAnnouncementKey != null && !groupAnnouncementHidden && latestAnnouncement != null,
                    enter = fadeIn(tween(if (allowChatMotion) 200 else 0, easing = DeepMotion.glide)) +
                        expandVertically(tween(if (allowChatMotion) 260 else 0, easing = DeepMotion.glide)),
                    exit = fadeOut(tween(if (allowChatMotion) 150 else 0, easing = DeepMotion.glide)) +
                        shrinkVertically(tween(if (allowChatMotion) 210 else 0, easing = DeepMotion.glide))
                ) {
                    val banner = latestAnnouncement ?: lastBanner
                    if (banner != null && uiState.isGroupChat) AnnouncementRail(
                        "群公告",
                        banner.content.lineSequence().firstOrNull { it.isNotBlank() }
                            ?.trimStart('#', ' ').orEmpty(),
                        onOpen = openAnnouncements, onHide = hideGroupAnnouncement
                    )
                }
            }
        },
        bottomBar = {
            if (uiState.viewingMentionHistory) {
                Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
                    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("正在查看历史消息", modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = viewModel::showLatestFromMention) { Text("回到最新") }
                    }
                }
            } else Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                // 引用回复预览横条（智能折叠图片路径，绝不裸露原始地址）
                // Keep the old quote during its exit instead of removing its
                // content first; the bottom input keeps its own focus and draft.
                val reply = uiState.replyingToMessage
                var outgoingReply by remember(viewModel) { mutableStateOf(reply) }
                if (reply != null) SideEffect { outgoingReply = reply }
                AnimatedVisibility(
                    visible = reply != null,
                    enter = fadeIn(tween(if (allowChatMotion) 225 else 0, easing = DeepMotion.glide)) +
                        expandVertically(tween(if (allowChatMotion) 290 else 0, easing = DeepMotion.glide), expandFrom = Alignment.Bottom),
                    exit = fadeOut(tween(if (allowChatMotion) 185 else 0, easing = DeepMotion.glide)) +
                        shrinkVertically(tween(if (allowChatMotion) 250 else 0, easing = DeepMotion.glide), shrinkTowards = Alignment.Bottom)
                ) {
                    val replyMsg = reply ?: outgoingReply
                    if (replyMsg != null) {
                        val parsed = remember(replyMsg) {
                            ChatContentParser.parse(replyMsg.content, replyMsg.msgType)
                        }
                        // Reply to the selected message, not to its own parent.
                        val replySnippetText = remember(replyMsg) {
                            parsed.envelope?.preview ?: ChatContentParser.formatReplySnippet(null, replyMsg.content)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .then(if (focusMessage != null) Modifier.onGloballyPositioned {
                                    replyDestination = it.boundsInRoot()
                                } else Modifier)
                                .background(DeepTheme.extended.surfaceElevated, RoundedCornerShape(20.dp))
                                .padding(start = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Reply,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                if (parsed.imageUrls.isNotEmpty()) {
                                    val firstThumb = ChatContentParser.toFullImageUrl(parsed.imageUrls.first())
                                    AsyncImage(
                                        model = timelineMediaUrl(firstThumb,replyMsg.msgType=="sticker"),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = "回复 @${replyMsg.displayName}: $replySnippetText",
                                    fontSize = 12.sp,
                                    color = DeepTheme.extended.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            GlassIconButton(
                                onClick = { viewModel.setReplyMessage(null) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "取消回复",
                                    tint = DeepTheme.extended.textTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Keep common actions in place and make every other activity discoverable.
                if (uiState.isGroupChat) {
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp)) {
                        val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                        val iconOnly = landscapeChat || groupComposerIconOnly(maxWidth.value, fontScale, gameToResume != null, artistReferenceAvailable)
                        val resumeIconOnly = iconOnly && (maxWidth < 340.dp || fontScale > 1.32f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val checkinAction = quickGroupCheckinStatus(uiState.groupCheckinStatus)
                            val checkinBusy = uiState.isRunningQuickCheckin && checkinAction.label != "已签到"
                            GroupActionChip(
                                control = GroupControl.Calendar,
                                label = if (checkinBusy) "签到中" else checkinAction.label,
                                showLabel = !iconOnly, loading = checkinBusy,
                                detail = if (checkinBusy) "正在核实群签到状态"
                                    else (checkinAction as? QuickGroupCheckin.Blocked)?.reason,
                                signed = checkinAction.label == "已签到",
                                checkinReceipt = uiState.groupCheckinReceipt,
                                tapFeedback = false, onClick = viewModel::runGroupQuickCheckin,
                            )
                            GroupActionChip(
                                control = GroupControl.Dice, label = "掷骰子",
                                showLabel = !iconOnly, loading = uiState.isRollingDice,
                                onClick = { viewModel.rollDice() },
                            )
                            if (artistReferenceAvailable) {
                                GroupActionChip(
                                    control = GroupControl.Reference,
                                    label = "以图生图",
                                    showLabel = !iconOnly,
                                    loading = uiState.isUploadingImage || uiState.isSending,
                                    detail = if (uiState.isUploadingImage) "正在上传图片"
                                        else if (uiState.isSending) "正在发送消息" else "选择参考图并描述修改要求",
                                    onClick = { keyboard?.hide(); showArtistReference = true },
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            val activeGame = groupGameHints.firstOrNull()
                            if (gameToResume != null) {
                                val label = when (gameToResume.point.kind) {
                                    GroupGameResumeKind.Undercover -> "继续游戏：谁是卧底"
                                    GroupGameResumeKind.DrawGuess -> "继续游戏：你画我猜"
                                }
                                GlassChoicePill(
                                    selected = null, emphasized = true, commandStrip = true,
                                    onClick = {
                                        val point = gameToResume.point
                                        keyboard?.hide()
                                        savedGameResume = null
                                        openingGameResume = point
                                        showUndercoverSheet = point.kind == GroupGameResumeKind.Undercover
                                        showDrawGuessSheet = point.kind == GroupGameResumeKind.DrawGuess
                                    },
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = label, modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary)
                                    if (!resumeIconOnly) Text(if (iconOnly) "续玩" else "继续游戏", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                            }
                            val compactInteraction = iconOnly
                            GlassChoicePill(selected = null, emphasized = showGroupActivities || activeGame != null,
                                commandStrip = true,
                                modifier = if (compactInteraction) Modifier.semantics { contentDescription = "群互动" } else Modifier,
                                onClick = { showGroupActivities = true }) {
                                Box(Modifier.size(19.dp)) {
                                    GroupControlGlyph(GroupControl.Games, MaterialTheme.colorScheme.primary, Modifier.matchParentSize())
                                    if (activeGame != null) Box(Modifier.align(Alignment.TopEnd).size(5.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape))
                                }
                                if (!compactInteraction) Box(contentAlignment = Alignment.CenterStart) {
                                    Text("群互动", style = MaterialTheme.typography.labelMedium, maxLines = 1,
                                        modifier = Modifier.graphicsLayer { alpha = 0f }
                                            .semantics { hideFromAccessibility() })
                                    Crossfade(activeGame?.label ?: "群互动",
                                        animationSpec = tween(if (allowChatMotion) 185 else 0),
                                        label = "group-game-hint") { label ->
                                        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                                            modifier = Modifier.semantics {
                                                if (activeGame != null) stateDescription = activeGame.detail
                                            })
                                    }
                                }
                            }
                        }
                    }
                } else if (groupEntryLayout) {
                    // Match the normal group command-strip height while membership/history load.
                    Spacer(Modifier.height(48.dp))
                }

                GroupMentionPicker(
                    expanded = activeMention != null && trayHandoff != ChatTrayHandoff.ToIme,
                    query = mentionText,
                    suggestions = mentionMatches,
                    loading = uiState.isLoadingGroupMembers || (!uiState.groupMembersReady && !uiState.groupMembersError),
                    error = "成员加载失败，点此重试".takeIf { uiState.groupMembersError && !uiState.groupMembersReady },
                    onRetry = viewModel::loadGroupMembers,
                    onSelect = { member -> chooseMention(member.mentionName) },
                    mentionAll = mentionAll.status,
                    onSelectAll = { if (mentionAll.status is MentionAllStatus.Available) chooseMention(MENTION_ALL_NAME) },
                    onRetryAll = mentionAll.retry
                )
                GlassComposer(
                    backdrop = messageScene,
                    text = uiState.inputText,
                    onTextChange = viewModel::onInputTextChange,
                    hint = if (focusMessage != null) "回复…" else "发送消息…",
                    focusRequest = replyFocusRequest,
                    panelOpen = uiState.showStickerPanel,
                    onPanelChange = { open ->
                        if (open != viewModel.uiState.value.showStickerPanel) {
                            trayHandoff = if (landscapeChat) {
                                if (open) keyboard?.hide()
                                ChatTrayHandoff.None
                            } else if (open) {
                                val ime = trayInsets.current()
                                keyboard?.hide()
                                if (ime > 0) ChatTrayHandoff.FromIme(ime) else ChatTrayHandoff.None
                            } else if (trayHandoff == ChatTrayHandoff.ToIme) ChatTrayHandoff.ToIme else ChatTrayHandoff.None
                            viewModel.toggleStickerPanel(open)
                        }
                    },
                    onAttach = chooseChatPhoto,
                    uploading = uiState.isUploadingImage,
                    sending = uiState.isSending,
                    onSend = viewModel::sendMessage,
                    textFieldValue = displayedDraft,
                    onTextFieldValueChange = { field ->
                        draftField = field
                        if (field.text != viewModel.uiState.value.inputText) viewModel.onInputTextChange(field.text)
                    },
                    onEditingChange = { composerFocused = it },
                    onKeyboardRequested = {
                        if (viewModel.uiState.value.showStickerPanel && !landscapeChat) trayHandoff = ChatTrayHandoff.ToIme
                    },
                    dismissOnDownDrag = true
                )

                if (!landscapeChat) ChatComposerTray(
                    open = uiState.showStickerPanel,
                    handoff = trayHandoff,
                    insets = trayInsets,
                    onHandoffFinished = { if (trayHandoff == ChatTrayHandoff.ToIme) trayHandoff = ChatTrayHandoff.None }
                ) {
                    stickerPanel(false)
                }
            }
        }
    ) { paddingValues ->
        Box(Modifier.fillMaxSize()) {
        ChatRealtimeSurface(
            status = uiState.realtimeSync,
            onResume = viewModel::resumeChatCatchup,
            onReload = viewModel::reloadChatHistory,
            preferUnread = !uiState.viewingMentionHistory && uiState.mentionToPosition == null && uiState.unreadAtEntry > 0,
            modifier = Modifier.fillMaxSize().dockSource(messageScene).communityCanvas().padding(paddingValues)
                .then(if (focusMessage != null) {
                    if (wideChatMotion) Modifier.drawWithContent {
                        drawContent()
                        drawRect(focusVeil)
                    } else Modifier.blur(10.dp)
                } else Modifier),
            unread = {
                val unreadTouch = remember { MutableInteractionSource() }
                val dismissUnreadTouch = remember { MutableInteractionSource() }
                val unreadInk = rememberMicroIconPress(unreadTouch)
                val dismissUnreadInk = rememberMicroIconPress(dismissUnreadTouch)
                // 顶部未读定位悬浮胶囊 (对齐 Web 端 jumpToUnread)
                AnimatedVisibility(
                    visible = timelineReady && !uiState.viewingMentionHistory && uiState.mentionToPosition == null && uiState.unreadAtEntry > 0,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Row(
                        modifier = Modifier
                            .shadow(8.dp, RoundedCornerShape(20.dp), spotColor = Color.Black.copy(alpha = 0.25f))
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(interactionSource = unreadTouch, indication = null) { viewModel.jumpToUnread() }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MicroIcon(Icons.Outlined.ArrowUpward, "定位到未读", Modifier.size(14.dp), MaterialTheme.colorScheme.onPrimary, unreadInk)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.isJumpingToUnread) "正在加载未读消息…" else "${uiState.unreadAtEntry} 条未读 · 回到上次位置",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable(interactionSource = dismissUnreadTouch, indication = null) { viewModel.dismissUnreadBanner() },
                            contentAlignment = Alignment.Center
                        ) {
                            MicroIcon(Icons.Default.Close, "关闭提示", Modifier.size(12.dp), MaterialTheme.colorScheme.onPrimary, dismissUnreadInk)
                        }
                    }
                }
            }
        ) {
            if (timelinePrepared) LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().drawWithContent {
                    if (timelineReady && !rowLoading) {
                        drawContent()
                        // Draw a small, fading themed veil rather than cross-fading two
                        // entire lazy timelines/allocating a full-screen blur texture.
                        if (entryReveal.value < 1f) drawRect(focusSurface.copy(alpha = 1f - entryReveal.value))
                    }
                }.viewportEdgeFeather(
                    topDepth = 50.dp,
                    showTop = { listState.canScrollBackward },
                    bottomDepth = 54.dp,
                    showBottom = { listState.canScrollForward },
                ),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp,
                    bottom = if (uiState.viewingMentionHistory) 220.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 顶部历史消息加载指示器 / 按钮 (对齐 Web 端)
                if (timeline.historyHeader) {
                    item(key = "history", contentType = "history") {
                        Box(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TextButton(
                                onClick = { viewModel.loadOlderHistory() },
                                enabled = !rowLoadingOlder
                            ) {
                                Text(
                                    text = if (rowLoadingOlder) "正在加载更早的消息…" else "加载更早的消息",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }

                chatTimelineItems(timeline, message = { msg ->
                    val isMe = msg.senderId == rowAccount
                    val replyReveal = expressiveReply && !isMe && !msg.isRecalled &&
                        msg.effectiveReplyId != null && replyMotionMemory.shouldPlay(msg.id)
                    val rowMotion = rememberReplyArrivalModifier(msg.id, replyReveal, isMe, replyMotionMemory)
                    val sourceBounds = if (expressiveReply) remember(msg.id) { ChatRowBounds() } else null
                    val collectionId=remember(msg.content,msg.isRecalled){socialCollectionId(msg.content).takeUnless{msg.isRecalled}}
                    val visibleMessage=remember(msg,rowIsGroup,artistKnownName,companionKnownName,collectionId) {
                        if(collectionId!=null)msg.copy(content="消息合集") else if(!rowIsGroup) msg else {
                            val body=if(msg.msgType=="text")displayConfiguredBotMentions(msg.content,artistKnownName,companionKnownName) else msg.content
                            val quote=displayConfiguredBotMentions(msg.replySnippet,artistKnownName,companionKnownName)
                            if(body==msg.content && quote==msg.replySnippet) msg else msg.copy(content=body,replySnippet=quote)
                        }
                    }
                    Column((if (!replyReveal && allowChatMotion && msg.id in rowArrivalIds)
                        Modifier.animateItem(fadeInSpec = tween(220, easing = DeepMotion.glide), placementSpec = null, fadeOutSpec = null)
                    else Modifier).then(rowMotion)) {
                    ChatMessageBubble(
                        message = visibleMessage,
                        rowKey = timeline.messageKey(msg),
                        communityCardMode = cardMode,
                        onIdentityCard = cardViewer::open,
                        onLiftedMenu = if (expressiveReply) ({ liftedMessage = it }) else null,
                        gestureBounds = sourceBounds,
                        listState = listState,
                        visibleStickerKeys = visibleStickerKeys,
                        isMe = isMe,
                        isGroup = rowIsGroup,
                        groupBadge = roomBadges[msg.senderId],
                        onReedit = if (historyActions.canReedit(msg)) ({ historyActions.reedit(msg) }) else null,
                        isHighlighted = (msg.id == highlightedMsgId),
                        onAvatarLongClick = {
                            // 长按头像快捷 @该成员（优先取系统的唯一用户名 username，绝不显示长串 UUID）
                            val canonical = msg.senderUsername?.takeIf { it.isNotBlank() }
                                ?: msg.sender?.username?.takeIf { it.isNotBlank() }
                                ?: msg.displayName.takeIf { it.isNotBlank() && it != "用户" }
                                ?: ""
                            val name=when(canonical){ARTIST_USERNAME->artistKnownName?:msg.displayName;COMPANION_USERNAME->companionKnownName?:msg.displayName;else->msg.displayName}
                            val member=uiState.groupMembers.firstOrNull { it.userId==msg.senderId }
                            val atUsername=botMentionHandle(canonical,name,member?.isBot==true,occupiedMentionNames(msg.senderId))
                            if(atUsername.isNotBlank()) viewModel.appendText("@$atUsername ")
                        },
                        onQuoteClick = { replyId ->
                            val targetIndex = uiState.messages.indexOfFirst { it.id == replyId }
                            if (targetIndex != -1) {
                                quoteJump?.cancel()
                                highlightedMsgId = null
                                quoteJump = scope.launch {
                                    val target = messageRow(targetIndex)
                                    val layout = listState.layoutInfo
                                    val row = layout.visibleItemsInfo.firstOrNull { it.index == target }
                                    val alreadyVisible = row != null && row.offset >= layout.viewportStartOffset &&
                                        row.offset + row.size <= layout.viewportEndOffset
                                    if (!alreadyVisible) {
                                        val near = layout.visibleItemsInfo.any { kotlin.math.abs(it.index - target) <= 3 }
                                        if (allowChatMotion && near) listState.animateScrollToItem(target)
                                        else listState.scrollToItem(target)
                                    }
                                    highlightedMsgId = replyId
                                    delay(1350)
                                    highlightedMsgId = null
                                }
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar("被回复的消息较早，请向上滑动查看")
                                }
                            }
                        },
                        onReplyClick = {
                            if (expressiveReply) {
                                replyOrigin = sourceBounds?.current()
                                replyDestination = null
                                replyFocusId = msg.id
                            }
                            if (viewModel.uiState.value.showStickerPanel) {
                                trayHandoff = ChatTrayHandoff.ToIme
                                viewModel.toggleStickerPanel(false)
                            }
                            viewModel.setReplyMessage(msg)
                            replyFocusRequest++
                        },
                        onRecallClick = { viewModel.recallMessage(msg) },
                        canRecall = viewModel.canRecallSocial(msg),
                        onDiscussion = { socialPanel=ChatSocialPanel.Thread(msg.id) },
                        onHighlight = if (viewModel.canCurateGroup() && !msg.isRecalled &&
                            runCatching { java.util.UUID.fromString(msg.id) }.isSuccess)
                            ({ socialPanel = ChatSocialPanel.Highlight(msg.id) }) else null,
                        onNotebook = { socialPanel=ChatSocialPanel.Notebook(focus=msg.id) },
                        onCopyClick = { copyText ->
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("聊天消息", copyText)
                            if (Build.VERSION.SDK_INT >= 33) {
                                // The system confirms the copy without showing the conversation text.
                                clip.description.extras = PersistableBundle().apply {
                                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                                }
                            }
                            clipboard.setPrimaryClip(clip)
                            if (Build.VERSION.SDK_INT < 33) {
                                scope.launch { snackbarHostState.showSnackbar("已复制到剪贴板") }
                            }
                        },
                        onImageClick = { url, anchor ->
                            previewChatAnchor = if (expressiveReply) anchor else null
                            previewChatMessageId = msg.id
                            previewChatImageUrl = url
                        },
                        onPostClick = onPostClick,
                        onCollectSticker = viewModel::collectSticker,
                        onChainClick = { showIdiomChainSheet = true },
                        onFeihuaClick = { showFeihuaSheet = true },
                        onFortuneClick = { showDailyFortuneDialog = true },
                        onPollClick = { showGroupPollSheet = true },
                        onUserClick = { uName, uId ->
                            selectedChatUsername = uName
                            selectedChatUserId = uId
                        }
                    )
                    if(!msg.isRecalled){
                        val parent=msg.threadParentId
                        val count=msg.threadReplyCount ?: 0
                        if(rowIsGroup && (parent!=null || count>0)) TextButton(
                            modifier=Modifier.align(if(isMe)Alignment.End else Alignment.Start).padding(horizontal=if(!isMe)44.dp else 4.dp),
                            onClick={socialPanel=ChatSocialPanel.Thread(parent ?: msg.id,around=msg.id.takeIf{parent!=null})}){
                            Text(if(count>0)"讨论串 · $count 条回复" else "来自讨论串",style=MaterialTheme.typography.labelSmall)
                        }
                        collectionId?.let{id->TextButton(modifier=Modifier.align(if(isMe)Alignment.End else Alignment.Start),onClick={socialPanel=ChatSocialPanel.Notebook(collection=id)}){Text("查看消息合集")}}
                    }
                    }
                }, pending = { item ->
                    Box(if (allowChatMotion && rowActiveSendId == item.clientId)
                        Modifier.animateItem(fadeInSpec = tween(220, easing = DeepMotion.glide), placementSpec = null, fadeOutSpec = null)
                    else Modifier) {
                    ChatQueuedRow(
                        item = item,
                        transmitting = rowActiveSendId == item.clientId,
                        canAct = rowCanAct,
                        retry = { viewModel.retryQueued(item.clientId) },
                        discard = { viewModel.discardQueued(item.clientId) }
                    )
                    }
                })
            }

            // Keep the small waiting indicator through the initial reveal.
            // Only this 28dp node fades, not an entire chat list or overlay.
            AnimatedVisibility(
                visible = (!timelineReady || uiState.isLoading) && uiState.realtimeSync != ChatRealtimeSync.Reload,
                enter = fadeIn(tween(if (entryMotion) 120 else 0)),
                exit = fadeOut(tween(if (entryMotion) 170 else 0, easing = DeepMotion.glide)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Box(Modifier.semantics { contentDescription = "正在加载聊天记录" }) {
                    GlassWaitingMark(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                }
            }

            // 右下角悬浮：如果有新消息，显示新消息药丸提示；否则若用户往上翻阅较深，显示“回到最新”悬浮条
            val showScrollToBottom by remember {
                derivedStateOf {
                    val total = listState.layoutInfo.totalItemsCount
                    val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                    showChatReturnToLatest(lastVisible, total, listState.canScrollForward)
                }
            }

            AnimatedVisibility(
                visible = timelineReady && !uiState.viewingMentionHistory && uiState.mentionToPosition == null &&
                    (unreadNewCount > 0 || showScrollToBottom),
                enter = fadeIn(androidx.compose.animation.core.tween(135)),
                exit = fadeOut(androidx.compose.animation.core.tween(115)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 12.dp)
            ) {
                val latestTouch = remember { MutableInteractionSource() }
                val latestInk = rememberMicroIconPress(latestTouch)
                if (unreadNewCount > 0) {
                    Box(
                        modifier = Modifier
                            .shadow(8.dp, RoundedCornerShape(20.dp), spotColor = Color.Black.copy(alpha = 0.25f))
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(interactionSource = latestTouch, indication = null, onClick = ::returnToLatest)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            MicroIcon(Icons.Default.KeyboardArrowDown, "滚动至最新", Modifier.size(16.dp), MaterialTheme.colorScheme.onPrimary, latestInk)
                            Text(
                                text = if (unreadNewCount == 1) "新消息" else "$unreadNewCount 条新消息",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .shadow(6.dp, RoundedCornerShape(18.dp), spotColor = Color.Black.copy(alpha = 0.2f))
                            .clip(RoundedCornerShape(18.dp))
                            .background(DeepTheme.extended.surfaceElevated)
                            .border(0.8.dp, DeepTheme.extended.border, RoundedCornerShape(18.dp))
                            .clickable(interactionSource = latestTouch, indication = null, onClick = ::returnToLatest)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MicroIcon(Icons.Outlined.ArrowDownward, "回到最新", Modifier.size(14.dp), MaterialTheme.colorScheme.primary, latestInk)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "回到最新",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        var outgoingFocus by remember(viewModel) { mutableStateOf(focusMessage) }
        if (focusMessage != null) SideEffect { outgoingFocus = focusMessage }
        AnimatedVisibility(
            visible = focusMessage != null,
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            enter = fadeIn(tween(if (allowChatMotion) 220 else 0, easing = DeepMotion.glide)),
            exit = fadeOut(tween(if (allowChatMotion) 245 else 0, easing = DeepMotion.glide)),
        ) {
            val focused = focusMessage ?: outgoingFocus
            if (focused != null) {
                val snippet = remember(focused) {
                    val parsed = ChatContentParser.parse(focused.content, focused.msgType)
                    parsed.envelope?.preview ?: ChatContentParser.formatReplySnippet(null, focused.content)
                }
                ReplyFocusPanel(focused.displayName, focused.finalAvatarUrl, snippet,
                    mine = focused.senderId == uiState.currentUserId,
                    modifier = Modifier.fillMaxSize(),
                    close = { if (focusMessage != null) viewModel.setReplyMessage(null) })
            }
        }
        // Soften the boundary between the fixed chat header and reply-focus
        // backdrop. Only this shallow veil animates; keep the existing blur
        // radius static rather than recomputing a full-screen blur every frame.
        val replyVeilColor = MaterialTheme.colorScheme.background
        Box(Modifier.fillMaxSize().padding(paddingValues)) {
            AnimatedVisibility(
                visible = focusMessage != null,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(if (allowChatMotion) 245 else 0, easing = DeepMotion.glide)),
                exit = fadeOut(tween(if (allowChatMotion) 205 else 0, easing = DeepMotion.glide)),
            ) {
                Spacer(
                    Modifier.fillMaxWidth().height(44.dp)
                        .background(Brush.verticalGradient(
                            0f to replyVeilColor,
                            .42f to replyVeilColor.copy(alpha = .55f),
                            1f to replyVeilColor.copy(alpha = 0f),
                        ))
                )
            }
        }
        }

        if (showAnnouncement && uiState.isGroupChat) {
            GroupAnnouncementSheet(
                legacyAnnouncement = uiState.groupAnnouncement,
                canManage = canManageGroupAnnouncements(uiState.myRole, viewModel.siteChatRole),
                controller = announcements,
                close = { showAnnouncement = false }
            )
        }

        // 群信息半屏抽屉
        if (uiState.showGroupInfoSheet) {
            var dismissing by remember { mutableStateOf(false) }
            fun afterGroupSheet(action: () -> Unit) {
                if (dismissing) return
                dismissing = true
                scope.launch {
                    try {
                        sheetState.hide()
                        if (!sheetState.isVisible) {
                            viewModel.toggleGroupInfoSheet(false)
                            action()
                        }
                    } finally {
                        dismissing = false
                    }
                }
            }
            GlassBottomSheet(
                onDismissRequest = { viewModel.toggleGroupInfoSheet(false) },
                sheetState = sheetState
            ) {
                GroupInfoSheetContent(
                    roomTitle = uiState.chatTitle,
                    announcement = if (announcementState.loaded) announcementState.items.firstOrNull()?.content.orEmpty() else uiState.groupAnnouncement,
                    onManage = if (mayOfferMentionAll(uiState.myRole, viewModel.siteChatRole))
                        ({ afterGroupSheet { showGroupManagement = true } }) else null,
                    openAnnouncements = { afterGroupSheet { openAnnouncements() } },
                    onOpenLevels = { afterGroupSheet { showGroupLevels = true } },
                    onOpenNotebook = { afterGroupSheet { socialPanel=ChatSocialPanel.Notebook() } },
                    onOpenHighlights = { afterGroupSheet { socialPanel=ChatSocialPanel.Thread(null) } },
                    siteRole = viewModel.siteChatRole,
                    onOpenCheckinSettings = if (canManageGroupAnnouncements(uiState.myRole, viewModel.siteChatRole))
                        ({ afterGroupSheet { showGroupCheckinSettings = true } }) else null,
                    onOpenBadges = uiState.currentUserId?.let {
                        { afterGroupSheet { showGroupBadgeSettings = true } }
                    },
                    members = uiState.groupMembers,
                    isLoading = uiState.isLoadingGroupMembers,
                    myRole = uiState.myRole,
                    currentUserId = uiState.currentUserId,
                    groupCheckinStatus = uiState.groupCheckinStatus,
                    showGroupBadges = uiState.showGroupBadges,
                    onShowGroupBadgesChange = viewModel::setShowGroupBadges,
                    onMemberClick = { member ->
                        val atUsername = botMentionHandle(member.username, member.nickname, member.isBot, occupiedMentionNames(member.userId))
                        afterGroupSheet { viewModel.appendText("@$atUsername ") }
                    },
                    onKickMember = viewModel::kickMember,
                    onUpdateRole = viewModel::updateMemberRole,
                    onMuteMember = viewModel::muteMember,
                    onUnmuteMember = viewModel::unmuteMember,
                    onOpenRequests = { showGroupRequestsSheet = true },
                    onLeaveGroup = {
                        afterGroupSheet { viewModel.leaveCurrentGroup { onGroupsChanged(); onBackClick() } }
                    }
                )
            }
        }

        // 私聊拉黑确认对话框 (统一极简液态质感)
        if (showBlockConfirmDialog) {
            DeepConfirmDialog(
                onDismissRequest = { showBlockConfirmDialog = false },
                title = "加入黑名单",
                message = "确定要将用户 @${uiState.chatTitle} 加入黑名单吗？加入后将不再接收对方发送的任何私聊消息。",
                confirmText = "确定拉黑",
                dismissText = "取消",
                isDanger = true,
                onConfirm = {
                    showBlockConfirmDialog = false
                    viewModel.blockUser(uiState.chatTitle) { onBackClick() }
                }
            )
        }

        uiState.photoDraft?.takeUnless { showingSharedPreview }?.let { photo ->
            ChatPhotoPreview(
                draft = photo,
                quotaHint = when {
                    !uiState.isGroupChat -> null
                    viewModel.siteChatRole == "super_admin" -> "超级管理员不计群图片额度"
                    else -> "每人每群每天 20 张 · 以服务器核算为准"
                },
                replyName = uiState.replyingToMessage?.displayName,
                sending = uiState.isSending || uiState.isUploadingImage,
                onCaptionChange = viewModel::editChatPhotoCaption,
                onChooseAnother = chooseChatPhoto,
                onRemove = viewModel::removeChatPhoto,
                onApplyEdit = { viewModel.replaceChatPhotoWithEdit(photo.source, it) },
                onEditRejected = { viewModel.blockChatPhotoAfterEditFailure(photo.source) },
                onSend = viewModel::sendChatPhoto
            )
        }

        liftedMessage?.let { LiftedChatMessageOverlay(it, onDismiss = { liftedMessage = null }) }

        if (showArtistReference && artistReferenceAvailable) {
            ArtistReferenceDialog(viewModel, onDismiss={showArtistReference=false})
        }
        if (showGroupGallery && uiState.isGroupChat && uiState.groupAccessNotice == null && uiState.currentUserId != null) {
            GroupGalleryDialog(viewModel, uiState.chatTitle, uiState.currentUserId, uiState.galleryRevision,
                uiState.viewerRecallIds, uiState.viewerRecallRevision, onDismiss = { showGroupGallery = false })
        }

        // Only snapshot loaded messages when a viewer is opened; never fetch full images until selected.
        val viewerMedia = remember(previewChatImageUrl, previewChatMessageId) {
            val selectedId = previewChatMessageId
            if (previewChatImageUrl == null || selectedId == null) emptyList() else {
                val messages = uiState.messages
                val index = messages.indexOfFirst { it.id == selectedId }
                val isSticker = messages.getOrNull(index)?.msgType == "sticker" || previewChatImageUrl?.contains("/uploads/stickers/") == true
                if (index < 0 || isSticker) emptyList() else messages.subList((index - 100).coerceAtLeast(0), (index + 101).coerceAtMost(messages.size)).flatMap { msg ->
                    if (msg.isRecalled || msg.id in uiState.viewerRecallIds || msg.msgType == "sticker" || parseCommunityChatCard(msg.msgType, msg.content, uiState.isGroupChat) != null) emptyList()
                    else ChatContentParser.parse(msg.content, msg.msgType).imageUrls.map { ChatContentParser.toFullImageUrl(it) }
                        .filterNot { it.contains("/uploads/stickers/") }.map { ViewerMedia(it, msg.id) }
                }
            }
        }
        val recalledViewer = previewChatImageUrl != null && viewerRecallAffectsSnapshot(
            previewChatMessageId, viewerMedia.mapNotNull { it.locateId }, uiState.viewerRecallIds)
        LaunchedEffect(recalledViewer) {
            if (recalledViewer) {
                previewChatImageUrl = null; previewChatAnchor = null; previewChatMessageId = null
            }
        }
        // 图片与表情共用看图层，保存/收藏仅由用户在操作菜单中选中。
        // Security invalidation disposes the old frozen viewer immediately, not
        // after a dismissal animation that could still show a recalled page.
        if (!recalledViewer) ImageViewerDialog(
            imageUrl = previewChatImageUrl,
            motionAnchor = previewChatAnchor,
            onAddToMyStickers = uiState.currentUserId?.let { viewModel::collectSticker },
            media = viewerMedia,
            initialLocateId = previewChatMessageId,
            onLocateMedia = { targetId ->
                previewChatImageUrl=null; previewChatAnchor=null; previewChatMessageId=null
                quoteJump?.cancel()
                quoteJump=scope.launch {
                    val idx=viewModel.uiState.value.messages.indexOfFirst { it.id==targetId }
                    if(idx>=0) {
                        val target=messageIndex(idx,viewModel.uiState.value.hasMoreHistory||viewModel.uiState.value.isLoadingOlder)
                        listState.scrollToItem(target)
                        highlightedMsgId=targetId
                        delay(1350)
                        if(highlightedMsgId==targetId) highlightedMsgId=null
                    } else snackbarHostState.showSnackbar("图片消息在更早的记录中，请向上滑动查看")
                }
            },
            onDismissRequest = { previewChatImageUrl = null; previewChatAnchor = null; previewChatMessageId = null }
        )

        if(uiState.currentUserId!=null && uiState.groupAccessNotice==null && !uiState.isLoading){
            when(val panel=socialPanel){
                is ChatSocialPanel.Thread -> NativeDiscussionSheet(panel,viewModel,uiState){socialPanel=null}
                is ChatSocialPanel.Highlight -> NativeHighlightSheet(panel.seed, viewModel, uiState,
                    onDismiss = { socialPanel = null }, onComplete = { count ->
                        socialPanel = null
                        scope.launch { snackbarHostState.showSnackbar("已加精 $count 条消息") }
                    })
                is ChatSocialPanel.Notebook -> NativeNotebookSheet(panel,viewModel,uiState,{socialPanel=null}){id,newest->socialPanel=ChatSocialPanel.Thread(id,newest=newest)}
                null -> Unit
            }
        }
        // 入群审批中心抽屉
        if (showGroupLevels && uiState.isGroupChat) {
            GroupLevelsSheet(roomId = viewModel.convId, onDismiss = { showGroupLevels = false })
        }
        if (showGroupCheckinSettings && uiState.isGroupChat) {
            GroupCheckinSettingsSheet(
                roomId = viewModel.convId,
                canManage = canManageGroupAnnouncements(uiState.myRole, viewModel.siteChatRole),
                onDismiss = { showGroupCheckinSettings = false },
                onSaved = viewModel::loadGroupCheckinStatus
            )
        }
        if (showGroupBadgeSettings && uiState.isGroupChat) {
            uiState.currentUserId?.let { userId ->
                GroupBadgesSheet(
                    groupId = viewModel.convId,
                    currentUserId = userId,
                    groupRole = uiState.myRole,
                    siteRole = viewModel.siteChatRole,
                    members = uiState.groupMembers,
                    onDismiss = { showGroupBadgeSettings = false },
                    onBadgesChanged = viewModel::loadGroupMembers
                )
            }
        }
        if (showGroupManagement && uiState.isGroupChat) {
            GroupManagementSheet(
                groupId = viewModel.convId,
                onDismiss = { showGroupManagement = false },
                onChanged = { viewModel.loadGroupMembers(); onGroupsChanged() },
                onDissolved = { showGroupManagement = false; onGroupsChanged(); onBackClick() }
            )
        }

        if (showGroupRequestsSheet) {
            GroupRequestsBottomSheet(
                groupId = viewModel.convId,
                chatRepository = viewModel.chatRepo,
                onDismissRequest = { showGroupRequestsSheet = false }
            )
        }

        // 他人个人主页弹窗
        (selectedChatUsername ?: selectedChatUserId)?.let { _ ->
            UserProfileBottomSheet(
                username = selectedChatUsername,
                userId = selectedChatUserId,
                userRepository = viewModel.userRepo,
                onDismissRequest = {
                    selectedChatUserId = null
                    selectedChatUsername = null
                }
            )
        }

        if (showGroupActivities && uiState.isGroupChat) {
            GroupActivitiesSheet(
                hints = groupGameHints,
                onDismiss = { showGroupActivities = false },
                onOpen = { activity ->
                    showGroupActivities = false
                    when (activity) {
                        GroupActivity.Fortune -> showDailyFortuneDialog = true
                        GroupActivity.Idioms -> showIdiomChainSheet = true
                        GroupActivity.Feihua -> showFeihuaSheet = true
                        GroupActivity.DrawGuess -> {
                            openingGameResume = null
                            showDrawGuessSheet = true
                        }
                        GroupActivity.Undercover -> {
                            openingGameResume = null
                            showUndercoverSheet = true
                        }
                        GroupActivity.Poll -> showGroupPollSheet = true
                    }
                },
            )
        }

        // 每日求签弹窗
        if (showDailyFortuneDialog) {
            DailyFortuneDialog(
                roomId = viewModel.convId,
                chatRepository = viewModel.chatRepo,
                onDismissRequest = { showDailyFortuneDialog = false }
            )
        }

        // 成语接龙抽屉
        if (showIdiomChainSheet) {
            IdiomChainBottomSheet(
                roomId = viewModel.convId,
                chatRepository = viewModel.chatRepo,
                onDismissRequest = { showIdiomChainSheet = false }
            )
        }

        // 群内飞花令抽屉
        if (showFeihuaSheet) {
            FeihuaBottomSheet(
                roomId = viewModel.convId,
                chatRepository = viewModel.chatRepo,
                onDismissRequest = { showFeihuaSheet = false }
            )
        }

        // 群内你画我猜抽屉
        if (showDrawGuessSheet) {
            DrawGuessBottomSheet(
                roomId = viewModel.convId,
                chatRepository = viewModel.chatRepo,
                onDismissRequest = { openingGameResume = null; showDrawGuessSheet = false },
                resumePoint = openingGameResume,
                onReturnToChat = ::returnFromGame,
            )
        }

        // 群内谁是卧底抽屉
        if (showUndercoverSheet) {
            UndercoverBottomSheet(
                roomId = viewModel.convId,
                chatRepository = viewModel.chatRepo,
                onDismissRequest = { openingGameResume = null; showUndercoverSheet = false },
                resumePoint = openingGameResume,
                onReturnToChat = ::returnFromGame,
            )
        }

        // 社群群投票抽屉
        if (showGroupPollSheet) {
            GroupPollBottomSheet(
                roomId = viewModel.convId,
                chatRepository = viewModel.chatRepo,
                onDismissRequest = { showGroupPollSheet = false }
            )
        }
    }

    if (landscapeChat && uiState.showStickerPanel && !uiState.viewingMentionHistory) {
        // Keep the conversation and composer visible at their full height.
        // The short landscape sticker viewport is a separate lateral panel.
        GlassOperationSheet(title = "表情与表情包", onDismissRequest = {
            trayHandoff = ChatTrayHandoff.None
            viewModel.toggleStickerPanel(false)
        }) { _, closeThen ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("表情", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { closeThen {} }) { Text("完成") }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) { stickerPanel(true) }
        }
    }
    if (focusMessage != null) {
        ReplyTransferLayer(replyFocusRequest, replyOrigin, replyDestination, Modifier.matchParentSize())
    }
    }
}

@Composable
internal fun GroupActionChip(
    control: GroupControl,
    label: String,
    showLabel: Boolean = true,
    loading: Boolean = false,
    detail: String? = null,
    signed: Boolean = false,
    checkinReceipt: Long = 0,
    tapFeedback: Boolean = true,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val motion = rememberThemeMotionAllowed()
    val trace = remember { Animatable(1f) }
    var shownReceipt by rememberSaveable { mutableLongStateOf(checkinReceipt) }
    LaunchedEffect(checkinReceipt, motion) {
        if (checkinReceipt != shownReceipt) {
            shownReceipt = checkinReceipt
            haptic.givePulse(Pulse.Confirm)
            if (motion) {
                trace.snapTo(0f)
                trace.animateTo(1f, tween(350))
            } else trace.snapTo(1f)
        } else trace.snapTo(1f)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val glyphPress = rememberMicroIconPress(interactionSource)

    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    val shape = DeepCorners.Pill
    Row(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .widthIn(min = 46.dp)
            .clip(shape)
            .background(glassNeutralBody(GlassPlane.Tool, dark).copy(alpha = .76f))
            .glassFaceLighting(GlassPlane.Tool, dark)
            .semantics {
                if (detail != null) stateDescription = detail
                if (!showLabel) contentDescription = label
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !loading,
                role = androidx.compose.ui.semantics.Role.Button,
                onClick = {
                    if (tapFeedback) ThemeManager.hapticIfEnabled(haptic)
                    onClick()
                }
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
    ) {
        if (signed) {
            CheckmarkTrace(trace.value, MaterialTheme.colorScheme.primary, Modifier.size(18.dp))
        } else {
            Box(Modifier.size(18.dp)) {
                GroupControlGlyph(control, MaterialTheme.colorScheme.primary.copy(alpha = if (loading) .61f else 1f),
                    Modifier.matchParentSize(), glyphPress)
                if (loading) GlassWaitingMark(
                    modifier = Modifier.align(Alignment.BottomEnd).size(8.dp),
                    strokeWidth = 1.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (showLabel) Text(
            text = label,
            maxLines = 1,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun FoldableChatCardNote(messageId: String, body: String, color: Color, previewLimit: Int) {
    val motion = rememberThemeMotionAllowed()
    var expanded by rememberSaveable(messageId, body) { mutableStateOf(false) }
    val foldable = body.length > previewLimit
    val size = if (motion && foldable) Modifier.animateContentSize(
        animationSpec = androidx.compose.animation.core.tween(170, easing = DeepMotion.glide),
    ) else Modifier
    Column(size) {
        Text(
            if (foldable && !expanded) body.take(previewLimit).trimEnd() + "…" else body,
            color = color.copy(alpha = .88f), fontSize = 12.sp,
        )
        if (foldable) TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "收起" else "展开")
        }
    }
}

// Bounds are queried only on a user gesture; scrolling should not invalidate
// the composition of every message just to update its current global position.
internal class ChatRowBounds {
    var coordinates: androidx.compose.ui.layout.LayoutCoordinates? = null
    // Global placement runs on list drags, IME frames and split-pane resizes. Hold
    // coordinates cheaply; transform/clip them only for the actual gesture.
    fun current(): Rect? = coordinates?.takeIf { it.isAttached }?.boundsInRoot()
}
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawQuoteOutline(color: Color, progress: Float) {
    if (progress <= 0f) return
    val stroke = 1.5.dp.toPx()
    val w = size.width - stroke
    val h = size.height - stroke
    if (w > 0f && h > 0f) drawRoundRect(
        color.copy(alpha = progress * .72f), Offset(stroke / 2, stroke / 2),
        Size(w, h), CornerRadius(12.dp.toPx()), style = Stroke(stroke)
    )
}
private class ChatCaptureLayer(var layer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
    message: ChatMessageDto,
    rowKey: String,
    communityCardMode: CommunityCardMode,
    onIdentityCard: (String) -> Unit,
    gestureBounds: ChatRowBounds? = null,
    onLiftedMenu: ((LiftedChatMessage) -> Unit)? = null,
    listState: LazyListState,
    visibleStickerKeys: androidx.compose.runtime.State<Set<Any>>,
    isMe: Boolean,
    isGroup: Boolean,
    groupBadge: String? = null,
    onReedit: (() -> Unit)? = null,
    isHighlighted: Boolean = false,
    onAvatarLongClick: () -> Unit,
    onQuoteClick: (String) -> Unit,
    onReplyClick: () -> Unit,
    onRecallClick: () -> Unit,
    canRecall: Boolean = isMe,
    onDiscussion: () -> Unit = {},
    onHighlight: (() -> Unit)? = null,
    onNotebook: () -> Unit = {},
    onCopyClick: (String) -> Unit,
    onImageClick: (String, () -> Rect?) -> Unit = { _, _ -> },
    onPostClick: (String) -> Unit,
    onCollectSticker: (String) -> Unit = {},
    onChainClick: () -> Unit = {},
    onFeihuaClick: () -> Unit = {},
    onFortuneClick: () -> Unit = {},
    onPollClick: () -> Unit = {},
    onUserClick: (username: String?, userId: String?) -> Unit = { _, _ -> }
) {
    // 若消息已撤回
    if (message.isRecalled) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isMe) "你撤回了一条消息" else "${message.displayName} 撤回了一条消息",
                    fontSize = 11.sp, color = DeepTheme.extended.textTertiary
                )
                onReedit?.let { TextButton(onClick = it) { Text("重新编辑", fontSize = 11.sp) } }
            }
        }
        return
    }

    var showMenu by remember { mutableStateOf(false) }
    var confirmRecall by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val externalLink = LocalExternalLinks.current

    // The dedicated card preview sanitizes the fallback and copy/reply text.
    val communityCard = remember(message.msgType, message.content, isGroup) {
        parseCommunityChatCard(message.msgType, message.content, isGroup)
    }
    val parsed = remember(message.content, message.msgType, communityCard) {
        val preview = when (communityCard) {
            is CommunityChatCard.Identity -> "社区身份卡"
            is CommunityChatCard.Settlement -> "谁是卧底 · " + communityCard.title
            CommunityChatCard.SettlementUnavailable -> "谁是卧底 · 结算不可用"
            null -> null
        }
        if (preview != null) ChatContentParser.parse(preview)
        else ChatContentParser.parse(message.content, message.msgType)
    }
    val botInfo = remember(message.msgType, message.content, communityCard) {
        if (communityCard == null) parseBotInfoCard(message.msgType, message.content) else null
    }
    val standaloneMedia = parsed.drawStandaloneMedia && communityCard == null
    val tabletBubble = LocalTabletWindow.current.medium
    val landscapeBubble = LocalTabletWindow.current.compactLandscape
    val themedOwn = themedOutgoingChat(parsed, isMe)
    val receivedFill = DeepTheme.extended.surfaceElevated

    // Most rows are not a quote-jump target. Allocate the animation, launch a
    // coroutine and install a drawing observer only on the highlighted row.
    val highlight = if (isHighlighted) {
        val traceColor = MaterialTheme.colorScheme.primary
        val traceEnabled = LocalGlyphMotionEnabled.current && rememberThemeMotionAllowed()
        if (!traceEnabled) Modifier.background(traceColor.copy(alpha = .18f))
            .drawWithContent {
                drawContent()
                drawQuoteOutline(traceColor, 1f)
            }
        else {
            val trace = remember(message.id) { Animatable(0f) }
            LaunchedEffect(message.id) {
                trace.animateTo(1f, tween(265))
                delay(460)
                trace.animateTo(0f, tween(440))
            }
            Modifier.background(traceColor.copy(alpha = .08f)).drawWithContent {
                drawContent()
                drawQuoteOutline(traceColor, trace.value)
            }
        }
    } else Modifier

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(highlight)
            .padding(vertical = 2.dp, horizontal = 4.dp),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        // 群聊中非自己发送的消息，展示头像与昵称
        if (!isMe && isGroup) {
            val avatarInteractionSource = remember { MutableInteractionSource() }
            val isAvatarPressed by avatarInteractionSource.collectIsPressedAsState()
            val avatarScale by animateFloatAsState(
                targetValue = if (isAvatarPressed) 0.92f else 1f,
                animationSpec = DeepMotion.bouncy(),
                label = "avatar_press_scale"
            )

            Box(
                modifier = Modifier
                    .padding(end = 8.dp, top = 2.dp)
                    .scale(avatarScale)
                    .clip(CircleShape)
                    .combinedClickable(
                        interactionSource = avatarInteractionSource,
                        indication = null,
                        onClick = {
                            onUserClick(message.senderUsername, message.senderId)
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAvatarLongClick()
                        }
                    )
            ) {
                UserAvatar(
                    avatarUrl = message.finalAvatarUrl,
                    displayName = message.displayName,
                    size = 36.dp
                )
            }
        }

        Column(horizontalAlignment = if (isMe) Alignment.End else Alignment.Start) {
            // 群聊中非自己发送的消息，展示昵称与等级徽章
            if (!isMe && isGroup) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
                ) {
                    Text(
                        text = message.displayName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = DeepTheme.extended.textSecondary
                    )
                    if (groupBadge != null) {
                        Spacer(modifier = Modifier.width(5.dp))
                        ChatGroupBadge(groupBadge)
                    }
                }
            }

            if (isMe && isGroup && groupBadge != null) {
                ChatGroupBadge(groupBadge, Modifier.padding(end = 2.dp, bottom = 4.dp))
            }
            // 气泡本体：滑动回复，长按打开操作
            SwipeReplySurface(message.id, isMe, onReplyClick) { slide ->
                var capturing by remember(message.id) { mutableStateOf(false) }
                val captureRef = remember(message.id) { ChatCaptureLayer() }
                // Allocate a capture layer only for the single actively long-pressed
                // bubble, not every row in the entering lazy viewport.
                val activeCapture = if (capturing) rememberGraphicsLayer() else null
                if (activeCapture != null) SideEffect { captureRef.layer = activeCapture }
                val liftScope = rememberCoroutineScope()
                val liftedShape = if (parsed.envelope != null) DeepCorners.Card else RoundedCornerShape(
                    topStart = 16.dp, topEnd = 16.dp,
                    bottomStart = if (isMe) 16.dp else 4.dp,
                    bottomEnd = if (isMe) 4.dp else 16.dp
                )
                fun openLongPress() {
                    val bounds = gestureBounds?.current()
                    if (onLiftedMenu == null || bounds == null || !bounds.left.isFinite() || !bounds.top.isFinite() ||
                        !bounds.right.isFinite() || !bounds.bottom.isFinite() || bounds.width <= 0f || bounds.height <= 0f) {
                        showMenu = true
                    } else if (!capturing) {
                        capturing = true
                        liftScope.launch {
                            try {
                                androidx.compose.runtime.withFrameNanos { }
                                androidx.compose.runtime.withFrameNanos { }
                                val liftLayer = captureRef.layer
                                if (liftLayer == null || !safeChatCapture(liftLayer.size.width,liftLayer.size.height)) {
                                    showMenu = true
                                    return@launch
                                }
                                val snapshot = liftLayer.toImageBitmap()
                                onLiftedMenu(LiftedChatMessage(bounds, snapshot, isMe,
                                    quick = buildList {
                                        add(LiftedChatAction("回复", Icons.AutoMirrored.Filled.Reply, action = onReplyClick))
                                        if (isGroup && !isMe) add(LiftedChatAction("提及", Icons.Default.AlternateEmail, action = onAvatarLongClick))
                                        if (communityCard == null && parsed.pureText.isNotBlank()) add(LiftedChatAction("复制", Icons.Default.ContentCopy) {
                                            onCopyClick(parsed.envelope?.preview ?: parsed.pureText)
                                        })
                                    },
                                    extra = buildList {
                                        if (parsed.imageUrls.isNotEmpty()) add(LiftedChatAction("存为表情", Icons.Outlined.AutoAwesome) {
                                            onCollectSticker(parsed.imageUrls.first())
                                        })
                                        add(LiftedChatAction("讨论", Icons.AutoMirrored.Filled.Reply, action=onDiscussion))
                                        onHighlight?.let { add(LiftedChatAction("加精", Icons.Outlined.AutoAwesome, action=it)) }
                                        add(LiftedChatAction("收藏", Icons.Outlined.Article, action=onNotebook))
                                        if (canRecall) add(LiftedChatAction("撤回", Icons.Default.Undo, destructive = true) { confirmRecall = true })
                                    },
                                    bubbleShape = liftedShape.takeUnless { standaloneMedia }
                                ))
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                showMenu = true
                            } finally {
                                captureRef.layer = null
                                capturing = false
                            }
                        }
                    }
                }

                val longPressAction by rememberUpdatedState(::openLongPress)
                Column(
                    modifier = slide
                        .widthIn(max = if (tabletBubble && !standaloneMedia) 420.dp else if (landscapeBubble && !standaloneMedia) 360.dp else 280.dp)
                        // Capture the finished bubble, including its fill and original clipping.
                        .then(if (activeCapture != null) Modifier.drawWithContent {
                            activeCapture.record { this@drawWithContent.drawContent() }
                            drawLayer(activeCapture)
                        } else Modifier)
                        .clip(liftedShape)
                        .then(
                            if (communityCard != null) Modifier.background(receivedFill)
                            else if (botInfo != null) Modifier.background(glassNeutralBody(GlassPlane.Panel, DeepTheme.extended.dark))
                                .glassFaceLighting(GlassPlane.Panel, DeepTheme.extended.dark)
                            else if (standaloneMedia) Modifier
                            else if (parsed.envelope != null) Modifier.background(envelopeSurface)
                            else Modifier.background(if (isMe) themedOwn?.fill ?: MaterialTheme.colorScheme.primary else receivedFill)
                        )
                        .then(if (gestureBounds != null) Modifier.onGloballyPositioned {
                            gestureBounds.coordinates = it
                        } else Modifier)
                        .pointerInput(message.id) {
                            detectTapGestures(onLongPress = { longPressAction() })
                        }
                        .semantics {
                            onLongClick(label = "消息操作") {
                                longPressAction()
                                true
                            }
                        }
                        .padding(horizontal = if (standaloneMedia) 0.dp else 12.dp,
                            vertical = if (standaloneMedia) 2.dp else 8.dp)
                ) {
                    // 若有被引用的回复快照（智能折叠图片，绝不暴露裸露地址）
                    val replySnippetFormatted = remember(message.replySnippet, isGroup) {
                        ChatContentParser.formatReplySnippet(message.replySnippet, isGroup = isGroup)
                    }
                    if (replySnippetFormatted.isNotBlank() || message.replySender.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(when {
                                    standaloneMedia -> MaterialTheme.colorScheme.surfaceVariant
                                    isMe -> themedOwn?.ink?.copy(alpha = .12f) ?: Color.White.copy(alpha = .15f)
                                    else -> MaterialTheme.colorScheme.surface
                                })
                                .clickable {
                                    message.effectiveReplyId?.let { onQuoteClick(it) }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "“${message.replySender}: $replySnippetFormatted”",
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = when {
                                    standaloneMedia -> MaterialTheme.colorScheme.onSurfaceVariant
                                    isMe -> themedOwn?.ink ?: MaterialTheme.colorScheme.onPrimary
                                    else -> DeepTheme.extended.textSecondary
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    // 1. 摇骰子结果卡片（物理 3D 滚动动画与象牙骨质感）
                    if (communityCard != null) {
                        CommunityChatCardContent(communityCard, communityCardMode, onIdentityCard)
                    } else if (botInfo != null) {
                        ChatBotInfoCard(botInfo, listState, rowKey)
                    } else if (parsed.envelope != null) {
                        EnvelopeCard(parsed.envelope)
                    } else if (parsed.articleShare != null) {
                        val shared = parsed.articleShare
                        val ink = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        val cardSource = remember { MutableInteractionSource() }
                        val pressure = rememberMicroIconPress(cardSource)
                        val normal = communityCardMode == CommunityCardMode.Normal
                        val plain = communityCardMode == CommunityCardMode.Plain
                        Column(Modifier.widthIn(min = if (plain) 0.dp else 145.dp, max = if (tabletBubble) 340.dp else 260.dp)) {
                            Row(
                                Modifier.heightIn(min = 48.dp).combinedClickable(
                                    interactionSource = cardSource, indication = null,
                                    onClickLabel = "打开帖子", onClick = { onPostClick(shared.id) },
                                    onLongClickLabel = "消息操作", onLongClick = { showMenu = true }
                                ).padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!plain) MicroIcon(Icons.Outlined.Article, null, Modifier.size(if (normal) 22.dp else 18.dp), ink, pressure)
                                Column(Modifier.weight(1f, fill = false)) {
                                    val title = shared.title ?: "深度社区帖子"
                                    Text(if (plain) "文章分享 · $title" else title, color = ink, fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold, maxLines = if (normal || plain) 2 else 1,
                                        overflow = TextOverflow.Ellipsis)
                                    if (normal) Text(
                                        shared.author?.let { "作者：$it · 阅读原文 ›" } ?: "阅读原文 ›",
                                        color = ink.copy(alpha = .87f), fontSize = 11.sp, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (normal) shared.summary?.let { FoldableChatCardNote(message.id, it, ink, 100) }
                        }
                    } else if (parsed.farmBulletin != null) {
                        val bulletin = parsed.farmBulletin
                        val ink = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        Column(Modifier.widthIn(max = if (tabletBubble) 340.dp else 260.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(bulletin.title, color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            bulletin.body?.let {
                                if (communityCardMode == CommunityCardMode.Plain) {
                                    FoldableChatCardNote(message.id, it, ink, 100)
                                } else {
                                    FoldableChatCardNote(message.id, it, ink, if (communityCardMode == CommunityCardMode.Compact) 64 else 100)
                                }
                            }
                        }
                    } else if (parsed.fishShare != null) {
                        val fish = parsed.fishShare
                        val ink = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        Column(Modifier.widthIn(min = 145.dp).padding(vertical = 3.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(listOfNotNull("鱼获分享", fish.spot, fish.badge).joinToString(" · "),
                                color = ink.copy(alpha = .82f), fontSize = 11.sp, maxLines = 2)
                            Text(listOfNotNull(fish.rarity, fish.name).joinToString(" · "), color = ink,
                                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            fish.detail?.let { Text(it, color = ink.copy(alpha = .90f), fontSize = 12.sp, maxLines = 2) }
                            fish.caption?.let { Text(it, color = ink.copy(alpha = .80f), fontSize = 11.sp, maxLines = 3) }
                        }
                    } else if (parsed.isDice) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            DiceCube(
                                value = requireNotNull(parsed.dicePoints),
                                size = 44.dp,
                                animate = remember(message.id, message.createdAt) {
                                    runCatching { System.currentTimeMillis() - Instant.parse(message.createdAt).toEpochMilli() in 0..5000 }.getOrDefault(false)
                                }
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "掷出 ${parsed.dicePoints} 点",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "群骰子 · 本次结果",
                                    fontSize = 10.sp,
                                    color = if (isMe) Color.White.copy(alpha = 0.7f) else DeepTheme.extended.textTertiary
                                )
                            }
                        }
                    } else if (parsed.isCheckin) {
                        // 2. 每日群签到卡片
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "每日签到 · ${parsed.pureText}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "群等级经验已到账",
                                    fontSize = 9.sp,
                                    color = if (isMe) Color.White.copy(alpha = 0.7f) else DeepTheme.extended.textTertiary
                                )
                            }
                        }
                    } else if (parsed.isChain) {
                        // 3. 成语接龙机器人卡片（点击卡片直接进入接龙）
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onChainClick() }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(text = "🔗", fontSize = 16.sp)
                                Text(
                                    text = "成语接龙 · 互动机器人",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = parsed.pureText,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isMe) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "点击参与接龙 ›",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isMe) Color.White else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else if (parsed.isFortune) {
                        // 4. 每日求签卡片
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onFortuneClick() }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(text = "🏮", fontSize = 16.sp)
                                Text(
                                    text = "每日求签 · 互动机器人",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = parsed.pureText,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isMe) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "点击去抽签 ›",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isMe) Color.White else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else if (parsed.isFeihua) {
                        // 飞花令卡片（点击直接打开飞花令弹窗）
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onFeihuaClick() }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(text = "🎋", fontSize = 16.sp)
                                Text(
                                    text = "诗词飞花令 · 互动机器人",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = parsed.pureText,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isMe) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "点击去对诗 ›",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isMe) Color.White else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else if (parsed.isPoll) {
                        // 5. 群投票卡片（点击卡片直接参与群投票）
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onPollClick() }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(text = "📊", fontSize = 16.sp)
                                Text(
                                    text = "群投票 · 互动机器人",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = parsed.pureText,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isMe) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "点击参与群投票 ›",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isMe) Color.White else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else {
                        // 3. 正常图文混排或纯图消息
                        // 若有文本部分：
                        if (parsed.pureText.isNotBlank()) {
                            val content = parsed.pureText
                            val textColor = if (isMe) themedOwn?.ink ?: MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            val mentionColor = remember(themedOwn?.fill, receivedFill, textColor) {
                                chatMentionInk(themedOwn?.fill ?: receivedFill, textColor)
                            }
                            val openExternal by rememberUpdatedState(externalLink)
                            val styled = remember(content, isGroup, mentionColor, textColor) {
                                buildAnnotatedString {
                                    var cursor = 0
                                    for (span in chatInlineSpans(content, group = isGroup)) {
                                        append(content.substring(cursor, span.start))
                                        val token = content.substring(span.start, span.end)
                                        when (span.kind) {
                                            ChatInlineKind.Mention -> withStyle(
                                                SpanStyle(color = mentionColor, fontWeight = FontWeight.SemiBold,
                                                    textDecoration = if (mentionColor == textColor) TextDecoration.Underline else null)
                                            ) { append(token) }
                                            ChatInlineKind.Link -> withLink(
                                                LinkAnnotation.Url(
                                                    url = token,
                                                    styles = TextLinkStyles(
                                                        style = SpanStyle(
                                                            color = textColor,
                                                            textDecoration = TextDecoration.Underline,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    ),
                                                    linkInteractionListener = { openExternal(token, true) }
                                                )
                                            ) { append(token) }
                                        }
                                        cursor = span.end
                                    }
                                    append(content.substring(cursor))
                                }
                            }
                            Text(text = styled, fontSize = 14.sp, lineHeight = 20.sp, color = textColor)
                        }

                        // 若包含图片：分离渲染为缩略图卡片（绝不在文字中裸露 URL）
                        if (parsed.imageUrls.isNotEmpty()) {
                            if (parsed.pureText.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            parsed.imageUrls.forEach { rawUrl ->
                                val fullUrl = ChatContentParser.toFullImageUrl(rawUrl)
                                val frame = remember(fullUrl, message.msgType, standaloneMedia, parsed.imageUrls.size) {
                                    chatMediaFrame(fullUrl, message.msgType, standaloneMedia, parsed.imageUrls.size)
                                }
                                val visible = if (frame == ChatMediaFrame.Sticker) {
                                    val result by remember(visibleStickerKeys, rowKey) {
                                        derivedStateOf {
                                            rowKey in visibleStickerKeys.value
                                        }
                                    }
                                    result
                                } else false
                                ChatTimelineMedia(
                                    fullUrl = fullUrl,
                                    frame = frame,
                                    playVisibleSticker = visible,
                                    onOpenWithAnchor = { onImageClick(fullUrl, it) },
                                    onActions = ::openLongPress,
                                    alignEnd = isMe,
                                    modifier = Modifier.align(if (isMe) Alignment.End else Alignment.Start)
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }

                GlassContextMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    title = "消息操作"
                ) {
                    GlassContextAction(
                        text = "回复",
                        icon = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = { showMenu = false; onReplyClick() }
                    )
                    if (isGroup && !isMe) {
                        GlassContextAction(
                            text = "@这位成员",
                            icon = { Text("@", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
                            onClick = { showMenu = false; onAvatarLongClick() }
                        )
                    }
                    if (parsed.pureText.isNotBlank()) {
                        GlassContextAction(
                            text = "复制文字",
                            icon = { Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showMenu = false
                                onCopyClick(parsed.envelope?.preview ?: parsed.pureText)
                            }
                        )
                    }
                    if (parsed.imageUrls.isNotEmpty()) {
                        GlassContextAction(
                            text = "存为表情",
                            icon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            onClick = { showMenu = false; onCollectSticker(parsed.imageUrls.first()) }
                        )
                    }
                    GlassContextAction(text="打开讨论串",icon={Icon(Icons.AutoMirrored.Filled.Reply,null,Modifier.size(18.dp))},onClick={showMenu=false;onDiscussion()})
                    onHighlight?.let { action ->
                        GlassContextAction(text="加精", icon={Icon(Icons.Outlined.AutoAwesome,null,Modifier.size(18.dp))},
                            onClick={showMenu=false;action()})
                    }
                    GlassContextAction(text="收藏与提醒",icon={Icon(Icons.Outlined.Article,null,Modifier.size(18.dp))},onClick={showMenu=false;onNotebook()})
                    if (canRecall) {
                        GlassContextAction(
                            text = "撤回",
                            icon = { Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            destructive = true,
                            separate = true,
                            onClick = { showMenu = false; confirmRecall = true }
                        )
                    }
                }
                if (confirmRecall) {
                    DeepConfirmDialog(
                        title = "撤回这条消息？",
                        message = "撤回后，会话成员将看到撤回提示。",
                        confirmText = "撤回",
                        isDanger = true,
                        onConfirm = { confirmRecall = false; onRecallClick() },
                        onDismissRequest = { confirmRecall = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatGroupBadge(label: String, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Text(
        text = label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
        maxLines = 1, overflow = TextOverflow.Ellipsis, color = accent,
        modifier = modifier.widthIn(max = 90.dp).clip(CircleShape)
            .background(accent.copy(alpha = .10f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun GroupInfoSheetContent(
    roomTitle: String,
    announcement: String,
    openAnnouncements: () -> Unit,
    onManage: (() -> Unit)?,
    onOpenLevels: () -> Unit,
    onOpenNotebook: () -> Unit = {},
    onOpenHighlights: () -> Unit = {},
    siteRole: String? = null,
    onOpenCheckinSettings: (() -> Unit)?,
    onOpenBadges: (() -> Unit)?,
    members: List<GroupMemberDto>,
    isLoading: Boolean,
    myRole: String?,
    currentUserId: String?,
    groupCheckinStatus: GroupCheckinStatusDto? = null,
    showGroupBadges: Boolean,
    onShowGroupBadgesChange: (Boolean) -> Unit,
    onMemberClick: (GroupMemberDto) -> Unit,
    onKickMember: (String) -> Unit,
    onUpdateRole: (String, String) -> Unit,
    onMuteMember: (String, Int) -> Unit = { _, _ -> },
    onUnmuteMember: (String) -> Unit = {},
    onOpenRequests: () -> Unit = {},
    onLeaveGroup: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var selectedMemberForAction by remember { mutableStateOf<GroupMemberDto?>(null) }
    var showLeaveConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text(
            text = roomTitle,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            Modifier.fillMaxWidth().clip(DeepCorners.Card)
                .background(glassNeutralBody(GlassPlane.Panel, DeepTheme.extended.dark))
                .glassFaceLighting(GlassPlane.Panel, DeepTheme.extended.dark)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("显示群聊勋章", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("只影响我在这个群里看到的消息", color = DeepTheme.extended.textSecondary, fontSize = 12.sp)
            }
            GlassSwitch(showGroupBadges, onShowGroupBadgesChange, modifier = Modifier.semantics {
                contentDescription = "显示群聊勋章"
            })
        }
        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            TextButton(onClick = onOpenLevels) { Text("群等级榜") }
            TextButton(onClick = onOpenNotebook) { Text("会话手册") }
            TextButton(onClick = onOpenHighlights) { Text("群精华") }
            onOpenBadges?.let { TextButton(onClick = it) { Text("我的群铭牌") } }
            onOpenCheckinSettings?.let { TextButton(onClick = it) { Text("签到设置") } }
        }

        // 签到规则与今日进度（只展示服务器实际返回的数据）
        if (groupCheckinStatus != null) {
            val action = quickGroupCheckinStatus(groupCheckinStatus)
            val completed = action.label == "已签到"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF10B981).copy(alpha = 0.12f))
                    .border(1.dp, Color(0xFF10B981).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "群签到", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                        Spacer(modifier = Modifier.width(6.dp))
                        val used = groupCheckinStatus.used
                        val limit = groupCheckinStatus.timesPerDay
                        if (used != null && limit != null) {
                            Text(text = "今日 $used/$limit 次", fontSize = 11.sp, color = DeepTheme.extended.textSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = (action as? QuickGroupCheckin.Blocked)?.reason
                            ?: "发送「${groupCheckinStatus.text.orEmpty()}」完成群签到",
                        fontSize = 11.sp,
                        color = DeepTheme.extended.textTertiary
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (completed) Color(0xFF10B981).copy(alpha = 0.2f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (action is QuickGroupCheckin.Ready) "可签到" else action.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (completed) Color(0xFF10B981) else MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // 群公告
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(DeepTheme.extended.surfaceElevated)
                .clickable(onClick = openAnnouncements)
                .padding(12.dp)
        ) {
            Text(
                text = "打开群公告 ›",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = announcement.lineSequence().firstOrNull { it.isNotBlank() }?.trimStart('#', ' ') ?: "查看最新公告和历史",
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = DeepTheme.extended.textSecondary
            )
        }

        onManage?.let { openManagement ->
            TextButton(onClick = openManagement, modifier = Modifier.fillMaxWidth()) {
                Text("群管理：邀请、转让或解散")
            }
        }

        // 管理员入群审批中心入口
        if (myRole == "owner" || myRole == "admin") {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(DeepTheme.extended.surfaceElevated)
                    .border(0.8.dp, DeepTheme.extended.border, RoundedCornerShape(12.dp))
                    .clickable { onOpenRequests() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "📋", fontSize = 16.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "入群申请审批中心",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "查看待审批 ➔",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "群成员 (${members.size}人)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (myRole != null) {
                Text(
                    text = when (myRole) {
                        "owner" -> "我的身份: 群主"
                        "admin" -> "我的身份: 管理员"
                        else -> "我的身份: 成员"
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Text(
            text = "提示：长按头像可快捷 @ 对方",
            fontSize = 11.sp,
            color = DeepTheme.extended.textTertiary,
            modifier = Modifier.padding(top = 2.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassWaitingMark(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
        } else {
            FeatheredLazyVerticalGrid(
                columns = GridCells.Fixed(5),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(members.distinctBy { it.userId }, key = { it.userId }) { member ->
                    val memberInteractionSource = remember { MutableInteractionSource() }
                    val isMemberPressed by memberInteractionSource.collectIsPressedAsState()
                    val memberScale by animateFloatAsState(
                        targetValue = if (isMemberPressed) 0.93f else 1f,
                        animationSpec = DeepMotion.bouncy(),
                        label = "member_item_scale"
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .scale(memberScale)
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                interactionSource = memberInteractionSource,
                                indication = null,
                                onClick = {
                                    if (mayManageChatTarget(currentUserId,myRole,siteRole,member.userId,member.role)) {
                                        selectedMemberForAction = member
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onMemberClick(member)
                                }
                            )
                            .padding(4.dp)
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            UserAvatar(
                                avatarUrl = member.finalAvatarUrl,
                                displayName = member.displayName,
                                size = 40.dp
                            )
                            if (member.role in listOf("owner", "admin")) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (member.role == "owner") AccentLike else MaterialTheme.colorScheme.primary)
                                        .padding(horizontal = 3.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = if (member.role == "owner") "主" else "管",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = member.displayName,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 退出群聊按钮
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.1f))
                .clickable { showLeaveConfirm = true },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "退出该群聊",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    // 成员管理操作面板 (统一极简液态质感)
    selectedMemberForAction?.let { initial ->
        val member=members.firstOrNull { it.userId==initial.userId } ?: return@let
        val isOwner = myRole == "owner" || siteRole in listOf("admin","super_admin")
        val mayModerate=mayManageChatTarget(currentUserId,myRole,siteRole,member.userId,member.role)
        val atName = member.username.takeIf { it.isNotBlank() } ?: member.displayName
        val roleDesc = if (member.role == "owner") "群主" else if (member.role == "admin") "管理员" else "普通成员"

        val actionList = remember(member, isOwner, mayModerate) {
            mutableListOf<DialogActionItem>().apply {
                // @Ta
                add(
                    DialogActionItem(
                        title = "@$atName",
                        subtitle = "在群聊中提及 Ta",
                        onClick = { onMemberClick(member) }
                    )
                )

                // 禁言操作
                if (mayModerate) {
                    add(
                        DialogActionItem(
                            title = "禁言 1 小时",
                            subtitle = "限制该成员在当前群内发言 60 分钟",
                            onClick = { onMuteMember(member.userId, 60) }
                        )
                    )
                }

                // 群主授权操作
                if (isOwner && member.role != "owner") {
                    val isCurrentlyAdmin = member.role == "admin"
                    add(
                        DialogActionItem(
                            title = if (isCurrentlyAdmin) "撤销管理员" else "设为管理员",
                            subtitle = if (isCurrentlyAdmin) "降为普通成员权限" else "赋予群成员管理与禁言权限",
                            onClick = {
                                onUpdateRole(member.userId, if (isCurrentlyAdmin) "member" else "admin")
                            }
                        )
                    )
                }

                // 移出群聊
                if (mayModerate && member.role != "owner") {
                    add(
                        DialogActionItem(
                            title = "移出群聊",
                            subtitle = "将该成员踢出当前群组",
                            isDanger = true,
                            onClick = { onKickMember(member.userId) }
                        )
                    )
                }
            }
        }

        DeepActionDialog(
            onDismissRequest = { selectedMemberForAction = null },
            title = "成员管理",
            subtitle = "@$atName · $roleDesc",
            actions = actionList
        )
    }

    // 退出群聊确认 (统一极简液态质感)
    if (showLeaveConfirm) {
        DeepConfirmDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = "退出群聊",
            message = "确定要退出群聊「$roomTitle」吗？退出后将无法接收该群的后续消息。",
            confirmText = "确定退出",
            dismissText = "取消",
            isDanger = true,
            onConfirm = {
                showLeaveConfirm = false
                onLeaveGroup()
            }
        )
    }
}
