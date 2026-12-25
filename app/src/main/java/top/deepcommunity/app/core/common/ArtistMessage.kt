package top.deepcommunity.app.core.common

import java.net.URI
import java.time.Instant
import java.util.UUID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

internal const val ARTIST_MESSAGE_TYPE = "bot_artist"
internal const val ARTIST_USERNAME = "ai_artist_fdd705fd"
internal const val COMPANION_USERNAME = "ai_companion"

internal data class ArtistMessageState(
    val status: String, val revision: Int, val imageUrl: String?, val expired: Boolean,
    val resultMessageId: String? = null, val resultOf: String? = null,
    val requesterId: String? = null, val requesterName: String? = null
) {
    val preview: String get() = when {
        status == "done" && imageUrl != null -> "[图片]"
        status == "done" && resultMessageId != null -> "[绘图完成]"
        status == "done" -> "[图片不可预览]"
        status == "failed" || expired -> "[绘图未完成]"
        else -> "[绘图中]"
    }
    val text: String get() = when {
        status == "done" && imageUrl != null && resultOf != null && requesterId != null && requesterName != null -> "@"+requesterName
        status == "done" && imageUrl != null -> ""
        status == "done" && resultMessageId != null -> "画作已发送到群聊最新消息。"
        status == "done" -> "图片无法预览"
        status == "failed" || expired -> "本次绘图未完成，请稍后重试。"
        status == "queued" -> "正在排队，等待画师领取…"
        status == "uploading" -> "正在处理高清图片…"
        else -> "画师正在生成图片…"
    }
}

// The native viewer must only load the same first-party upload path that Web accepts.
internal fun safeArtistImage(raw: String?): String? {
    if (raw.isNullOrBlank() || raw.length > 500) return null
    return try {
        val base = URI(Constants.BASE_URL)
        val url = base.resolve(URI(raw))
        val path = url.rawPath ?: return null
        if (url.scheme != base.scheme || !url.host.equals(base.host, true) ||
            url.port != base.port || url.userInfo != null || url.rawFragment != null ||
            !Regex("""/uploads/[A-Za-z0-9_./-]+\.(?:webp|png|jpe?g)""", RegexOption.IGNORE_CASE).matches(path) ||
            path.split('/').any { it == ".." || it == "." }) null
        else url.toString()
    } catch (_: Exception) { null }
}

private val artistStates = setOf("queued", "running", "uploading", "done", "failed")
private val artistStatusPattern = Regex("\"status\"\\s*:\\s*\"(queued|running|uploading|done|failed)\"")
private val artistRevisionPattern = Regex("\"revision\"\\s*:")
private val configuredBotPattern=Regex("@(ai_artist_fdd705fd|ai_companion)(?![A-Za-z0-9_.-])",RegexOption.IGNORE_CASE)

internal fun parseArtistMessage(content: String, now: Instant = Instant.now()): ArtistMessageState? {
    if (content.length > 8192) return null
    val obj = runCatching { Json.parseToJsonElement(content) as? JsonObject }.getOrNull() ?: return null
    fun field(name: String) = (obj[name] as? JsonPrimitive)?.contentOrNull
    val status = field("status")?.takeIf { it in artistStates } ?: return null
    val revision = (obj["revision"] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 } ?: return null
    val expiry = field("expires_at")?.let { runCatching { Instant.parse(it) }.getOrNull() }
    fun uuid(key: String): String? = field(key)?.takeIf { raw ->
        runCatching { UUID.fromString(raw).toString().equals(raw, ignoreCase=true) }.getOrDefault(false)
    }
    val resultId = uuid("result_message_id")
    val resultOf = uuid("result_of")
    val requester = uuid("requester_id")
    val requesterName = field("requester_name")?.replace(Regex("[\\r\\n\\t]")," ")?.trim()
        ?.takeIf { it.isNotBlank() && it.length <= 128 }
    return ArtistMessageState(status,revision,
        if (status == "done") safeArtistImage(field("image_url")) else null,
        status !in setOf("done","failed") && expiry?.let { !it.isAfter(now) } == true,
        resultMessageId=resultId, resultOf=resultOf, requesterId=requester, requesterName=requesterName)
}

internal fun artistPreview(content: String): String = parseArtistMessage(content)?.preview
    ?: when (artistStatusPattern.find(content)?.groupValues?.get(1)) {
        "done" -> "[图片]"
        "failed" -> "[绘图未完成]"
        else -> "[绘图中]"
    }

internal fun looksLikeArtistSnapshot(content: String): Boolean =
    content.trimStart().startsWith("{") && artistStatusPattern.containsMatchIn(content) &&
        artistRevisionPattern.containsMatchIn(content)

internal fun newerArtistContent(previous: String?, incoming: String): String? {
    val next = parseArtistMessage(incoming) ?: return null
    return incoming.takeIf { next.revision > (previous?.let { parseArtistMessage(it)?.revision } ?: 0) }
}

internal fun displayConfiguredBotMentions(content: String, artistName: String?, companionName: String?): String =
    configuredBotPattern.replace(content) {
        val name=if(it.groupValues[1].equals(ARTIST_USERNAME,true)) artistName else companionName
        name?.takeIf { value -> value.isNotBlank() }?.let { value -> "@"+value } ?: it.value
    }
