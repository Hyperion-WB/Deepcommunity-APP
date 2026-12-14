package top.deepcommunity.app.core.common

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** A presentation only. A current farm_fireworks body is an opaque event id:
 * neither its value nor any assumed amount/availability belongs in the UI. */
data class FireworksEnvelope(
    val title: String = "烟花红包",
    val greeting: String? = null
) {
    val preview: String
        get() = listOfNotNull(
            LABEL,
            title.takeUnless { it == "烟花红包" || it == "菜园烟花红包" },
            greeting
        ).joinToString(" ")

    companion object {
        const val TYPE = "farm_fireworks"
        const val LABEL = "[菜园烟花红包]"
        private const val INTERACTION = "[群互动消息]"
        private val uuid = Regex("(?i)(?:[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}|[a-f0-9]{32})")
        private val tag = Regex("""^(?:[^：:\n]{1,40}[：:]\s*)?(?:\[(?:菜园烟花|烟花|菜园)红包]|【菜园烟花红包】)""")
        private val marker = Regex(""""(?:msg_type|type)"\s*:\s*"farm_fireworks"""")
        private val controls = Regex("""[\s\p{Cc}\u202A-\u202E\u2066-\u2069]+""")
        private val nonDisplay = Regex("""(?i)[{}\[\]<>\x60]|://|/uploads/|[a-z0-9_-]{24,}""")

        fun parse(content: String): FireworksEnvelope {
            // Older structured cards may carry explicit display text. Never
            // extract arbitrary JSON by regex or fall through to image parsing.
            if (content.length > 4096 || !content.trimStart().startsWith('{')) return FireworksEnvelope()
            val fields = try {
                Json.parseToJsonElement(content) as? JsonObject
            } catch (_: IllegalArgumentException) {
                null
            } ?: return FireworksEnvelope()
            fun field(key: String): String? {
                val raw = (fields[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
                val value = raw.replace(controls, " ").trim()
                return value.takeIf {
                    it.isNotBlank() && it.length <= 96 && !uuid.containsMatchIn(it) &&
                        !nonDisplay.containsMatchIn(it) && it.any(Char::isLetter)
                }
            }
            val title = field("title") ?: "烟花红包"
            val greeting = listOf("greeting", "blessing", "wish", "text", "message")
                .firstNotNullOfOrNull(::field)?.takeUnless { it == title }
            return FireworksEnvelope(title, greeting)
        }

        /** Old group summaries/reply snapshots may have lost their type.
         * Unknown UUIDs alone do not prove that a message was an envelope. */
        fun groupSnapshot(raw: String): String? {
            val value = raw.trim()
            if (value.isEmpty()) return null
            if (tag.containsMatchIn(value)) return LABEL
            val body = value.substringAfter('：').substringAfter(':').trimStart()
            if (uuid.matches(body)) return INTERACTION
            val start = value.indexOf('{')
            if (start < 0) return null
            val json = value.substring(start)
            if (marker.containsMatchIn(json)) return parse(json).preview
            return if (json.contains("\"event_id\"")) INTERACTION else null
        }
    }
}
