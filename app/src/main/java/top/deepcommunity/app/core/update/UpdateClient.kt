package top.deepcommunity.app.core.update

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

@Suppress("DEPRECATION")
private fun PackageInfo.certificate(): String? {
    val signers = if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures
    return signers?.singleOrNull()?.toByteArray()?.sha256()
}

internal class UpdateClient(private val context: Context) {
    // Never reuse the authenticated community API client or its interceptors.
    private val http by lazy {
        OkHttpClient.Builder().cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .connectTimeout(12, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.MINUTES).build()
    }
    @Suppress("DEPRECATION")
    private val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
                        else PackageManager.GET_SIGNATURES
    private val installed by lazy { context.packageManager.getPackageInfo(context.packageName, flags) }
    private val prefs by lazy { context.getSharedPreferences("official_updates", Context.MODE_PRIVATE) }

    private suspend fun <T> request(url: String, read: (Response) -> T): T =
        suspendCancellableCoroutine { pending ->
            val call = http.newCall(Request.Builder().url(url)
                .header("User-Agent", "DeepCommunity-Android")
                .header("Accept-Encoding", "identity").build())
            pending.invokeOnCancellation { call.cancel() }
            try {
                pending.resume(call.execute().use(read))
            } catch (e: Exception) {
                if (pending.isActive) pending.resumeWithException(e)
            }
        }

    suspend fun checkForRelease(manual: Boolean): Release? = withContext(Dispatchers.IO) {
        if (context.packageName != APP_ID || installed.certificate() != RELEASE_CERT ||
            (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            throw UnsupportedOperationException()
        }
        val version = requireNotNull(installed.versionName)
        val now = System.currentTimeMillis()
        if (freshCheck(now, prefs.getLong("checked", 0L))) {
            if (!manual) return@withContext null
            prefs.getString("payload", null)?.let { return@withContext selectRelease(it, version) }
        }
        // Rate-limit even failed automatic checks; only a user can retry a failed request.
        prefs.edit().putLong("checked", now).remove("payload").apply()
        val payload = request("https://api.github.com/repos/$REPOSITORY/releases/latest") { response ->
            check(response.code == 200)
            val source = requireNotNull(response.body).source()
            require(!source.request(512 * 1024L + 1))
            source.readUtf8()
        }
        val release = selectRelease(payload, version)
        prefs.edit().putString("payload", payload).apply()
        release
    }

    suspend fun download(release: Release, progress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "verified-updates").apply { mkdirs() }
        val apk = File(folder, release.sha256 + ".apk")
        val incoming = File.createTempFile("updating-", ".apk", context.cacheDir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var received = 0L
            var lastPercent = -1
            fun consume(response: Response) {
                check(response.code == 200)
                val body = requireNotNull(response.body)
                require(body.contentLength() == -1L || body.contentLength() == release.bytes)
                val buffer = ByteArray(64 * 1024)
                incoming.outputStream().use { out ->
                    val input = body.byteStream()
                    while (true) {
                        ensureActive()
                        val count = input.read(buffer)
                        if (count == -1) break
                        received += count
                        require(received <= release.bytes)
                        digest.update(buffer, 0, count)
                        out.write(buffer, 0, count)
                        val percent = (received * 100 / release.bytes).toInt()
                        if (percent != lastPercent) progress(percent)
                        lastPercent = percent
                    }
                }
            }
            val redirect = request(release.url) { response ->
                if (response.code in setOf(301, 302, 303, 307, 308)) {
                    requireNotNull(response.header("Location")).also { require(trustedCdn(it)) }
                } else {
                    consume(response)
                    null
                }
            }
            if (redirect != null) request(redirect, ::consume)
            ensureActive()
            require(release.matchesDownload(received, digest.digest().hex()))
            val archive = requireNotNull(context.packageManager.getPackageArchiveInfo(incoming.path, flags))
            require(validUpgrade(release, installed.versionName.orEmpty(), PackageInfoCompat.getLongVersionCode(installed),
                installed.certificate(), archive.packageName, archive.versionName,
                PackageInfoCompat.getLongVersionCode(archive), archive.certificate()))
            require(archive.applicationInfo?.let { it.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0 } == true)
            ensureActive()
            check(incoming.renameTo(apk))
            folder.listFiles()?.filter { it != apk && it.extension == "apk" }?.forEach { it.delete() }
            apk
        } finally {
            incoming.delete()
        }
    }
}
