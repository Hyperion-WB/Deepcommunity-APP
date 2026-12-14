package top.deepcommunity.app.ui.navigation

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Login : Screen("login")
    data object Main : Screen("main")
    data object Inbox : Screen("inbox")
    data object GroupChats : Screen("group_chats")
    data object CommunityChats : Screen("community_chats")
    data object PostDetail : Screen("post_detail/{postId}") {
        fun createRoute(postId: String) = "post_detail/$postId"
    }
    data object CreatePost : Screen("create_post")
    data object Discover : Screen("discover")
    data object NativeFarm : Screen("native_farm")
    data object HabitCheckin : Screen("habit_checkin")
    data object Bookshelf : Screen("bookshelf")
    data object Feedback : Screen("feedback")
    data object FriendLinks : Screen("friend_links")
    data object HelpCenter : Screen("help_center")
    data object NoticePreferences : Screen("notice_preferences")
    data object OwnReports : Screen("own_reports")
    data object Rules : Screen("rules")
    data object ChatHistory : Screen("chat_history/{conversation}/{group}") {
        fun createRoute(conversation: String, group: Boolean) = "chat_history/"+android.net.Uri.encode(conversation)+"/"+group
    }
    data object ChatDetail : Screen("chat_detail/{convId}") {
        fun createRoute(convId: String) = "chat_detail/$convId"
    }
    data object WebView : Screen("web_view?url={url}&title={title}") {
        fun createRoute(url: String, title: String = "社区网页"): String {
            val encodedUrl = android.net.Uri.encode(url)
            val encodedTitle = android.net.Uri.encode(title)
            return "web_view?url=$encodedUrl&title=$encodedTitle"
        }
    }
}
