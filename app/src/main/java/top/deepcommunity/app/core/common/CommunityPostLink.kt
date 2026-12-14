package top.deepcommunity.app.core.common

private val ShareablePostId = Regex("[A-Za-z0-9_-]{1,128}")

internal fun communityPostLink(postId: String, status: String?): String? {
    if (status != "published" || !ShareablePostId.matches(postId)) return null
    return "${Constants.BASE_URL.trimEnd('/')}/p/$postId"
}
