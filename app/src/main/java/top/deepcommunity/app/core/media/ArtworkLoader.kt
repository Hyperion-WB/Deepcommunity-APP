package top.deepcommunity.app.core.media

import android.net.Uri
import coil.intercept.Interceptor
import coil.request.CachePolicy
import coil.request.ErrorResult
import coil.request.ImageResult
import okhttp3.Authenticator
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException

internal object AvatarFaceOnly
internal object SessionMediaOnly
internal object ArtworkWarmup
internal data class ArtworkRequestOwner(val session: ArtworkSession?)
internal fun coil.request.ImageRequest.Builder.sessionMedia(context: android.content.Context): coil.request.ImageRequest.Builder =
    tag(SessionMediaOnly::class.java, SessionMediaOnly).bindArtworkOwner(context)
internal fun coil.request.ImageRequest.Builder.bindArtworkOwner(context: android.content.Context): coil.request.ImageRequest.Builder {
    val app = context.applicationContext as? top.deepcommunity.app.DeepCommunityApp ?: return this
    return tag(ArtworkRequestOwner::class.java, ArtworkRequestOwner(app.notificationSession.artworkSession()))
}
internal data class ArtworkSession(val scope: String, val generation: Long)
internal data class ArtworkEpoch(val session: ArtworkSession, val cacheAllowed: Boolean)
internal fun sessionArtworkKey(session: ArtworkSession, url: String) = "session-art-v1:${session.scope}:$url"
private class NotSessionCache : IOException("Artwork response does not allow local caching")
private object AnonymousArtwork
private class NotShared : IOException("Artwork requires uncached delivery")

/** Coil invokes this before reading either cache. Hiding a tile after an account
 * switch is insufficient if it has already returned a URL-only cache hit. */
internal class ArtworkCacheInterceptor(
    private val session: () -> ArtworkSession?
) : Interceptor {
    private val noCache = LinkedHashMap<String, Long>()
    @Synchronized private fun knownNoCache(key: String): Boolean {
        val until = noCache[key] ?: return false
        if (until > android.os.SystemClock.elapsedRealtime()) return true
        noCache.remove(key)
        return false
    }
    @Synchronized private fun markNoCache(key: String) {
        if (noCache.size >= 256) noCache.remove(noCache.keys.first())
        noCache[key] = android.os.SystemClock.elapsedRealtime() + 60_000L
    }
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val model = request.data
        if (model is Int) return chain.proceed(request) // compiled Android resources
        val url = when (model) {
            is String, is Uri, is HttpUrl -> model.toString()
            else -> ""
        }
        val face = request.tags.tag(AvatarFaceOnly::class.java) != null
        val current = session()
        val marked = request.tags.tag(SessionMediaOnly::class.java) != null
        val access = artworkAccess(url, request.headers.size != 0, face, current != null, sessionMedia = marked)
        if (access == ArtworkAccess.PACKAGED) return chain.proceed(request)
        val declaredOwner = request.tags.tag(ArtworkRequestOwner::class.java)
        if (access != ArtworkAccess.ANONYMOUS && declaredOwner != null && declaredOwner.session != current)
            return expiredArtwork(request)
        val next = request.newBuilder()
        when (access) {
            ArtworkAccess.ANONYMOUS -> {
                next.tag(AnonymousArtwork::class.java, AnonymousArtwork)
                    .diskCacheKey("public-art-v1:" + url)
                    .memoryCacheKey(null as String?)
                    .setParameter("dc.art.scope", "anonymous-v1")
                if (publicTravelPreview(url)) {
                    // Fixed filenames can be updated by the site. Disk still applies
                    // server freshness; don't retain a decoded preview indefinitely.
                    next.memoryCacheKey("public-travel-v1:$url:m:" + android.os.SystemClock.elapsedRealtime() / 60_000L)
                }
            }
            ArtworkAccess.SESSION_AVATAR, ArtworkAccess.SESSION_MEDIA -> {
                val owner = current ?: return expiredArtwork(request)
                val key = sessionArtworkKey(owner, url)
                if (knownNoCache(key)) {
                    if (request.tags.tag(ArtworkWarmup::class.java) != null) return expiredArtwork(request)
                    next.tag(ArtworkEpoch::class.java, ArtworkEpoch(owner, false))
                        .diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED)
                } else {
                    next.tag(ArtworkEpoch::class.java, ArtworkEpoch(owner, true))
                        .diskCacheKey(key)
                        // Keep short-lived decoded previews; the disk validates server freshness.
                        .memoryCacheKey(key + ":m:" + android.os.SystemClock.elapsedRealtime() / 60_000L)
                }
            }
            else -> next.diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED)
        }
        val sessionBound = access == ArtworkAccess.SESSION_AVATAR || access == ArtworkAccess.SESSION_MEDIA
        if (sessionBound && session() != current) return expiredArtwork(request)
        val result = chain.proceed(next.build())
        if (sessionBound && session() != current) return expiredArtwork(request)
        if (sessionBound && result is ErrorResult &&
            generateSequence(result.throwable) { it.cause }.any { it is NotSessionCache }) {
            val owner = current ?: return expiredArtwork(request)
            markNoCache(sessionArtworkKey(owner, url))
            // A warmup must not fetch a private/no-store resource twice.
            if (request.tags.tag(ArtworkWarmup::class.java) != null) return result
            val fallback = chain.proceed(request.newBuilder()
                .tag(ArtworkEpoch::class.java, ArtworkEpoch(owner, false))
                .diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED).build())
            return if (session() == owner) fallback else expiredArtwork(request)
        }
        // A server that marks an otherwise recognized asset private/no-store must
        // still be able to show it without ever seeding a shared cache. No retry
        // loop, and never retry ordinary offline/404/decode failures.
        if (access == ArtworkAccess.ANONYMOUS && result is ErrorResult &&
            generateSequence(result.throwable) { it.cause }.any { it is NotShared }) {
            return chain.proceed(request.newBuilder().diskCachePolicy(CachePolicy.DISABLED)
                .memoryCachePolicy(CachePolicy.DISABLED).build())
        }
        return result
    }

    private fun expiredArtwork(request: coil.request.ImageRequest) =
        ErrorResult(null, request, IOException("图片所属登录会话已变化"))
}

