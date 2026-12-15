package top.deepcommunity.app.ui.navigation

internal const val ACTION_CREATE_POST = "top.deepcommunity.app.ACTION_CREATE_POST"
internal const val ACTION_CHAT = "top.deepcommunity.app.ACTION_CHAT"
internal const val ACTION_SCAN_WEBSITE = "top.deepcommunity.app.ACTION_SCAN_WEBSITE"
internal const val REQUEST_CHAT_TAB = "request_chat_tab"
internal const val POST_BODY_LIMIT = 200_000

internal sealed interface ExternalLaunch {
    data object CreatePost : ExternalLaunch
    data object Chats : ExternalLaunch
    data object ScanWebsite : ExternalLaunch
    // Not a data class: never include someone’s shared text in a debug string.
    class Share(val text: String) : ExternalLaunch
}

internal sealed interface SharedText {
    data object Missing : SharedText
    data object TooLong : SharedText
    class Ready(val text: String) : SharedText
}

internal fun prepareSharedText(raw: CharSequence?): SharedText {
    if (raw.isNullOrEmpty()) return SharedText.Missing
    // Avoid copying an unbounded or styled payload. Only its plain characters are read.
    if (raw.length > POST_BODY_LIMIT) return SharedText.TooLong
    val text = buildString(raw.length) {
        var index = 0
        while (index < raw.length) {
            val char = raw[index++]
            when {
                char == '\r' -> {
                    append('\n')
                    if (index < raw.length && raw[index] == '\n') index++
                }
                char == '\n' || char == '\t' || !char.isISOControl() -> append(char)
            }
        }
    }
    return if (text.isBlank()) SharedText.Missing else SharedText.Ready(text)
}

internal data class LaunchRequest(val id: Long, val generation: Long, val launch: ExternalLaunch)

internal class ExternalLaunchQueue {
    private var sequence = 0L
    var pending: LaunchRequest? = null
        private set

    fun offer(launch: ExternalLaunch, generation: Long) {
        pending = LaunchRequest(++sequence, generation, launch)
    }

    fun discardStale(generation: Long) {
        if (pending?.generation != generation) pending = null
    }

    fun complete(id: Long, generation: Long, loggedIn: Boolean, accept: (ExternalLaunch) -> Boolean): Boolean {
        val request = pending ?: return false
        if (!loggedIn || request.generation != generation || request.id != id) return false
        if (!accept(request.launch)) return false
        if (pending?.id == id) pending = null
        return true
    }
}

internal enum class LaunchDestination { SIGN_IN, MAIN, COMPOSER, CHATS, WEBSITE_SCAN, OTHER }
internal enum class LaunchStep {
    WAIT, OPEN_COMPOSER, OFFER_IN_COMPOSER, SHOW_CHAT_TAB, OPEN_CHATS, OPEN_WEBSITE_SCAN, COMPLETE
}

internal fun nextLaunchStep(
    launch: ExternalLaunch,
    loggedIn: Boolean,
    destination: LaunchDestination?
): LaunchStep = if (!loggedIn || destination == null || destination == LaunchDestination.SIGN_IN) {
    LaunchStep.WAIT
} else when (launch) {
    is ExternalLaunch.Share -> if (destination == LaunchDestination.COMPOSER) {
        LaunchStep.OFFER_IN_COMPOSER
    } else LaunchStep.OPEN_COMPOSER
    ExternalLaunch.CreatePost -> if (destination == LaunchDestination.COMPOSER) {
        LaunchStep.COMPLETE
    } else LaunchStep.OPEN_COMPOSER
    ExternalLaunch.ScanWebsite -> if (destination == LaunchDestination.WEBSITE_SCAN) {
        LaunchStep.COMPLETE
    } else LaunchStep.OPEN_WEBSITE_SCAN
    ExternalLaunch.Chats -> when (destination) {
        LaunchDestination.MAIN -> LaunchStep.SHOW_CHAT_TAB
        LaunchDestination.CHATS -> LaunchStep.COMPLETE
        else -> LaunchStep.OPEN_CHATS
    }
}
