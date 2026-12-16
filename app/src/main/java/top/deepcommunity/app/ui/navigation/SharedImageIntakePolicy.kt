package top.deepcommunity.app.ui.navigation

internal const val SHARED_IMAGE_MAX_BYTES = 16L * 1024 * 1024
internal const val SHARED_IMAGE_TTL = 30 * 60 * 1000L
internal fun isImageShare(action: String?, mimeType: String?): Boolean =
    action == "android.intent.action.SEND" && mimeType?.startsWith("image/", ignoreCase = true) == true
internal fun acceptableSharedImageDimensions(width: Int, height: Int): Boolean =
    width in 1..16384 && height in 1..16384 && width.toLong() * height <= 60_000_000L

internal fun validSharedImageDestination(id: String): Boolean =
    id.matches(Regex("[A-Za-z0-9_-]{1,128}"))
