package top.deepcommunity.app

import androidx.activity.viewModels
import top.deepcommunity.app.ui.update.LocalCheckUpdates
import top.deepcommunity.app.ui.update.UpdateDialog
import top.deepcommunity.app.ui.update.UpdateViewModel
import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.os.Bundle
import android.os.Build
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import top.deepcommunity.app.core.common.AppHaptics
import top.deepcommunity.app.core.common.AppThemeMode
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.core.notification.DeepNotificationHelper
import top.deepcommunity.app.core.notification.GroupChatAlerts
import top.deepcommunity.app.core.notification.NoticeChatLaunch
import top.deepcommunity.app.core.notification.noticeOwnerFromJson
import top.deepcommunity.app.core.notification.readNoticeChat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import top.deepcommunity.app.ui.navigation.ACTION_SCAN_WEBSITE
import top.deepcommunity.app.ui.navigation.ACTION_CHAT
import top.deepcommunity.app.ui.navigation.ACTION_CREATE_POST
import top.deepcommunity.app.core.navigation.ExternalWebLinks
import top.deepcommunity.app.ui.navigation.AppNavHost
import top.deepcommunity.app.data.api.ChatApi
import top.deepcommunity.app.data.api.PerformanceStatusApi
import top.deepcommunity.app.ui.main.PerformanceGuardNoticeHost
import top.deepcommunity.app.ui.navigation.LocalSharedImageHandoff
import top.deepcommunity.app.ui.navigation.SharedImageChooser
import top.deepcommunity.app.ui.navigation.SharedImageIntakeViewModel
import top.deepcommunity.app.ui.navigation.SharedImageTarget
import top.deepcommunity.app.ui.navigation.hasSharedImageGrant
import top.deepcommunity.app.ui.navigation.isImageShare
import top.deepcommunity.app.ui.navigation.readSharedImage
import top.deepcommunity.app.ui.navigation.ExternalLaunch
import top.deepcommunity.app.ui.navigation.ExternalLaunchViewModel
import top.deepcommunity.app.ui.navigation.LaunchDestination
import top.deepcommunity.app.ui.navigation.LaunchStep
import top.deepcommunity.app.ui.navigation.REQUEST_CHAT_TAB
import top.deepcommunity.app.ui.navigation.Screen
import top.deepcommunity.app.ui.navigation.SharedText
import top.deepcommunity.app.ui.navigation.nextLaunchStep
import top.deepcommunity.app.launcher.DesktopIcons
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val updates: UpdateViewModel by viewModels()
    private val launches: ExternalLaunchViewModel by viewModels()
    private val sharedImages: SharedImageIntakeViewModel by viewModels()
    @Inject lateinit var imageShareChatApi: ChatApi
    @Inject lateinit var performanceStatusApi: PerformanceStatusApi
    private var openInbox by mutableStateOf(false)
    private var openGroupChats by mutableStateOf(false)
    private var openNoticeChat by mutableStateOf<NoticeChatLaunch?>(null)

    @Inject lateinit var groupAlerts: GroupChatAlerts

    override fun onResume() {
        super.onResume()
        DesktopIcons.refreshAsync(this)
        top.deepcommunity.app.core.notification.LiveUpdateSettings.onResume(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveLaunch(intent)
    }

    @Inject
    lateinit var tokenManager: TokenManager

    private fun receiveLaunch(source: Intent?) {
        source ?: return
        // Capture the session before reading an external payload; logout invalidates it.
        val generation = tokenManager.chatSessionGeneration.value
        when (source.action) {
            DeepNotificationHelper.ACTION_INBOX -> openInbox = true
            DeepNotificationHelper.ACTION_GROUP_CHATS -> openGroupChats = true
            DeepNotificationHelper.ACTION_CHAT_NOTICE -> if (tokenManager.isLoggedIn.value) {
                openNoticeChat = runCatching {
                    source.readNoticeChat(noticeOwnerFromJson(tokenManager.getCurrentUserJson()), generation)
                }.getOrNull()
            }
            ACTION_CREATE_POST -> launches.offer(ExternalLaunch.CreatePost, generation)
            ACTION_CHAT -> launches.offer(ExternalLaunch.Chats, generation)
            ACTION_SCAN_WEBSITE -> if (tokenManager.isLoggedIn.value) {
                launches.offer(ExternalLaunch.ScanWebsite, generation)
            } else {
                Toast.makeText(this, "请先登录 App，再从首页打开扫一扫", Toast.LENGTH_SHORT).show()
            }
            Intent.ACTION_SEND -> if (isImageShare(source.action, source.type)) {
                val image = source.readSharedImage()
                when {
                    !tokenManager.isLoggedIn.value ->
                        Toast.makeText(this, "请先登录，再从相册重新分享图片", Toast.LENGTH_SHORT).show()
                    image == null || !hasSharedImageGrant(image) ->
                        Toast.makeText(this, "无法读取图片，请从相册重新分享一张", Toast.LENGTH_SHORT).show()
                    else -> sharedImages.begin(applicationContext, image, generation) {
                        tokenManager.isLoggedIn.value && tokenManager.chatSessionGeneration.value == generation
                    }
                }
            } else (source.readSharedText() as? SharedText.Ready)?.let {
                launches.offer(ExternalLaunch.Share(it.text), generation)
                if (!tokenManager.isLoggedIn.value) {
                    Toast.makeText(this, "登录后可导入分享的文本", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) receiveLaunch(intent)
        if (intent?.action == Intent.ACTION_SEND) {
            // The original text doesn't need to remain in this Activity's current Intent.
            setIntent(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_MAIN))
        }
        groupAlerts.start()
        enableEdgeToEdge()
        // Keep the window edge-to-edge on pre-35 devices as well. System
        // cutouts exclude unsafe hit targets, not the application's canvas.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = supportedCutoutMode(Build.VERSION.SDK_INT)
            }
        }
        // Each page paints under the status icons; its own controls consume
        // the top inset. Keep icons visible and let the theme choose contrast.
        if (Build.VERSION.SDK_INT >= 29) window.isStatusBarContrastEnforced = false

        setContent {
            val view = LocalView.current
            val haptics = remember(view) { AppHaptics(view) }
            val themeMode by ThemeManager.themeMode.collectAsState()
            val isSystemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                AppThemeMode.FOLLOW_SYSTEM -> isSystemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            CompositionLocalProvider(
                LocalHapticFeedback provides haptics,
                LocalCheckUpdates provides { updates.checkForUpdates() }
            ) {
                DeepCommunityTheme(darkTheme = isDark) {
                    UpdateDialog(this@MainActivity, updates)
                    // Paint the entire window before any safe-content padding.
                    // Otherwise Surface's own background begins after the cutout
                    // and exposes the default white window in landscape/dark mode.
                    val landscape = navigationOwnsHorizontalInsets(LocalConfiguration.current.orientation)
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        Box(
                            Modifier.fillMaxSize().then(
                                if (landscape) Modifier
                                else Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                            )
                        ) {
                            // Landscape navigation places its camera/system-bar
                            // inset inside the themed rail or content canvas,
                            // and consumes it once for all descendants.
                            AppContent()
                            PerformanceGuardNoticeHost(
                                performanceStatusApi, lifecycle,
                                Modifier.align(Alignment.TopCenter).then(
                                    if (landscape) Modifier.windowInsetsPadding(
                                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                                    ) else Modifier
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun AppContent() {
        val isLoggedIn by tokenManager.isLoggedIn.collectAsState()
        val generation by tokenManager.chatSessionGeneration.collectAsState()
        val request by launches.request.collectAsState()
        LaunchedEffect(generation) { launches.discardStale(tokenManager.chatSessionGeneration.value) }

        val navController = rememberNavController()
        val startDestination = rememberSaveable {
            if (tokenManager.isLoggedIn.value) Screen.Main.route else Screen.Login.route
        }
        val entry by navController.currentBackStackEntryAsState()
        val route = entry?.destination?.route
        var routedGeneration by rememberSaveable { mutableLongStateOf(generation) }
        val eligible = request?.takeIf { it.generation == generation && routedGeneration == generation && isLoggedIn }
        val stagedImage = sharedImages.staged
        val imageEligible = isLoggedIn && routedGeneration == generation && stagedImage?.generation == generation
        LaunchedEffect(generation, isLoggedIn) {
            if (!isLoggedIn || sharedImages.staged?.generation?.let { it != generation } == true) sharedImages.clear()
        }


        LaunchedEffect(generation, isLoggedIn, route) {
            if (route == null) return@LaunchedEffect
            if (generation != routedGeneration || (!isLoggedIn && route != Screen.Login.route)) {
                // Remove the old entries and their ViewModels, including imported editor text.
                val fresh = if (tokenManager.isLoggedIn.value) Screen.Main.route else Screen.Login.route
                navController.navigate(fresh) {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
                routedGeneration = generation
            }
        }

        LaunchedEffect(openInbox, route, isLoggedIn) {
            if (!openInbox) return@LaunchedEffect
            if (!isLoggedIn) {
                openInbox = false
                return@LaunchedEffect
            }
            val current = entry ?: return@LaunchedEffect
            openInbox = false
            if (route == Screen.Main.route) {
                current.savedStateHandle[DeepNotificationHelper.REQUEST_INBOX] = true
            } else if (route != Screen.Login.route) {
                // Do not pop an in-progress draft just to show the inbox.
                navController.navigate(Screen.Inbox.route) { launchSingleTop = true }
            }
        }

        LaunchedEffect(openGroupChats, route, isLoggedIn) {
            if (!openGroupChats) return@LaunchedEffect
            if (!isLoggedIn) {
                openGroupChats = false
                return@LaunchedEffect
            }
            val current = entry ?: return@LaunchedEffect
            openGroupChats = false
            if (route == Screen.Main.route) {
                current.savedStateHandle[DeepNotificationHelper.REQUEST_GROUP_CHATS] = true
            } else if (route != Screen.Login.route) {
                navController.navigate(Screen.GroupChats.route) { launchSingleTop = true }
            }
        }

        // The notification carries only account-bound navigation identifiers. An
        // explicit Android intent (including an old notification) can never bypass
        // a current membership check or the destination's server authorization.
        LaunchedEffect(openNoticeChat, route, isLoggedIn, generation, routedGeneration) {
            val pending = openNoticeChat ?: return@LaunchedEffect
            fun current() = tokenManager.isLoggedIn.value &&
                tokenManager.chatSessionGeneration.value == pending.generation &&
                noticeOwnerFromJson(tokenManager.getCurrentUserJson()) == pending.owner &&
                openNoticeChat == pending
            if (!current()) {
                openNoticeChat = null
                return@LaunchedEffect
            }
            if (route == null || route == Screen.Login.route || generation != routedGeneration) return@LaunchedEffect
            val anchor = pending.anchor
            val allowed = try {
                withTimeoutOrNull(5_000) {
                    if (anchor.group) {
                        val response = imageShareChatApi.getGroups()
                        response.isSuccessful && response.body()?.any { it.id == anchor.conversation && it.isMember } == true
                    } else {
                        val response = imageShareChatApi.getConversations()
                        response.isSuccessful && response.body()?.any { it.id == anchor.conversation } == true
                    }
                } == true
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { false }
            if (!current()) return@LaunchedEffect
            openNoticeChat = null
            if (allowed && navController.currentBackStackEntry == entry) {
                val currentArgs = entry?.arguments
                if (route != Screen.ChatDetail.route ||
                    currentArgs?.getString("convId") != anchor.conversation ||
                    currentArgs?.getString("mentionId") != anchor.message) {
                    // A different anchor is a different navigation entry so the
                    // chat ViewModel receives it; back retains the previous page.
                    navController.navigate(Screen.ChatDetail.createRoute(anchor.conversation, anchor.message))
                }
            } else if (anchor.group) openGroupChats = true
            else openInbox = true
        }

        fun complete(id: Long, accept: (ExternalLaunch) -> Boolean) {
            launches.complete(id, tokenManager.chatSessionGeneration.value, tokenManager.isLoggedIn.value, accept)
        }

        LaunchedEffect(eligible?.id, entry) {
            val pending = eligible ?: return@LaunchedEffect
            if (launches.request.value?.id != pending.id ||
                tokenManager.chatSessionGeneration.value != pending.generation ||
                navController.currentBackStackEntry != entry
            ) return@LaunchedEffect
            val destination = when (route) {
                null -> null
                Screen.Login.route -> LaunchDestination.SIGN_IN
                Screen.Main.route -> LaunchDestination.MAIN
                Screen.CreatePost.route -> LaunchDestination.COMPOSER
                Screen.WebsiteQrLogin.route -> LaunchDestination.WEBSITE_SCAN
                Screen.CommunityChats.route, Screen.GroupChats.route -> LaunchDestination.CHATS
                else -> LaunchDestination.OTHER
            }
            when (nextLaunchStep(pending.launch, tokenManager.isLoggedIn.value, destination)) {
                LaunchStep.WAIT, LaunchStep.OFFER_IN_COMPOSER -> Unit
                LaunchStep.OPEN_COMPOSER -> {
                    navController.navigate(Screen.CreatePost.route) { launchSingleTop = true }
                    if (pending.launch === ExternalLaunch.CreatePost) complete(pending.id) { true }
                }
                LaunchStep.SHOW_CHAT_TAB -> complete(pending.id) {
                    entry?.savedStateHandle?.set(REQUEST_CHAT_TAB, true)
                    true
                }
                LaunchStep.OPEN_CHATS -> complete(pending.id) {
                    navController.navigate(Screen.CommunityChats.route) { launchSingleTop = true }
                    true
                }
                LaunchStep.OPEN_WEBSITE_SCAN -> complete(pending.id) {
                    navController.navigate(Screen.WebsiteQrLogin.route) { launchSingleTop = true }
                    true
                }
                LaunchStep.COMPLETE -> complete(pending.id) { true }
            }
        }

        ExternalWebLinks(generation) {
            CompositionLocalProvider(
                LocalSharedImageHandoff provides sharedImages.handoff.takeIf { imageEligible }
            ) {
                AppNavHost(
                    navController = navController,
                    startDestination = startDestination,
                    appLifecycle = lifecycle,
                    composerShare = eligible?.takeIf { route == Screen.CreatePost.route && it.launch is ExternalLaunch.Share },
                    resolveComposerShare = { id, accept ->
                        complete(id) { launch -> launch is ExternalLaunch.Share && accept(launch.text) }
                    }
                )
            }
            if (imageEligible && stagedImage != null && sharedImages.handoff == null && route != Screen.Login.route && route != null) {
                SharedImageChooser(stagedImage, imageShareChatApi, cancel = sharedImages::clear) { target ->
                    if (tokenManager.chatSessionGeneration.value == stagedImage.generation && tokenManager.isLoggedIn.value &&
                        sharedImages.offer(stagedImage, target)) {
                        val destination = when (target) {
                            SharedImageTarget.Post -> Screen.CreatePost.route
                            is SharedImageTarget.Chat -> Screen.ChatDetail.createRoute(target.id)
                        }
                        navController.navigate(destination) { launchSingleTop = true }
                    }
                }
            }
        }
    }
}
