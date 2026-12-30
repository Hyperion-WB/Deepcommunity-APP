package top.deepcommunity.app.ui.profile

import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import top.deepcommunity.app.core.designsystem.component.ListSkeleton
import top.deepcommunity.app.core.designsystem.component.GlassPagerTabs
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.component.communityRow
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import top.deepcommunity.app.core.common.adaptiveDialogSpacing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import top.deepcommunity.app.ui.navigation.LocalTabletWindow
import top.deepcommunity.app.core.designsystem.component.viewportTopFeather
import top.deepcommunity.app.core.designsystem.component.viewportEdgeFeather
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import top.deepcommunity.app.ui.profile.FollowListBottomSheet
import top.deepcommunity.app.ui.profile.PrivacyDndBottomSheet
import top.deepcommunity.app.ui.profile.UserProfileBottomSheet
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import top.deepcommunity.app.core.designsystem.component.DeepConfirmDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import top.deepcommunity.app.data.model.BlockedUserDto
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.theme.AccentOnline
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.ui.home.PostCard
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onLogoutSuccess: () -> Unit,
    onPostClick: (String) -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel(),
    onAccountSecurity: (() -> Unit)? = null,
    onInteractionSettings: (() -> Unit)? = null,
    onOpenIdentityDraft: ((String) -> Unit)? = null,
    removedPostId: String = "",
    removedPostHandled: (String) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val pagerState = rememberPagerState { 3 }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, viewModel) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.ensureCheckinStatus()
            while (true) {
                delay(siteMidnightDelay())
                viewModel.loadCheckinStatus()
            }
        }
    }
    var previewUrl by rememberSaveable { mutableStateOf<String?>(null) }
    top.deepcommunity.app.core.designsystem.component.ImageViewerDialog(previewUrl, cacheSessionMedia = true) { previewUrl = null }
    val accountId = uiState.user?.id
    var pickerOwner by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val chooseAvatar = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null && accountId != null && accountId == pickerOwner) viewModel.updateAvatar(uri)
        pickerOwner = null
    }
    val annualVm = if (accountId != null) hiltViewModel<AnnualReportViewModel>(key = "profile-annual:$accountId") else null
    val annualState = annualVm?.state?.collectAsState()?.value
    LaunchedEffect(lifecycle, annualVm, accountId) {
        if (annualVm == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { annualVm.checkAvailability() }
    }
    val awardsVm = if (accountId != null) hiltViewModel<AvatarAwardsViewModel>(key = "profile-awards:$accountId") else null
    val awardsState = awardsVm?.state?.collectAsState()?.value
    LaunchedEffect(lifecycle, awardsVm, accountId) {
        if (awardsVm == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                awardsVm.checkProfile()
                delay(60_000L)
            }
        }
    }
    val identityCardVm = if (accountId != null) hiltViewModel<IdentityCardStudioViewModel>(key = "profile-identity-card:$accountId") else null
    val identityCardState = identityCardVm?.state?.collectAsState()?.value
    LaunchedEffect(lifecycle, identityCardVm, accountId) {
        if (identityCardVm == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                identityCardVm.checkGate()
                delay(60_000L)
            }
        }
    }
    val shelfViewModel = if (accountId != null) hiltViewModel<OwnShelfViewModel>(key = "profile-shelf:$accountId") else null
    val shelfState = shelfViewModel?.state?.collectAsState()?.value
    // A successful page change gets a fresh inner viewport; loading/error
    // never advances the page and therefore never moves the current scroll.
    val postsPosition = androidx.compose.runtime.key(accountId, uiState.postsPage) { rememberLazyListState() }
    val collectionsPosition = androidx.compose.runtime.key(accountId) { rememberLazyListState() }
    var followListTab by remember { mutableStateOf<Int?>(null) }
    var showPrivacyDndSheet by remember { mutableStateOf(false) }
    var selectedOtherUserId by remember { mutableStateOf<String?>(null) }
    var selectedOtherUsername by remember { mutableStateOf<String?>(null) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(removedPostId, accountId) {
        if (removedPostId.isNotBlank() && accountId != null) {
            viewModel.invalidateRemovedPost(removedPostId)
            removedPostHandled(removedPostId)
        }
    }
    LaunchedEffect(pagerState, viewModel, shelfViewModel, accountId) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            when (page) {
                0 -> viewModel.ensureMyPosts()
                1 -> shelfViewModel?.ensureCollections()
                2 -> shelfViewModel?.ensureSeriesLoaded()
                else -> Unit
            }
        }
    }

    LaunchedEffect(key1 = true) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is ProfileEvent.LogoutSuccess -> onLogoutSuccess()
                is ProfileEvent.ShowToast -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    val profileListHeight = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.62f)
        .coerceIn(280f, 640f).dp
    val profileScrollState = androidx.compose.runtime.key(accountId) { rememberLazyListState() }
    // One set of actions, data and pager state serves both the compact page
    // and the expanded profile workspace. No duplicate ViewModels or feeds.
    val listMotion = rememberThemeMotionAllowed()
    val pagerMemory = rememberSaveableStateHolder()
    val identityCard: @Composable () -> Unit = {
                CompactProfileCard(
                    state = uiState,
                    frameCode = awardsState?.profileFrame,
                    medalName = awardsState?.wornMedal?.name,
                    onAvatarClick = {
                        if (accountId != null && !uiState.isUploadingAvatar) {
                            pickerOwner = accountId
                            try {
                                chooseAvatar.launch("image/*")
                            } catch (_: android.content.ActivityNotFoundException) {
                                pickerOwner = null
                                coroutineScope.launch { snackbarHostState.showSnackbar("未找到图片选择器") }
                            }
                        }
                    },
                    onEdit = { viewModel.setShowEditDialog(true) },
                    onFollowing = { followListTab = 0 },
                    onFollowers = { followListTab = 1 },
                    onPrivacy = { showPrivacyDndSheet = true },
                    onCheckIn = viewModel::checkIn,
                    onRetryCheckin = viewModel::loadCheckinStatus,
                    onMakeup = viewModel::makeupCheckin,
                )
    }
    val profileTabs: @Composable () -> Unit = {
                GlassPagerTabs(
                    tabs = listOf("我的动态", "我的收藏", "我的专栏"),
                    pagerState = pagerState,
                    adaptiveLabels = true
                )
    }
    val profileContent: @Composable (Modifier) -> Unit = { contentModifier ->
        pagerMemory.SaveableStateProvider("profile-content:${accountId ?: "guest"}") {
                HorizontalPager(
                    state = pagerState,
                    modifier = contentModifier
                ) { page ->
                    if (page != 0) {
                        if (shelfState != null && shelfViewModel != null && accountId != null) {
                            androidx.compose.runtime.key(accountId) {
                                if (page == 1) OwnCollectionPane(shelfState, shelfViewModel, collectionsPosition, onPostClick)
                                else OwnSeriesPane(shelfState, shelfViewModel, onPostClick)
                            }
                        } else {
                            ListSkeleton()
                        }
                        return@HorizontalPager
                    }
                    val sameOwner = accountId != null && uiState.postsAccount == accountId
                    val cold = !sameOwner || (!uiState.postsLoaded && uiState.postsFailedPage == null)
                    val list = if (sameOwner) uiState.myPosts else emptyList()
                    Column(Modifier.fillMaxSize()) {
                        // Keep the pager present through the first load, errors, and refresh.
                        // Its controls do not displace the list as requests settle.
                        OwnPostsPagerRow(
                            page = if (sameOwner) uiState.postsPage else 1,
                            pageCount = if (sameOwner) uiState.postsPageCount else null,
                            hasNext = sameOwner && uiState.postsLoaded && uiState.postsHasNext,
                            pending = if (cold) 1 else uiState.postsPendingPage,
                            failedPage = if (sameOwner) uiState.postsFailedPage else null,
                            onPrevious = viewModel::previousMyPostsPage,
                            onNext = viewModel::nextMyPostsPage,
                            onRetry = viewModel::retryMyPostsPage,
                        )
                        if (cold) {
                            Box(Modifier.fillMaxWidth().weight(1f)) { ListSkeleton(feed = true) }
                        } else if (list.isEmpty()) {
                            if (uiState.postsLoaded || uiState.postsFailedPage != null) {
                                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                    Text(
                                        if (uiState.postsFailedPage != null) "本次未加载完成，请重试"
                                        else if (uiState.postsPage == 1) "暂未发布任何动态" else "这页没有动态",
                                        fontSize = 13.sp, color = DeepTheme.extended.textSecondary,
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = postsPosition,
                                modifier = Modifier.fillMaxWidth().weight(1f)
                                    .viewportTopFeather { postsPosition.canScrollBackward },
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 18.dp, top = 4.dp)
                            ) {
                                items(list, key = { it.id }, contentType = { "profile-post" }) { post ->
                                    PostCard(
                                        post = post,
                                        onClick = { onPostClick(post.id) },
                                        onLikeClick = null,
                                        onImageClick = { previewUrl = it },
                                        modifier = if (listMotion) Modifier.animateItem(fadeInSpec = tween(140), fadeOutSpec = null,
                                            placementSpec = tween(205)) else Modifier
                                    )
                                }
                            }
                        }
                    }
                }
        }
    }
    val profileSettings: LazyListScope.() -> Unit = {
            if (annualState?.year != null && annualVm != null) {
                item(key = "profile-annual-report", contentType = "profile-setting") {
                    ShelfRow("${annualState.year} 年度星图", "私人年度报告 · 跨年限定", icon = Icons.Default.Star, onClick = annualVm::open)
                }
            }
            if (awardsState?.frameEnabled == true && awardsVm != null) {
                item(key = "profile-avatar-frames", contentType = "profile-setting") {
                    ShelfRow("头像框展览墙", "解锁 · 领取与佩戴", icon = Icons.Default.AccountBox,
                        onClick = awardsVm::openFrames)
                }
            }
            if (awardsVm != null) {
                item(key = "profile-medals", contentType = "profile-setting") {
                    ShelfRow("我的成就勋章", "已获得 · 佩戴展示", icon = Icons.Default.Star,
                        onClick = awardsVm::openMedals)
                }
            }

            if (identityCardState?.enabled == true && identityCardVm != null) {
                item(key = "profile-identity-card", contentType = "profile-setting") {
                    ShelfRow("社区身份卡", "收藏背景 · 个性化展示 · 分享", icon = Icons.Default.AccountBox,
                        onClick = identityCardVm::open)
                }
            }

            item(key = "profile-blocked-users", contentType = "profile-setting") {
                ShelfRow(
                    "黑名单与消息屏蔽",
                    "管理已屏蔽的用户",
                    icon = Icons.Default.Block,
                    onClick = { viewModel.toggleBlocksSheet(true) }
                )
            }

            if (onAccountSecurity != null) {
                item(key = "profile-account-security") {
                    ShelfRow("账号安全", "密码、邮箱与账号注销", icon = Icons.Outlined.Security, onClick = onAccountSecurity)
                }
            }

            if (onInteractionSettings != null) {
                item(key = "profile-interaction-settings", contentType = "profile-setting") {
                    ShelfRow("交互与体验", "触感反馈与预测性返回", icon = Icons.Outlined.Settings,
                        onClick = onInteractionSettings)
                }
            }

            // 退出登录按钮（增加极客二次防误触确认）
            item(key = "profile-sign-out", contentType = "profile-setting") {
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DeepTheme.extended.surfaceElevated)
                        .clickable { showLogoutConfirmDialog = true }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "退出登录",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        BoxWithConstraints(Modifier.fillMaxSize().communityCanvas().padding(paddingValues)) {
            val window = LocalTabletWindow.current
            val compactProfile = window.compactLandscape &&
                maxWidth.value >= 615f + (LocalDensity.current.fontScale.coerceIn(1f, 2f) - 1f) * 200f
            val desktopProfile = compactProfile || (window.medium &&
                maxWidth.value >= 796f + (LocalDensity.current.fontScale.coerceIn(1f, 2f) - 1f) * 240f)
            if (desktopProfile) {
                // Identity and account controls stay at the left while the
                // user's posts/collections/series own a full-height reader.
                val profileWidth = if (compactProfile) (maxWidth.value * .36f).coerceIn(220f, 275f).dp
                    else (maxWidth.value * .36f).coerceIn(300f, 390f).dp
                Row(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = if (compactProfile) 9.dp else 18.dp,
                    vertical = if (compactProfile) 6.dp else 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (compactProfile) 9.dp else 18.dp)) {
                    LazyColumn(
                        state = profileScrollState,
                        modifier = Modifier.width(profileWidth).fillMaxHeight().viewportEdgeFeather(
                            topDepth = 20.dp, showTop = { profileScrollState.canScrollBackward },
                            bottomDepth = 28.dp, showBottom = { profileScrollState.canScrollForward }),
                        verticalArrangement = Arrangement.spacedBy(11.dp),
                        contentPadding = PaddingValues(bottom = 26.dp)
                    ) {
                        item(key = "profile-heading") {
                            Text("个人中心", style = if (compactProfile) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                        }
                        item(key = "identity", contentType = "identity") { identityCard() }
                        item(key = "profile-settings-heading") {
                            Text("个人与设置", Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        profileSettings()
                    }
                    Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = .44f)))
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(if (compactProfile) 5.dp else 12.dp)) {
                        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("我的内容", style = if (compactProfile) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                                if (!compactProfile) Text("动态、收藏与专栏", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        profileTabs()
                        profileContent(Modifier.weight(1f).fillMaxWidth())
                    }
                }
            } else {
                LazyColumn(
                    state = profileScrollState,
                    modifier = Modifier.fillMaxSize().viewportEdgeFeather(
                        topDepth = 24.dp,
                        showTop = { profileScrollState.canScrollBackward },
                        bottomDepth = 30.dp,
                        showBottom = { profileScrollState.canScrollForward },
                    ),
                    contentPadding = PaddingValues(bottom = if (LocalTabletWindow.current.sideNavigation) 24.dp else 100.dp,
                        start = 16.dp, end = 16.dp, top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "identity", contentType = "identity") { identityCard() }
                    item(key = "profile-segments") { profileTabs() }
                    item(key = "profile-content", contentType = "profile-content") {
                        profileContent(Modifier.fillMaxWidth().height(profileListHeight))
                    }
                    profileSettings()
                }
            }
        }

        if (annualState?.open == true && annualVm != null) {
            AnnualReportDialog(annualState, annualVm)
        }
        if (awardsState?.panel != null && awardsVm != null) {
            AvatarAwardsDialog(awardsState, awardsVm, uiState.user?.avatarUrl,
                uiState.user?.nickname ?: uiState.user?.username)
        }
        if (identityCardState?.open == true && identityCardVm != null) {
            IdentityCardStudioDialog(identityCardState, identityCardVm, onOpenIdentityDraft)
        }

        // 退出登录防误触确认对话框 (统一极简液态质感)
        if (showLogoutConfirmDialog) {
            DeepConfirmDialog(
                onDismissRequest = { showLogoutConfirmDialog = false },
                title = "退出登录",
                message = "确定要退出当前账号吗？退出后需重新输入凭证登录。",
                confirmText = "确定退出",
                dismissText = "取消",
                isDanger = true,
                onConfirm = {
                    showLogoutConfirmDialog = false
                    viewModel.logout()
                }
            )
        }

        // 黑名单抽屉
        if (uiState.showBlocksSheet) {
            val blocksSheetState = rememberModalBottomSheetState()
            GlassBottomSheet(
                onDismissRequest = { viewModel.toggleBlocksSheet(false) },
                sheetState = blocksSheetState
            ) {
                BlockedUsersSheetContent(
                    blockedUsers = uiState.blockedUsers,
                    isLoading = uiState.isLoadingBlocks,
                    onUnblock = viewModel::unblockUser
                )
            }
        }

        // 修改资料 Dialog
        if (uiState.showEditDialog) {
            EditProfileDialog(
                currentNickname = uiState.user?.nickname ?: uiState.user?.username ?: "",
                currentBio = uiState.user?.bio ?: "",
                isUpdating = uiState.isUpdatingProfile,
                onDismiss = { viewModel.setShowEditDialog(false) },
                onConfirm = { nick, bio -> viewModel.updateProfile(nick, bio) }
            )
        }

        // 关注与粉丝列表抽屉
        followListTab?.let { tabIndex ->
            FollowListBottomSheet(
                username = uiState.user?.username.orEmpty(),
                initialTab = tabIndex,
                userRepository = viewModel.userRepo,
                onDismissRequest = { followListTab = null },
                onUserClick = { userIdent ->
                    followListTab = null
                    selectedOtherUsername = userIdent
                }
            )
        }

        // 隐私与夜间免打扰抽屉
        if (showPrivacyDndSheet) {
            PrivacyDndBottomSheet(
                onDismissRequest = { showPrivacyDndSheet = false }
            )
        }

        // 他人个人主页弹窗
        (selectedOtherUsername ?: selectedOtherUserId)?.let { _ ->
            UserProfileBottomSheet(
                username = selectedOtherUsername,
                userId = selectedOtherUserId,
                userRepository = viewModel.userRepo,
                onDismissRequest = {
                    selectedOtherUserId = null
                    selectedOtherUsername = null
                }
            )
        }
    }
}

