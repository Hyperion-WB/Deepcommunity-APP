package top.deepcommunity.app.core.common

data class ChatFarmBulletin internal constructor(val title: String, val body: String?)

private val bulletinControls = Regex("[\\p{Cc}\u202A-\u202E\u2066-\u2069]+")

/** Both server message types carry display text, never an action URL or a second request. */
internal fun parseChatFarmBulletin(input: String, type: String): ChatFarmBulletin {
    val title = if (type == "farm_apology") "菜园赎罪公示" else "菜园快讯"
    val body = input.take(2880).replace(bulletinControls, " ").trim().take(720).takeIf(String::isNotBlank)
    return ChatFarmBulletin(title, body)
}
