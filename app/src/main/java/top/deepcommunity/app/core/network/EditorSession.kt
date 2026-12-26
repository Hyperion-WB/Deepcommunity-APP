package top.deepcommunity.app.core.network

import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink

/** OkHttp/Retrofit-local tag. No account identifier or token is added to the wire. */
data class EditorSession(val generation: Long)

internal fun Request.withSingleDispatchEditorBody(): Request {
    val original = body ?: return this
    if (tag(EditorSession::class.java) == null || original.isOneShot()) return this
    return newBuilder().method(method, object : RequestBody() {
        override fun contentType() = original.contentType()
        override fun contentLength() = original.contentLength()
        override fun isOneShot() = true
        override fun writeTo(sink: BufferedSink) = original.writeTo(sink)
    }).build()
}
