package top.deepcommunity.app.ui.farm

import android.content.Context
import androidx.javascriptengine.JavaScriptIsolate
import androidx.javascriptengine.JavaScriptSandbox
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.*

// Escape both braces: Android's ICU regex rejects a bare closing brace.
private val imports = Regex("""(?m)^import\s*\{([^\}]+)\}\s*from\s*['"]\./([a-z0-9-]+\.js)['"];?""")
private val exports = Regex("""(?m)^export\s+(?:const|let|function|class)\s+(\w+)""")
private val declared = Regex("""(?m)^export\s+""")
private val expected = Regex("[a-z0-9-]{1,64}\\.js")

/** Translates the finite set of bundled, named-only ES modules to isolated scopes. */
private fun pawnBundle(context: Context): List<String> {
    val seen = hashSetOf<String>()
    val loaded = arrayListOf("globalThis.pawnModules=Object.create(null);'ok';")
    fun visit(name: String) {
        check(expected.matches(name))
        if (!seen.add(name)) return
        val raw = context.assets.open("border-pawn/" + name).bufferedReader().use { it.readText() }
        imports.findAll(raw).forEach { visit(it.groupValues[2]) }
        val symbols = exports.findAll(raw).map { it.groupValues[1] }.toList()
        val content = declared.replace(imports.replace(raw) { match ->
            val binds = match.groupValues[1].trim().replace(Regex("\\s+as\\s+"), ":")
            "const {" + binds + "}=globalThis.pawnModules[" + JsonPrimitive(match.groupValues[2]) + "];"
        }, "")
        loaded += "globalThis.pawnModules[" + JsonPrimitive(name) + "]=(()=>{'use strict';\n" +
            content + "\nreturn {" + symbols.joinToString(",") + "};})();'ok';"
    }
    visit("native-rules.js")
    return loaded
}

private val directExecutor = Executor { it.run() }

internal class PawnEngineUnavailable(message: String, cause: Throwable? = null) : IllegalStateException(message, cause)

// Android's isolated-engine provider is optional. Missing or incompatible provider code
// can throw linkage failures, not only a RuntimeException. Do not mask cancellation or fatal VM errors.
internal inline fun <T> pawnProviderCall(block: () -> T): T = try {
    block()
} catch (failure: LinkageError) {
    throw PawnEngineUnavailable("系统的当铺规则组件不兼容。更新 Android System WebView 后重试；存档未改动。", failure)
} catch (failure: SecurityException) {
    throw PawnEngineUnavailable("系统拒绝启动隔离的规则组件。可以重试，或更新 Android System WebView。", failure)
}

private suspend fun <T> ListenableFuture<T>.pawnAwait(onDiscard: (T) -> Unit = {}): T =
    suspendCancellableCoroutine { cont ->
        addListener({
            val value = try { get() }
            catch (err: LinkageError) {
                if (cont.isActive) cont.resumeWithException(err)
                return@addListener
            }
            catch (err: Exception) {
                if (cont.isActive) cont.resumeWithException(err)
                return@addListener
            }
            if (cont.isActive) cont.resume(value) { _, discarded, _ -> onDiscard(discarded) }
            else onDiscard(value)
        }, directExecutor)
    }

internal class PawnNativeRules(
    private val sandbox: JavaScriptSandbox,
    private val isolate: JavaScriptIsolate,
) : AutoCloseable {
    private val closed = AtomicBoolean()
    private val calls = Mutex()
    override fun close() {
        if (closed.compareAndSet(false, true)) {
            runCatching { isolate.close() }
            runCatching { sandbox.close() }
        }
    }

    private suspend fun evaluate(source: String): String = pawnProviderCall {
        withTimeoutOrNull(10_000) { isolate.evaluateJavaScriptAsync(source).pawnAwait() }
            ?: throw PawnEngineUnavailable("规则引擎响应超时，请重新打开当铺。")
    }

    private suspend fun call(method: String, payload: JsonObject): JsonObject = calls.withLock {
        val string = payload.toString()
        // Stay below legacy Binder limits even with multi-byte JSON. Strings only,
        // never interpolate the payload as source; the trusted bridge JSON-parses it.
        evaluate("globalThis.pawnPayload='';'ok';")
        for (part in string.chunked(12_000)) {
            evaluate("globalThis.pawnPayload+=" + JsonPrimitive(part) + ";'ok';")
        }
        Json.parseToJsonElement(
            evaluate("pawnNative." + method + "(JSON.parse(pawnPayload));")
        ).jsonObject
    }

    suspend fun open(mode: String, slot: Int, raw: String?, seed: String, week: String?) =
        call("open", buildJsonObject {
            put("mode", mode); put("slot", slot); put("raw", raw)
            put("seed", seed); put("week", week)
        })

    suspend fun propose(action: JsonObject) = call("propose", action)

    suspend fun commit() = calls.withLock { check(evaluate("pawnNative.commit()") == "ok") }

    companion object {
        suspend fun connect(context: Context): PawnNativeRules = pawnProviderCall {
            if (!JavaScriptSandbox.isSupported()) {
                throw PawnEngineUnavailable("此设备暂不支持规则引擎。可更新 Android System WebView 后重试；存档未改动。")
            }
            val modules = withContext(Dispatchers.IO) { pawnBundle(context) }
            val sandbox = withTimeoutOrNull(10_000) {
                JavaScriptSandbox.createConnectedInstanceAsync(context.applicationContext).pawnAwait {
                    runCatching { it.close() }
                }
            } ?: throw PawnEngineUnavailable("当铺规则组件启动超时，请重试。存档未改动。")
            var rules: PawnNativeRules? = null
            var initialized = false
            try {
                val started = PawnNativeRules(sandbox, sandbox.createIsolate())
                rules = started
                for (module in modules) check(started.evaluate(module) == "ok")
                initialized = true
                started
            } finally {
                if (!initialized) {
                    if (rules != null) rules.close() else runCatching { sandbox.close() }
                }
            }
        }
    }
}