/** Never send an account cookie or bearer to the public art cache. Share the
 * OkHttp connection pool/dispatcher but not its account interceptors or cache. */
internal fun artworkCalls(authenticated: OkHttpClient): Call.Factory {
    val anonymous = authenticated.newBuilder().apply {
        interceptors().clear()
        networkInterceptors().clear()
    }.cookieJar(CookieJar.NO_COOKIES).authenticator(Authenticator.NONE)
        .proxyAuthenticator(Authenticator.NONE).cache(null)
        .followRedirects(false).followSslRedirects(false)
        .addNetworkInterceptor { chain ->
            val response = chain.proceed(chain.request())
            if (!mayShareArtworkResponse(response)) {
                response.close()
                throw NotShared()
            }
            response
        }.build()
    val scoped = authenticated.newBuilder()
        .followRedirects(false).followSslRedirects(false).cache(null).apply {
            // The final transport response, after normal authentication/refresh,
            // must pass the same gate regardless of whether a network interceptor
            // or an application transport supplied it.
            interceptors().add(0, okhttp3.Interceptor { chain ->
                val response = chain.proceed(chain.request())
                if (!mayStoreSessionArtworkResponse(response)) {
                    response.close()
                    throw NotSessionCache()
                }
                response
            })
        }.build()
    return object : Call.Factory {
        override fun newCall(request: okhttp3.Request): Call {
            val epoch = request.tag(ArtworkEpoch::class.java)
            return when {
                epoch?.cacheAllowed == true -> scoped.newCall(request)
                epoch != null -> authenticated.newCall(request)
                else -> routeArtworkCalls(authenticated, anonymous).newCall(request)
            }
        }
    }
}

internal fun routeArtworkCalls(authenticated: Call.Factory, anonymous: Call.Factory): Call.Factory {
    return object : Call.Factory {
        override fun newCall(request: okhttp3.Request): Call =
            if (request.tag(AnonymousArtwork::class.java) == null) authenticated.newCall(request)
            else anonymous.newCall(request.newBuilder().removeHeader("Cookie")
                .removeHeader("Authorization").removeHeader("Proxy-Authorization").build())
    }
}

internal fun mayShareArtworkResponse(r: Response): Boolean {
    if (r.code == 401 || r.code == 403 || r.isRedirect) return false
    if (!r.isSuccessful && r.code != 304) return true // normal failure through Coil, no retry
    val vary = r.headers.values("Vary").flatMap { it.split(',') }.map { it.trim() }
    if (r.cacheControl.isPrivate || r.cacheControl.noStore || r.cacheControl.noCache ||
        r.cacheControl.maxAgeSeconds == 0 || r.headers["Set-Cookie"] != null ||
        vary.any { it.isNotEmpty() && !it.equals("Accept-Encoding", ignoreCase = true) }) return false
    if (r.code == 304) return true
    val type = r.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase()
    return type in setOf("image/png", "image/jpeg", "image/webp", "image/gif")
}

/** Private is acceptable only inside an account namespace; no-store, no-cache,
 * cookie-dependent and unauthorized responses may never seed it. */
internal fun mayStoreSessionArtworkResponse(response: Response): Boolean {
    if (response.isRedirect) return false
    if (!response.isSuccessful && response.code != 304) return true // preserve 401 handling
    val directives = response.cacheControl
    if (directives.noStore || directives.noCache || (response.code != 304 && directives.maxAgeSeconds < 60) ||
        response.header("Set-Cookie") != null) return false
    val vary = response.headers.values("Vary").flatMap { it.split(',') }.map { it.trim() }
    if (vary.any { it.isNotEmpty() && it.lowercase() !in setOf("accept-encoding", "authorization") }) return false
    if (response.code == 304) return true
    return response.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase() in
        setOf("image/png", "image/jpeg", "image/webp", "image/gif")
}
