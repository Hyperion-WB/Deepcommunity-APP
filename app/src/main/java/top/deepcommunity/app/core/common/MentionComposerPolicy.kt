package top.deepcommunity.app.core.common

/** UTF-16 offsets shared with Compose selection, including any emoji before @. */
internal data class MentionQuery(val start: Int, val end: Int, val query: String)
internal data class MentionReplacement(val text: String, val cursor: Int)

private const val MaxHandleLength = 32

// Same letters, digits and CJK range as the site; keep dot/hyphen for
// pre-existing handles and autocomplete behavior shared with the web.
private fun Char.isHandleChar(): Boolean =
    this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' ||
        this == '_' || this == '.' || this == '-' || this in '\u4e00'..'\u9fa5'

private fun Char.isEmailLocalChar(): Boolean =
    this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' || this in "_%+.-@＠"

/** Discover only the token touching the caret, never every @ in the draft. */
internal fun findMentionQuery(
    text: String,
    selectionStart: Int,
    selectionEnd: Int,
    composing: Boolean = false
): MentionQuery? {
    if (composing || selectionStart != selectionEnd || selectionStart !in 1..text.length) return null
    var start = selectionStart
    while (start > 0 && text[start - 1].isHandleChar()) {
        start--
        if (selectionStart - start > MaxHandleLength) return null
    }
    val marker = start - 1
    if (marker < 0 || (text[marker] != '@' && text[marker] != '＠')) return null
    // "email@example" / "a+b@example" must not summon a member picker.
    // Chinese prose may place a mention inline without a separating space.
    if (marker > 0 && text[marker - 1].isEmailLocalChar()) return null
    var end = selectionStart
    while (end < text.length && text[end].isHandleChar()) {
        end++
        if (end - start > MaxHandleLength) return null
    }
    return MentionQuery(marker, end, text.substring(start, selectionStart))
}

/** Replace the entire current token, not the text after it. Revalidate the
 * coordinates so a stale row tap cannot overwrite a newly edited draft. */
internal fun replaceMention(text: String, query: MentionQuery, username: String): MentionReplacement? {
    if (username.length !in 1..MaxHandleLength || !username.all { it.isHandleChar() }) return null
    if (query.start !in text.indices || query.end !in query.start..text.length ||
        query.query.length > MaxHandleLength) return null
    val cursor = query.start + 1 + query.query.length
    if (findMentionQuery(text, cursor, cursor) != query) return null
    val before = text.substring(0, query.start) + '@' + username
    val suffix = text.substring(query.end)
    // Reuse an existing separator instead of adding a second space. An
    // adjacent newline/punctuation is preserved verbatim after the space.
    val next = if (suffix.startsWith(' ')) before + suffix else "$before $suffix"
    return MentionReplacement(next, before.length + 1)
}

/** Prefer a configured AI display name, never invent an ambiguous @ target. */
internal fun botMentionHandle(username: String, nickname: String?, isBot: Boolean, otherNames: Collection<String>): String {
    if (!isBot && username !in setOf(ARTIST_USERNAME,COMPANION_USERNAME)) return username
    val name=nickname?.trim()?.takeIf { it.length in 1..MaxHandleLength && it.all { c -> c.isHandleChar() } } ?: return username
    return if (otherNames.any { it.equals(name, ignoreCase = true) }) username else name
}
