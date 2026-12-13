package top.deepcommunity.app.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavType
import androidx.navigation.navArgument
import top.deepcommunity.app.ui.auth.LoginScreen
import top.deepcommunity.app.ui.chat.ChatScreen
import top.deepcommunity.app.ui.chat.HistorySearchScreen
import top.deepcommunity.app.ui.common.WebViewScreen
import top.deepcommunity.app.ui.discover.DiscoverScreen
import top.deepcommunity.app.ui.main.MainScreen
import top.deepcommunity.app.ui.post.CreatePostScreen
import top.deepcommunity.app.ui.post.PostDetailScreen
import top.deepcommunity.app.ui.toolbox.BookshelfScreen
import top.deepcommunity.app.ui.toolbox.FeedbackScreen
import top.deepcommunity.app.ui.toolbox.FriendLinksScreen
import top.deepcommunity.app.ui.toolbox.HabitCheckinScreen
import top.deepcommunity.app.ui.toolbox.HelpCenterScreen
import top.deepcommunity.app.ui.toolbox.RulesScreen
import top.deepcommunity.app.ui.toolbox.NoticePreferencesScreen
import top.deepcommunity.app.ui.toolbox.OwnReportsScreen

@Composable
fun AppNavHost(
    navController: NavHostController,
    startDestination: String
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.Left,
                animationSpec = tween(190),
                initialOffset = { it / 14 }
            ) + fadeIn(animationSpec = tween(150))
        },
        exitTransition = {
            slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.Left,
                animationSpec = tween(145),
                targetOffset = { it / 20 }
            ) + fadeOut(animationSpec = tween(180))
        },
        popEnterTransition = {
            slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.Right,
                animationSpec = tween(170),
                initialOffset = { it / 16 }
            ) + fadeIn(animationSpec = tween(220))
        },
        popExitTransition = {
            slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.Right,
                animationSpec = tween(150),
                targetOffset = { it / 14 }
            ) + fadeOut(animationSpec = tween(130))
        }
    ) {
        // 登录页面
        composable(Screen.Login.route) {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate(Screen.Main.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }

        // 主容器页面（内嵌悬浮浮岛导航栏 + 首页/发现/通知/我的）
        composable(Screen.Main.route) {
            MainScreen(
                onNavigateToPostDetail = { postId ->
                    navController.navigate(Screen.PostDetail.createRoute(postId))
                },
                onNavigateToCreatePost = {
                    navController.navigate(Screen.CreatePost.route)
                },
                onNavigateToChatDetail = { convId ->
                    navController.navigate(Screen.ChatDetail.createRoute(convId))
                },
                onNavigateToDiscover = {
                    navController.navigate(Screen.Discover.route)
                },
                onNavigateRoute = { route ->
                    navController.navigate(route)
                },
                onOpenWebPage = { url, title ->
                    navController.navigate(Screen.WebView.createRoute(url, title))
                },
                onLogoutSuccess = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Main.route) { inclusive = true }
                    }
                }
            )
        }

        // 帖子详情页面
        composable(
            route = Screen.PostDetail.route,
            arguments = listOf(navArgument("postId") { type = NavType.StringType })
        ) {
            PostDetailScreen(
                onBackClick = { navController.popBackStack() }
            )
        }

        // 发帖页面：采用底部上滑模态弹出与向下收起动效
        composable(
            route = Screen.CreatePost.route,
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Up,
                    animationSpec = tween(215),
                    initialOffset = { it / 9 }
                ) + fadeIn(animationSpec = tween(155))
            },
            exitTransition = {
                fadeOut(animationSpec = tween(160))
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(180))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Down,
                    animationSpec = tween(170),
                    targetOffset = { it / 10 }
                ) + fadeOut(animationSpec = tween(135))
            }
        ) {
            CreatePostScreen(
                onBackClick = { navController.popBackStack() },
                onPostSuccess = { navController.popBackStack() }
            )
        }

        // 发现与百宝箱页面
        composable(Screen.Discover.route) {
            DiscoverScreen(
                onBackClick = { navController.popBackStack() },
                onPostClick = { postId ->
                    navController.navigate(Screen.PostDetail.createRoute(postId))
                },
                onNavigateRoute = { route ->
                    navController.navigate(route)
                },
                onOpenWebPage = { url, title ->
                    navController.navigate(Screen.WebView.createRoute(url, title))
                }
            )
        }

        composable(Screen.NoticePreferences.route) {
            NoticePreferencesScreen(onBackClick = { navController.popBackStack() })
        }
        composable(Screen.OwnReports.route) {
            OwnReportsScreen(onBackClick = { navController.popBackStack() }, openPost = { navController.navigate(Screen.PostDetail.createRoute(it)) })
        }

        // 原生社区百宝箱页面
        composable(Screen.HabitCheckin.route) {
            HabitCheckinScreen(onBackClick = { navController.popBackStack() })
        }
        composable(Screen.Bookshelf.route) {
            BookshelfScreen(
                onBackClick = { navController.popBackStack() },
                onPostClick = { postId ->
                    navController.navigate(Screen.PostDetail.createRoute(postId))
                }
            )
        }
        composable(Screen.Feedback.route) {
            FeedbackScreen(onBackClick = { navController.popBackStack() })
        }
        composable(Screen.FriendLinks.route) {
            FriendLinksScreen(onBackClick = { navController.popBackStack() })
        }
        composable(Screen.HelpCenter.route) {
            HelpCenterScreen(onBackClick = { navController.popBackStack() })
        }
        composable(Screen.Rules.route) {
            RulesScreen(onBackClick = { navController.popBackStack() })
        }

        composable(route = Screen.ChatHistory.route, arguments = listOf(
            navArgument("conversation") { type = NavType.StringType },
            navArgument("group") { type = NavType.BoolType }
        )) { HistorySearchScreen(onBackClick = { navController.popBackStack() }) }

        // 私信会话页面
        composable(
            route = Screen.ChatDetail.route,
            arguments = listOf(navArgument("convId") { type = NavType.StringType })
        ) {
            ChatScreen(
                onBackClick = { navController.popBackStack() },
                onSearch = { id, group -> navController.navigate(Screen.ChatHistory.createRoute(id, group)) }
            )
        }

        // 内置认证同步网页容器
        composable(
            route = Screen.WebView.route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
            arguments = listOf(
                navArgument("url") { type = NavType.StringType; defaultValue = "" },
                navArgument("title") { type = NavType.StringType; defaultValue = "社区网页" }
            )
        ) { backStackEntry ->
            val url = android.net.Uri.decode(backStackEntry.arguments?.getString("url").orEmpty())
            val title = android.net.Uri.decode(backStackEntry.arguments?.getString("title").orEmpty())
                .ifBlank { "社区网页" }
            WebViewScreen(
                url = url,
                title = title,
                onBackClick = { navController.popBackStack() }
            )
        }
    }
}