@Composable
private fun OwnPostsPagerRow(
    page: Int,
    pageCount: Int?,
    hasNext: Boolean,
    pending: Int?,
    failedPage: Int?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 4.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(onClick = onPrevious, enabled = page > 1 && pending == null) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "上一页", Modifier.size(18.dp))
        }
        val label = when {
            pending != null -> "正在加载第 " + pending + " 页"
            failedPage != null -> "加载失败，重试"
            pageCount != null && pageCount >= page -> "第 " + page + " / " + pageCount + " 页"
            else -> "第 " + page + " 页"
        }
        Text(label, modifier = Modifier.weight(1f)
            .then(if (failedPage != null && pending == null) Modifier.clickable(onClick = onRetry) else Modifier)
            .padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp, fontWeight = FontWeight.Medium)
        GlassIconButton(onClick = onNext, enabled = hasNext && pending == null) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, "下一页", Modifier.size(18.dp))
        }
    }
}

/** A two-line identity, an optional bio and flat shortcuts; no stacked banners. */
@Composable
private fun CompactProfileCard(
    state: ProfileUiState,
    frameCode: String? = null,
    medalName: String? = null,
    onAvatarClick: () -> Unit,
    onEdit: () -> Unit,
    onFollowing: () -> Unit,
    onFollowers: () -> Unit,
    onPrivacy: () -> Unit,
    onCheckIn: () -> Unit,
    onRetryCheckin: () -> Unit,
    onMakeup: () -> Unit,
) {
    val user = state.user
    val colors = MaterialTheme.colorScheme
    val motion = rememberThemeMotionAllowed()
    val avatarTouch = remember { MutableInteractionSource() }
    val avatarPressed by avatarTouch.collectIsPressedAsState()
    val avatarScale by animateFloatAsState(
        targetValue = if (motion && avatarPressed) 0.97f else 1f,
        animationSpec = DeepMotion.press(avatarPressed),
        label = "profile-avatar-press"
    )
    GlassBox(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth(), elevation = 0.dp) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier.size(if (frameCode != null) 61.dp else 48.dp).clip(RoundedCornerShape(14.dp)).clickable(
                        interactionSource = avatarTouch,
                        indication = null,
                        enabled = user != null && !state.isUploadingAvatar,
                        onClickLabel = "选择图片更换头像",
                        onClick = onAvatarClick,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.scale(if (motion) avatarScale else 1f)) {
                        UserAvatar(
                            avatarUrl = user?.avatarUrl,
                            displayName = user?.nickname?.takeIf { it.isNotBlank() } ?: user?.username ?: "D",
                            size = if (frameCode != null) 60.dp else 46.dp,
                            frameCode = frameCode,
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        user?.nickname?.takeIf { it.isNotBlank() } ?: user?.username ?: "我的账户",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = if (LocalDensity.current.fontScale >= 1.3f) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (user != null) {
                        Text(
                            text = "Lv.${user.level}  ·  @${user.username}",
                            style = MaterialTheme.typography.labelMedium,
                            color = DeepTheme.extended.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        medalName?.takeIf { it.isNotBlank() }?.let { medal ->
                            Text(medal, style = MaterialTheme.typography.labelSmall, color = colors.primary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                GlassIconButton(liveGlass = true, enabled = user != null, onClick = onEdit) {
                    Icon(Icons.Default.Edit, "编辑资料", Modifier.size(16.dp))
                }
            }

            user?.bio?.trim()?.takeIf { it.isNotEmpty() }?.let { bio ->
                var expanded by rememberSaveable(user?.id, bio) { mutableStateOf(false) }
                var truncated by remember(user?.id, bio) { mutableStateOf(false) }
                val expandable = expanded || truncated
                val bioAction = if (expanded) "收起简介" else "展开完整简介"
                Row(
                    Modifier.fillMaxWidth()
                        .then(if (motion) Modifier.animateContentSize(tween(230, easing = DeepMotion.glide)) else Modifier)
                        .heightIn(min = 48.dp)
                        .then(
                            if (expandable) Modifier.clip(RoundedCornerShape(10.dp)).clickable(
                                role = Role.Button,
                                onClickLabel = bioAction,
                                onClick = { expanded = !expanded },
                            )
                            else Modifier
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = bio,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = DeepTheme.extended.textSecondary,
                        maxLines = if (expanded) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { if (!expanded) truncated = it.hasVisualOverflow },
                    )
                    if (expandable) {
                        Icon(
                            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.padding(start = 6.dp).size(17.dp),
                            tint = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            ProfileActionRail(
                following = user?.followingCount?.toString(),
                followers = user?.followersCount?.toString(),
                onFollowing = onFollowing,
                onFollowers = onFollowers,
                onPrivacy = onPrivacy,
            )

            if (user != null) {
                CompactProfileCheckin(state, onCheckIn, onRetryCheckin, onMakeup)
            }
        }
    }
}

@Composable
private fun CompactProfileCheckin(
    state: ProfileUiState,
    onCheckIn: () -> Unit,
    onRetry: () -> Unit,
    onMakeup: () -> Unit,
) {
    val history = state.checkinStatus
    val colors = MaterialTheme.colorScheme
    val metadata: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (history != null) {
                Text(
                    "连续 ${history.streak} 天 · 最高 ${history.bestStreak} 天",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurface,
                )
                if (history.makeupLeft > 0) {
                    Box(
                        modifier = Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button, onClickLabel = "一键补签", onClick = onMakeup),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            "一键补签 · 剩 ${history.makeupLeft} 次",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                        )
                    }
                } else {
                    Text(
                        "补签机会 0 次",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeepTheme.extended.textSecondary,
                    )
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        val stack = maxWidth.value < 236f * fontScale.coerceAtLeast(1f)
        val action: @Composable () -> Unit = { ProfileCheckinAction(state, onCheckIn, onRetry) }
        if (stack) {
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { action() }
                if (history != null) metadata(Modifier.padding(vertical = 3.dp))
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                metadata(Modifier.weight(1f))
                action()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileDialog(
    currentNickname: String,
    currentBio: String,
    isUpdating: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var nickname by rememberSaveable { mutableStateOf(currentNickname) }
    var bio by rememberSaveable { mutableStateOf(currentBio) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().imePadding(),
            contentAlignment = Alignment.Center
        ) {
            val spacing = adaptiveDialogSpacing(maxWidth.value, LocalDensity.current.fontScale)
            GlassBox(
                modifier = Modifier.padding(horizontal = spacing.edgeDp.dp).widthIn(max = 480.dp)
                    .fillMaxWidth().heightIn(max = maxHeight),
                shape = RoundedCornerShape(24.dp),
                backgroundColor = DeepTheme.extended.surfaceElevated,
                elevation = 20.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(spacing.panelDp.dp)
                ) {
                    Text(
                        text = "修改个人资料",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "昵称",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = DeepTheme.extended.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = DeepTheme.extended.border
                        )
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "个人简介",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = DeepTheme.extended.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = DeepTheme.extended.border
                        )
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, DeepTheme.extended.border, RoundedCornerShape(12.dp))
                                .clickable(enabled = !isUpdating, onClick = onDismiss)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "取消",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = DeepTheme.extended.textSecondary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable(enabled = !isUpdating) { onConfirm(nickname, bio) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isUpdating) {
                                GlassWaitingMark(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text(
                                    text = "保存",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary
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
private fun BlockedUsersSheetContent(
    blockedUsers: List<BlockedUserDto>,
    isLoading: Boolean,
    onUnblock: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "黑名单管理",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${blockedUsers.size} 人",
                fontSize = 12.sp,
                color = DeepTheme.extended.textTertiary
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassWaitingMark(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
        } else if (blockedUsers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "暂无被屏蔽的用户",
                    fontSize = 13.sp,
                    color = DeepTheme.extended.textTertiary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(blockedUsers, key = { it.id }) { user ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DeepTheme.extended.surfaceElevated)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UserAvatar(
                                avatarUrl = user.finalAvatarUrl,
                                displayName = user.displayName,
                                size = 36.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = user.displayName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "@${user.username}",
                                    fontSize = 11.sp,
                                    color = DeepTheme.extended.textTertiary
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .border(0.8.dp, DeepTheme.extended.border, RoundedCornerShape(8.dp))
                                .clickable { onUnblock(user.username) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "解除屏蔽",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}
