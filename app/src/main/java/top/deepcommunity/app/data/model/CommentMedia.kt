package top.deepcommunity.app.data.model

import top.deepcommunity.app.core.common.Constants
import java.net.URI

// The comments API accepts only a relative upload path. A CDN URL returned by
// the upload service is never used as the host for a comment image request.
private val uploadPath = Regex("/uploads/(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+(?:\\.[A-Za-z0-9_-]+)+")

internal fun String?.commentImagePath(): String? {
    val value = this?.trim() ?: return null
    val path = value.removePrefix(Constants.BASE_URL.trimEnd('/'))
    return path.takeIf { it.length <= 512 && uploadPath.matches(it) }
}

// Only used for the posts/upload-image response, never for user or catalog input.
internal fun String.uploadedPhotoPath(): String? = commentImagePath() ?: runCatching {
    val uri = URI(this)
    if (uri.scheme == "https" && uri.host != null && uri.userInfo == null) uri.rawPath.commentImagePath()
    else null
}.getOrNull()

internal fun List<StickerItemDto>.safeStickers(): List<StickerItemDto> =
    mapNotNull { item ->
        val path = item.url.commentImagePath() ?: return@mapNotNull null
        if (item.id.isBlank()) return@mapNotNull null
        item.copy(url = path, thumbUrl = item.thumbUrl.commentImagePath())
    }.distinctBy { it.id }

internal fun CreateCommentRequest.validationError(): String? = when {
    content.isBlank() && imageUrl == null -> "请填写评论或选择图片、表情"
    content.codePointCount(0, content.length) > 2000 -> "评论最多 2000 字"
    imageUrl != null && (imageUrl.commentImagePath() != imageUrl || imageKind !in listOf("photo", "sticker")) ->
        "附件地址无效，请重新选择"
    else -> null
}
