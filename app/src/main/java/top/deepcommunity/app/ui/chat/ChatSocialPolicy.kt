package top.deepcommunity.app.ui.chat

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

internal fun mayManageChatTarget(actorId: String?, actorRole: String?, siteRole: String?, targetId: String, targetRole: String?): Boolean {
    if (actorId.isNullOrBlank() || actorId == targetId) return false
    if (siteRole == "admin" || siteRole == "super_admin") return true
    if (targetRole !in listOf("member", "admin", "owner")) return false
    if (targetRole == "owner") return false
    return actorRole == "owner" || (actorRole == "admin" && targetRole == "member")
}

internal fun safeChatCapture(width: Int, height: Int): Boolean =
    width > 0 && height > 0 && width.toLong() * height.toLong() <= 2_000_000L

private val SocialCollectionPattern = Regex("^【消息合集】([0-9a-fA-F-]{36})$")
internal fun socialCollectionId(content: String?): String? {
    val id = SocialCollectionPattern.matchEntire(content.orEmpty())?.groupValues?.get(1) ?: return null
    return runCatching { UUID.fromString(id).toString() }.getOrNull()
}

internal fun localSocialTime(value: String, zone: ZoneId = ZoneId.systemDefault()): String? =
    runCatching { LocalDateTime.parse(value.trim(), DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(java.time.format.ResolverStyle.STRICT))
        .atZone(zone).toInstant().toString() }.getOrNull()

internal fun socialTimeLabel(value: String?, zone: ZoneId = ZoneId.systemDefault()): String =
    if (value.isNullOrBlank()) "" else runCatching {
        Instant.parse(value).atZone(zone).format(DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm"))
    }.getOrElse { value.take(32) }

/** Only the current route retains these UUIDs, not raw private text on disk. */
internal class SocialAttemptBook {
    private val entries = object : LinkedHashMap<String, String>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 64
    }
    fun id(key: String, create: () -> String = { UUID.randomUUID().toString() }): String = entries.getOrPut(key, create)
    fun confirmed(key: String, id: String) { if (entries[key] == id) entries.remove(key) }
    fun clear() = entries.clear()
}
