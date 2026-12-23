package top.deepcommunity.app.core.common

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class ChatArticleShare internal constructor(val id: String, val link: String, val title: String?, val summary: String? = null, val author: String? = null)

private val chatPostPrefix = Constants.BASE_URL.trimEnd('/') + "/p/"
private val chatTitleControls = Regex("[\\p{Cc}\u202A-\u202E\u2066-\u2069]+")

/** Only the site's own canonical post route is ever actionable. Old website
 * cards contain untrusted display fields; we never use a URL from those fields. */
internal fun parseChatArticleShare(body: String, structured: Boolean): ChatArticleShare? {
    if (!structured) {
        if (!body.startsWith(chatPostPrefix)) return null
        val id = body.removePrefix(chatPostPrefix)
        val canonical = communityPostLink(id, "published") ?: return null
        return ChatArticleShare(id, canonical, null)
    }
    if (body.length > 16_384 || !body.startsWith('{')) return null
    val fields = try {
        Json.parseToJsonElement(body) as? JsonObject
    } catch (_: IllegalArgumentException) { null } ?: return null
    fun get(key: String) = (fields[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    val id = get("post_id") ?: return null
    val canonical = communityPostLink(id, "published") ?: return null
    fun field(key: String, limit: Int) = get(key)?.take(limit * 4)
        ?.replace(chatTitleControls, " ")?.trim()?.take(limit)?.takeIf(String::isNotBlank)
    return ChatArticleShare(id, canonical, field("title", 120), field("summary", 320), field("author", 64))
}
