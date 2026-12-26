package top.deepcommunity.app.ui.chat

import java.io.IOException
import java.io.InputStream
import okio.BufferedSink
import okio.source

/** Called by OkHttp's dispatcher, not the ViewModel coroutine. Device photo
 * providers may throw unchecked exceptions on open, read or close (for example,
 * a temporary grant expired). Surface those through Retrofit's I/O failure
 * callback, without a second upload, a raw URI in the message, or a whole-file copy.
 */
internal fun copyChatUploadSource(sink: BufferedSink, open: () -> InputStream?) {
    try {
        val input = open() ?: throw IOException("图片不可读")
        input.source().use { sink.writeAll(it) }
    } catch (failure: RuntimeException) {
        throw IOException("暂时无法读取所选图片，请重新选择", failure)
    }
}
