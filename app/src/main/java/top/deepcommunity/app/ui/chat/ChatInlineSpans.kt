package top.deepcommunity.app.ui.chat

internal enum class ChatInlineKind { Link, Mention }

internal data class ChatInlineSpan(val start: Int, val end: Int, val kind: ChatInlineKind)

private val chatInlineLink = Regex(
    "(?:https?://|www\\.)[a-zA-Z0-9](?:[-a-zA-Z0-9+&@#/%?=~_|!:,.;]*[a-zA-Z0-9+&@#/%=~_|])?",
    RegexOption.IGNORE_CASE
)

// Matches the composer grammar (including legacy dots/hyphens), but keeps terminal
// prose punctuation neutral. ASCII mail-style local parts are not mentions.
private val chatInlineMention = Regex(
    "(?<![A-Za-z0-9_%+\\-.@＠])[@＠][A-Za-z0-9_一-龥](?:[A-Za-z0-9_一-龥.\\-]{0,30}[A-Za-z0-9_一-龥])?(?![A-Za-z0-9_一-龥]|[.\\-][A-Za-z0-9_一-龥])"
)

internal fun chatInlineSpans(text: String, group: Boolean): List<ChatInlineSpan> {
    val links = chatInlineLink.findAll(text).map {
        ChatInlineSpan(it.range.first, it.range.last + 1, ChatInlineKind.Link)
    }.toList()
    if (!group || ('@' !in text && '＠' !in text)) return links
    var linkIndex = 0
    val mentions = chatInlineMention.findAll(text).mapNotNull {
        val start = it.range.first
        val end = it.range.last + 1
        while (linkIndex < links.size && links[linkIndex].end <= start) linkIndex++
        if (linkIndex < links.size && links[linkIndex].start < end) null
        else ChatInlineSpan(start, end, ChatInlineKind.Mention)
    }.toList()
    return (links + mentions).sortedBy { it.start }
}
