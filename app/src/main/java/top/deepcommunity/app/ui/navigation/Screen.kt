package top.deepcommunity.app.ui.navigation

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Login : Screen("login")
    data object Main : Screen("main")
    data object Inbox : Screen("inbox")
    data object GroupChats : Screen("group_chats")
    data object CommunityChats : Screen("community_chats")
    data object PostDetail : Screen("post_detail/{postId}?commentId={commentId}") {
        fun createRoute(postId: String, commentId: String? = null): String {
            val base = "post_detail/" + android.net.Uri.encode(postId)
            return if (commentId.isNullOrBlank()) base else base + "?commentId=" + android.net.Uri.encode(commentId)
        }
    }
    // Separate argument-bearing destination for the tablet home reading workspace.
    // The origin is part of the route, never a second saved-state write after navigation.
    data object FeedPostDetail : Screen("feed_post_detail/{postId}?commentId={commentId}") {
        fun createRoute(postId: String, commentId: String? = null): String {
            val base = "feed_post_detail/" + android.net.Uri.encode(postId)
            return if (commentId.isNullOrBlank()) base else base + "?commentId=" + android.net.Uri.encode(commentId)
        }
    }
    data object CreatePost : Screen("create_post?draftId={draftId}") {
        fun createRoute(draftId: String? = null): String =
            if (draftId.isNullOrBlank()) "create_post" else "create_post?draftId=" + android.net.Uri.encode(draftId)
    }
    data object CreateWork : Screen("create_work?bookId={bookId}") {
        fun createRoute(bookId: String?): String =
            if (bookId.isNullOrBlank()) "create_work" else "create_work?bookId=" + android.net.Uri.encode(bookId)
    }
    data object AccountSecurity : Screen("account_security")
    data object WebsiteQrLogin : Screen("website_qr_login")
    data object AdminWorkspace : Screen("admin_workspace")
    data object AdminReports : Screen("admin_reports")
    data object AdminModeration : Screen("admin_moderation")
    data object SuperAdminMembers : Screen("super_admin_members")
    data object Discover : Screen("discover")
    data object NativeFarm : Screen("native_farm")
    data object TravelOffice : Screen("travel_office")
    data object BlessingHistory : Screen("blessing_history?eventId={eventId}") {
        fun createRoute(eventId: String? = null) = if (eventId.isNullOrBlank()) "blessing_history"
            else "blessing_history?eventId=" + android.net.Uri.encode(eventId)
    }
    data object BlessingAdmin : Screen("blessing_admin")
    data object NativeChess : Screen("native_chess?matchId={matchId}") {
        fun createRoute(matchId: String? = null): String = if (matchId.isNullOrBlank()) "native_chess"
            else "native_chess?matchId=" + android.net.Uri.encode(matchId)
    }
    data object GengBrawl : Screen("geng_brawl?inbox={inbox}&mailId={mailId}") {
        fun createRoute(mailId: String? = null, openInbox: Boolean = false): String {
            if (mailId != null) return "geng_brawl?inbox=true&mailId=" + android.net.Uri.encode(mailId)
            return if (openInbox) "geng_brawl?inbox=true" else "geng_brawl"
        }
    }
    data object BorderPawn : Screen("border_pawn")
    data object HabitCheckin : Screen("habit_checkin")
    data object Bookshelf : Screen("bookshelf")
    data object BookLookup : Screen("book_lookup/{bookId}") {
        fun createRoute(bookId: String) = "book_lookup/" + android.net.Uri.encode(bookId)
    }
    data object Feedback : Screen("feedback")
    data object FriendLinks : Screen("friend_links")
    data object HelpCenter : Screen("help_center")
    data object DesktopIcons : Screen("desktop_icons")
    data object InteractionSettings : Screen("interaction_settings")
    data object NoticePreferences : Screen("notice_preferences")
    data object OwnReports : Screen("own_reports")
    data object Rules : Screen("rules")
    data object ChatHistory : Screen("chat_history/{conversation}/{group}") {
        fun createRoute(conversation: String, group: Boolean) = "chat_history/"+android.net.Uri.encode(conversation)+"/"+group
    }
    data object ChatDetail : Screen("chat_detail/{convId}?mentionId={mentionId}&groupHint={groupHint}&titleHint={titleHint}") {
        fun createRoute(convId: String, mentionId: String? = null, groupHint: Boolean? = null, titleHint: String? = null): String {
            val chat = "chat_detail/${android.net.Uri.encode(convId)}"
            val query = buildList {
                mentionId?.takeIf { it.isNotBlank() }?.let { add("mentionId=" + android.net.Uri.encode(it)) }
                groupHint?.let { add("groupHint=" + if (it) "group" else "private") }
                titleHint?.filterNot { it.isISOControl() }?.trim()?.take(80)?.takeIf { it.isNotEmpty() }?.let {
                    add("titleHint=" + android.net.Uri.encode(it))
                }
            }
            return if (query.isEmpty()) chat else chat + "?" + query.joinToString("&")
        }
    }
    data object WebView : Screen("web_view?url={url}&title={title}") {
        fun createRoute(url: String, title: String = "社区网页"): String {
            val encodedUrl = android.net.Uri.encode(url)
            val encodedTitle = android.net.Uri.encode(title)
            return "web_view?url=$encodedUrl&title=$encodedTitle"
        }
    }
}

