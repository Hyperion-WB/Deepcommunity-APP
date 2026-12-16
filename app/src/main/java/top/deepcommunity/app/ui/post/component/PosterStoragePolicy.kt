package top.deepcommunity.app.ui.post.component

import java.io.File
import java.io.OutputStream

internal const val SHARE_POSTER_RETENTION_MS = 24L * 60 * 60 * 1000
private val sharePosterName = Regex("poster-[0-9]+\\.png")

/** Close and flush the stream before publishing; a null stream or failed codec is not success. */
internal fun finishPosterWrite(
    open: () -> OutputStream?,
    encode: (OutputStream) -> Boolean,
    publish: () -> Boolean,
): Boolean {
    val encoded = open()?.use(encode) ?: return false
    return encoded && publish()
}

/** Recent files may be in use by a chooser/recipient, even after the app's dialog closes. */
internal fun pruneStaleSharePosters(directory: File, nowMillis: Long) {
    directory.listFiles()?.forEach { file ->
        val edited = file.lastModified()
        if (file.isFile && sharePosterName.matches(file.name) &&
            edited > 0L && edited <= nowMillis - SHARE_POSTER_RETENTION_MS
        ) {
            file.delete()
        }
    }
}
