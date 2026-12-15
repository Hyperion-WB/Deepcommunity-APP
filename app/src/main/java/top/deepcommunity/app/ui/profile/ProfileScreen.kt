package top.deepcommunity.app.ui.profile

import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.QrCodeScanner
import top.deepcommunity.app.ui.admin.mobileAdminScope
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onLogoutSuccess: () -> Unit,
    onPostClick: (String) -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel(),
    onAccountSecurity: (() -> Unit)? = null,
    onWebsiteQrLogin: (() -> Unit)? = null,
    onAdminWorkspace: (() -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val pagerState = rememberPagerState { 3 }
    val accountId = uiState.user?.id
    val shelfViewModel = if (accountId != null) hiltViewModel<OwnShelfViewModel>(key = "profile-shelf:$accountId") else null
    val shelfState = shelfViewModel?.state?.collectAsState()?.value
    val postsPosition = rememberLazyListState()
    val collectionsPosition = rememberLazyListState()
    var followListTab by remember { mutableStateOf<Int?>(null) }
    var showPrivacyDndSheet by remember { mutableStateOf(false) }
    var selectedOtherUserId by remember { mutableStateOf<String?>(null) }
    var selectedOtherUsername by remember { mutableStateOf<String?>(null) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState, viewModel, shelfViewModel) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            when (page) {
                0 -> viewModel.refreshMyPosts()
                1 -> shelfViewModel?.refreshCollections()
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
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .communityCanvas()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 100.dp, start = 16.dp, end = 16.dp, top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 顶部名片卡片
            item(key = "identity", contentType = "identity") {
                val user = uiState.user
                GlassBox(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // 个人头像纯净展示（仅支持网页端修改，点击轻提示）
                            val avatarInteractionSource = remember { MutableInteractionSource() }
                            val isAvatarPressed by avatarInteractionSource.collectIsPressedAsState()
                            val avatarScale by animateFloatAsState(
                                targetValue = if (isAvatarPressed) 0.94f else 1f,
                                animationSpec = DeepMotion.bouncy(),
                                label = "avatar_press_scale"
                            )

                            Box(
                                modifier = Modifier
                                    .scale(avatarScale)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = avatarInteractionSource,
                                        indication = null
                                    ) {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("个人头像需前往社区网页端更换 (deepcommunity.top)")
                                        }
                                    }
                            ) {
                                UserAvatar(
                                    avatarUrl = user?.avatarUrl,
                                    displayName = user?.nickname ?: user?.username ?: "D",
                                    size = 64.dp
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user?.nickname ?: user?.username ?: "社区居民",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                // 等级放在用户名和唯一ID中间，独立一行避免被横向挤压变形
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                        .border(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Lv.${user?.level ?: 1}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = "@${user?.username ?: "user"}",
                                    fontSize = 12.sp,
                                    color = DeepTheme.extended.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                // 编辑资料入口
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { viewModel.setShowEditDialog(true) }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "编辑资料",
                                        tint = DeepTheme.extended.textSecondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "修改资料",
                                        fontSize = 11.sp,
                                        color = DeepTheme.extended.textSecondary
                                    )
                                }
                            }

                            // 每日签到（已签到显示静止状态标签，未签到显示操作按钮）
                            val isChecked = uiState.isCheckedIn
                            if (isChecked) {
                                // 已经签到：不再显示打卡按钮，仅展示已签到状态胶囊
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF10B981).copy(alpha = 0.10f))
                                        .border(0.8.dp, Color(0xFF10B981).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "已签到",
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "今日已签到",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF10B981)
                                    )
                                }
                            } else {
                                // 未签到：显示每日签到操作按钮
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                        .clickable(
                                            enabled = !uiState.isCheckingIn,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewModel.checkIn()
                                            }
                                        )
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (uiState.isCheckingIn) {
                                        GlassWaitingMark(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(15.dp),
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Bolt,
                                                contentDescription = "每日签到",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "每日签到",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 个人简介 (Bio)
                        val bio = user?.bio?.takeIf { it.isNotBlank() } ?: "这个人很神秘，还没有填写个人简介～"
                        Spacer(modifier = Modifier.height(14.dp))
                        var expandedBio by rememberSaveable(user?.id, bio) { mutableStateOf(false) }
                        var longBio by remember(user?.id, bio) { mutableStateOf(false) }
                        Text(
                            text = bio,
                            modifier = Modifier.fillMaxWidth().animateContentSize(tween(175)),
                            fontSize = 13.sp,
                            color = DeepTheme.extended.textSecondary,
                            lineHeight = 18.sp,
                            maxLines = if (expandedBio) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { if (!expandedBio) longBio = it.hasVisualOverflow }
                        )
                        if (expandedBio || longBio) {
                            TextButton(onClick = { expandedBio = !expandedBio }) {
                                Text(if (expandedBio) "收起简介" else "展开完整简介")
                            }
                        }

                        // 关注、粉丝与隐私设置数据统计栏
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(DeepTheme.extended.surfaceElevated.copy(alpha = 0.5f))
                                .border(0.8.dp, DeepTheme.extended.border, RoundedCornerShape(12.dp))
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { followListTab = 0 }
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${user?.followingCount ?: 0}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "关注",
                                    fontSize = 11.sp,
                                    color = DeepTheme.extended.textSecondary
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(width = 1.dp, height = 22.dp)
                                    .background(DeepTheme.extended.border)
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { followListTab = 1 }
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${user?.followersCount ?: 0}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "粉丝",
                                    fontSize = 11.sp,
                                    color = DeepTheme.extended.textSecondary
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(width = 1.dp, height = 22.dp)
                                    .background(DeepTheme.extended.border)
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showPrivacyDndSheet = true }
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Security,
                                    contentDescription = "隐私设置",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "隐私与免打扰",
                                    fontSize = 11.sp,
                                    color = DeepTheme.extended.textSecondary
                                )
                            }
                        }

                        // 连续打卡与补签战绩横条
                        val checkin = uiState.checkinStatus
                        if (checkin != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(0.8.dp, DeepTheme.extended.border, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "连续打卡 ${checkin.streak} 天 (最高 ${checkin.bestStreak} 天)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "剩余补签机会: ${checkin.makeupLeft} 次",
                                            fontSize = 10.sp,
                                            color = DeepTheme.extended.textTertiary
                                        )
                                    }
                                }
                                if (checkin.makeupLeft > 0) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                            .clickable { viewModel.makeupCheckin() }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(text = "一键补签", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val canManage = mobileAdminScope(uiState.user?.role) != null && onAdminWorkspace != null
            if (accountId != null && (onWebsiteQrLogin != null || canManage)) {
                item(key = "profile-mobile-tools") {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        onWebsiteQrLogin?.let { scan ->
                            ShelfRow("扫一扫登录网站", "用手机确认电脑端登录", icon = Icons.Outlined.QrCodeScanner, onClick = scan)
                        }
                        if (canManage) onAdminWorkspace?.let { openAdmin ->
                            ShelfRow("管理工作台", "举报、公告与站点管理", icon = Icons.Outlined.AdminPanelSettings, onClick = openAdmin)
                        }
                    }
                }
            }

            item(key = "profile-segments") {
                GlassPagerTabs(
                    tabs = listOf("我的动态", "我的收藏", "我的专栏"),
                    pagerState = pagerState
                )
            }

            // 动态、收藏和专栏支持左右滑动切换
            item {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(profileListHeight)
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
                    val list = uiState.myPosts
                    if (uiState.isLoadingList && list.isEmpty()) {
                        ListSkeleton(feed = true)
                    } else if (list.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "暂未发布任何动态",
                                fontSize = 13.sp,
                                color = DeepTheme.extended.textTertiary
                            )
                        }
                    } else {
                        LazyColumn(
                            state = postsPosition,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 60.dp)
                        ) {
                            items(list, key = { it.id }, contentType = { "profile-post" }) { post ->
                                PostCard(
                                    post = post,
                                    onClick = { onPostClick(post.id) },
                                    onLikeClick = null,
                                    onImageClick = { onPostClick(post.id) },
                                    modifier = Modifier.animateItem(fadeInSpec = tween(140), fadeOutSpec = null,
                                        placementSpec = tween(205))
                                )
                            }
                        }
                    }
                }
            }

            // 黑名单与消息屏蔽管理
            item {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .communityRow()
                        .clickable { viewModel.toggleBlocksSheet(true) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = null,
                            tint = DeepTheme.extended.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "黑名单与消息屏蔽",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "查看管理 ›",
                        fontSize = 12.sp,
                        color = DeepTheme.extended.textTertiary
                    )
                }
            }

            if (onAccountSecurity != null) {
                item(key = "profile-account-security") {
                    ShelfRow("账号安全", "密码、邮箱与账号注销", icon = Icons.Outlined.Security, onClick = onAccountSecurity)
                }
            }

            // 退出登录按钮（增加极客二次防误触确认）
            item {
                Spacer(modifier = Modifier.height(6.dp))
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
            val myIdLong = uiState.user?.id?.toLongOrNull() ?: 0L
            FollowListBottomSheet(
                userId = myIdLong,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileDialog(
    currentNickname: String,
    currentBio: String,
    isUpdating: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var nickname by remember { mutableStateOf(currentNickname) }
    var bio by remember { mutableStateOf(currentBio) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassBox(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                backgroundColor = DeepTheme.extended.surfaceElevated,
                elevation = 20.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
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
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, DeepTheme.extended.border, RoundedCornerShape(12.dp))
                                .clickable(enabled = !isUpdating, onClick = onDismiss),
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
                                .clickable(enabled = !isUpdating) { onConfirm(nickname, bio) },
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
