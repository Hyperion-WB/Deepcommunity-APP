package top.deepcommunity.app.ui.chat

import java.net.URI

private val chatImageFile = Regex("""(?:/[a-zA-Z0-9_.-]+)*/uploads/[a-zA-Z0-9_./-]+\.(?:webp|gif|png|jpe?g)""", RegexOption.IGNORE_CASE)
internal const val CHAT_PHOTO_CAPTION_MAX = 4_998

internal fun photoCaptionLength(caption: String): Int = caption.trim().let { it.codePointCount(0, it.length) }

internal fun uploadChatPhotoPath(raw: String): String? {
    val uri = runCatching { URI(raw) }.getOrNull() ?: return null
    val path = uri.rawPath ?: return null
    if (uri.rawQuery != null || uri.rawFragment != null || uri.userInfo != null ||
        (uri.isAbsolute && (!uri.scheme.equals("https", true) || uri.host.isNullOrBlank()
            || (uri.port != -1 && uri.port != 443))) ||
        (!uri.isAbsolute && (uri.rawAuthority != null || !path.startsWith("/uploads/"))) ||
        !chatImageFile.matches(path) || path.split('/').any { it == "." || it == ".." }
    ) return null
    return if (uri.isAbsolute) raw else path
}

internal fun chatPhotoMessage(caption: String, upload: String): String? {
    val path = uploadChatPhotoPath(upload) ?: return null
    val text = caption.trim()
    return (if (text.isEmpty()) path else text + "\n" + path).takeIf(::validOutgoingChatText)
}

internal fun chatPhotoConsumesComposer(caption: String, composer: String): Boolean =
    caption.trim() == composer.trim()
