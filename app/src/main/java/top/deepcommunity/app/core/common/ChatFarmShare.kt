package top.deepcommunity.app.core.common

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

data class ChatFishShare(val name: String, val spot: String?, val rarity: String?, val badge: String?,
    val detail: String?, val caption: String?)

internal fun parseChatFishShare(raw: String): ChatFishShare? {
    if (raw.length > 4096) return null
    return runCatching {
        val obj = Json.parseToJsonElement(raw).jsonObject
        fun text(key: String, limit: Int): String? = (obj[key] as? JsonPrimitive)
            ?.takeIf { it.isString }?.content?.filterNot { it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() }
            ?.trim()?.take(limit)?.takeIf { it.isNotEmpty() }
        val name = text("name", 64) ?: return@runCatching null
        ChatFishShare(name, text("spot", 24), text("rarity", 24), text("badge", 24),
            text("detail", 100), text("caption", 160))
    }.getOrNull()
}
