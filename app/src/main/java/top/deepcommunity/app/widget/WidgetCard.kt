package top.deepcommunity.app.widget

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Both the Android 12+ size map and earlier hosts use these boundaries in dp. */
internal enum class WidgetSize(val width: Int, val height: Int) {
    Strip(160, 60), Compact(160, 112), Wide(264, 112), Detail(264, 154);

    companion object {
        fun fit(width: Int, height: Int): WidgetSize =
            entries.lastOrNull { width >= it.width && height >= it.height } ?: Strip
    }
}

/** Only the anonymous public feed belongs on the desktop, never inbox or
 * account state. The host receives plain strings, no markup or private links. */
internal data class WidgetCard(
    val status: String,
    val title: String,
    val author: String = "",
    val time: String = ""
) {
    val description get() =
        listOf("打开深度社区", status, title, author, time).filter { it.isNotBlank() }.joinToString("，")

    companion object {
        val Idle = WidgetCard("社区", "查看最新动态")
        val Loading = WidgetCard("同步中", "正在获取公开动态")
        val Offline = WidgetCard("未更新", "暂时无法同步，点击刷新重试")
        val Restricted = WidgetCard("社区", "打开应用查看动态")

        fun parse(body: String, time: String): WidgetCard {
            val payload = try {
                Json.parseToJsonElement(body)
            } catch (_: IllegalArgumentException) {
                return Offline
            }
            // PostApi.getPosts returns an array. Older deployments use envelopes.
            val posts = when (payload) {
                is JsonArray -> payload
                is JsonObject -> listOf("items", "list", "data").firstNotNullOfOrNull { payload[it] as? JsonArray }
                else -> null
            } ?: return Offline
            if (posts.isEmpty()) return WidgetCard("已同步", "暂无公开动态", time = time)
            val item = posts.first() as? JsonObject ?: return Offline
            val title = item.text("title", 120) ?: return Offline
            val profile = item["author"] as? JsonObject
            val name = item.text("author_nickname") ?: profile?.text("nickname")
                ?: item.text("author_username") ?: profile?.text("username")
            return WidgetCard("最新", title, name?.let { "@$it" }.orEmpty(), time)
        }

        private val whitespace = Regex("[\\s\\p{Cc}\\u202A-\\u202E\\u2066-\\u2069]+")
        private fun JsonObject.text(field: String, limit: Int = 40): String? {
            val value = (this[field] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            val text = value.replace(whitespace, " ").trim()
            if (text.isEmpty()) return null
            if (text.codePointCount(0, text.length) <= limit) return text
            return text.substring(0, text.offsetByCodePoints(0, limit)) + "…"
        }
    }
}
