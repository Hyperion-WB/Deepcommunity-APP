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
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import top.deepcommunity.app.core.common.AppHaptics
import top.deepcommunity.app.core.common.AppThemeMode
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.core.notification.DeepNotificationHelper
import top.deepcommunity.app.core.notification.GroupChatAlerts
import kotlinx.coroutines.flow.first
import top.deepcommunity.app.ui.navigation.AppNavHost
import top.deepcommunity.app.ui.navigation.Screen
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val updates: UpdateViewModel by viewModels()
    private var openInbox by mutableStateOf(false)
    private var openGroupChats by mutableStateOf(false)

    @Inject lateinit var groupAlerts: GroupChatAlerts

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == DeepNotificationHelper.ACTION_INBOX) openInbox = true
        if (intent.action == DeepNotificationHelper.ACTION_GROUP_CHATS) openGroupChats = true
    }

    @Inject
    lateinit var tokenManager: TokenManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openInbox = savedInstanceState == null && intent?.action == DeepNotificationHelper.ACTION_INBOX
        openGroupChats = savedInstanceState == null && intent?.action == DeepNotificationHelper.ACTION_GROUP_CHATS
        groupAlerts.start()
        enableEdgeToEdge()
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
                    Surface(
                        modifier = Modifier.fillMaxSize()
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        val isLoggedIn by tokenManager.isLoggedIn.collectAsState()
                        val startDestination = if (isLoggedIn) Screen.Main.route else Screen.Login.route
                        val navController = rememberNavController()

                        LaunchedEffect(openInbox) {
                            if (!openInbox) return@LaunchedEffect
                            openInbox = false
                            if (!isLoggedIn) return@LaunchedEffect
                            val entry = navController.currentBackStackEntry ?: return@LaunchedEffect
                            if (entry.destination.route == Screen.Main.route) {
                                entry.savedStateHandle[DeepNotificationHelper.REQUEST_INBOX] = true
                            } else if (entry.destination.route != Screen.Login.route) {
                                // Do not pop an in-progress draft just to show the inbox.
                                navController.navigate(Screen.Inbox.route) { launchSingleTop = true }
                            }
                        }

                        LaunchedEffect(openGroupChats, isLoggedIn) {
                            if (!openGroupChats) return@LaunchedEffect
                            if (isLoggedIn) {
                                val entry = navController.currentBackStackEntryFlow.first()
                                if (entry.destination.route == Screen.Main.route) {
                                    entry.savedStateHandle[DeepNotificationHelper.REQUEST_GROUP_CHATS] = true
                                } else if (entry.destination.route != Screen.Login.route) {
                                    // Keep editing/reading state underneath the group list.
                                    navController.navigate(Screen.GroupChats.route) { launchSingleTop = true }
                                }
                            }
                            openGroupChats = false
                        }

                        LaunchedEffect(intent) {
                            val currentIntent = intent ?: return@LaunchedEffect
                            val targetId = currentIntent.getStringExtra(DeepNotificationHelper.EXTRA_TARGET_ID)
                            val action = currentIntent.action

                            if (isLoggedIn && action != DeepNotificationHelper.ACTION_INBOX) {
                                when {
                                    !targetId.isNullOrBlank() -> {
                                        navController.navigate(Screen.PostDetail.createRoute(targetId))
                                    }
                                    action == "top.deepcommunity.app.ACTION_CREATE_POST" || action == android.content.Intent.ACTION_SEND -> {
                                        navController.navigate(Screen.CreatePost.route)
                                    }
                                    action == "top.deepcommunity.app.ACTION_CHAT" -> {
                                        navController.navigate(Screen.Main.route)
                                    }
                                }
                            }
                        }

                        AppNavHost(
                            navController = navController,
                            startDestination = startDestination
                        )
                    }
                }
            }
        }
    }
}
