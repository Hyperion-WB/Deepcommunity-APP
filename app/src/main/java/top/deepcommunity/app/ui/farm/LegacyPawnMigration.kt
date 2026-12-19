package top.deepcommunity.app.ui.farm

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlin.coroutines.resume

// A detached, local document for an explicit one-time import. It renders no game,
// opens no remote URL, registers no JavascriptInterface, and never writes old storage.
private const val migrationPage = "https://appassets.androidplatform.net/assets/border-pawn/read-account-slot.html"
private const val oldAccountPrefix = "deepcommunity:android:border-pawn:v1:native-account:v1:"
private const val readChunk = 8000
private const val emptyDocument = "<!doctype html><meta charset=utf-8><title>本机旧档</title>"

@SuppressLint("SetJavaScriptEnabled")
internal suspend fun readLegacyPawnSlot(context: Context, identity: PawnCloudIdentity, slot: Int): PawnLedger? =
    withContext(Dispatchers.Main) {
        if (slot !in 1..3 || !PawnOwner.matches(identity.owner)) throw PawnSyncError("无法核对旧档账号。")
        val key = JsonPrimitive(oldAccountPrefix + identity.owner + ":" + slot).toString()
        val reader = try { WebView(context) } catch (_: RuntimeException) {
            throw PawnSyncError("系统暂不能读取安卓版旧档，原档没有改动。")
        }
        try {
            reader.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                blockNetworkLoads = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
            }
            val ready = withTimeoutOrNull(4500) {
                suspendCancellableCoroutine<Boolean> { done ->
                    reader.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                            val valid = request.isForMainFrame && request.method == "GET" && request.url.toString() == migrationPage
                            return WebResourceResponse(
                                if (valid) "text/html" else "text/plain", "UTF-8",
                                if (valid) 200 else 403, if (valid) "OK" else "Forbidden",
                                mapOf("Content-Security-Policy" to "default-src 'none'; base-uri 'none'; form-action 'none'"),
                                (if (valid) emptyDocument else "").byteInputStream(),
                            )
                        }
                        override fun onPageFinished(view: WebView, url: String?) {
                            if (url == migrationPage && done.isActive) done.resume(true)
                        }
                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                            if (request.isForMainFrame && done.isActive) done.resume(false)
                        }
                    }
                    reader.loadUrl(migrationPage)
                }
            } ?: false
            if (!ready) throw PawnSyncError("安卓版旧档未能读取，原档没有改动。")
            val count = readLegacyValue(reader, "(function(){const v=localStorage.getItem($key);if(v===null)return -1;if(v.length<=$PawnSaveCap)globalThis.__pawnMigrationSnapshot=v;return v.length})()")
                ?.let { Json.parseToJsonElement(it) }?.let { (it as? JsonPrimitive)?.intOrNull }
            if (count == -1) return@withContext null
            if (count == null || count !in 1..PawnSaveCap) throw PawnSyncError("旧档过大或格式不正确，原档没有改动。")
            val contents = StringBuilder(count)
            while (contents.length < count) {
                val start = contents.length
                val raw = readLegacyValue(reader, """
                    (function(){const v=globalThis.__pawnMigrationSnapshot;
                    if(typeof v!=="string"||v.length!==$count)return null;
                    let end=Math.min($start+$readChunk,v.length), c=v.charCodeAt(end-1);
                    if(end<v.length&&c>=55296&&c<=56319)end--;
                    return v.slice($start,end);})()
                """.trimIndent())
                val part = raw?.let { Json.parseToJsonElement(it) } as? JsonPrimitive
                if (part == null || !part.isString || part.content.length !in 1..minOf(readChunk, count - start))
                    throw PawnSyncError("旧档读取中断，原档没有改动。")
                contents.append(part.content)
            }
            parsePawnLedger(contents.toString()).takeIf { it.hasProgress }
        } finally {
            reader.stopLoading()
            reader.destroy()
        }
    }

private suspend fun readLegacyValue(reader: WebView, expression: String): String? = withTimeoutOrNull(1600) {
    suspendCancellableCoroutine { done ->
        if (reader.url != migrationPage) {
            done.resume(null)
        } else {
            reader.evaluateJavascript(expression) { if (done.isActive) done.resume(it) }
        }
    }
}
