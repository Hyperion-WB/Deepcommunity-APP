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
private object AnonymousArtwork
private class NotShared : IOException("Artwork requires uncached delivery")

/** Coil invokes this before reading either cache. Hiding a tile after an account
 * switch is insufficient if it has already returned a URL-only cache hit. */
internal class ArtworkCacheInterceptor(
    private val signedIn: () -> Boolean, private val generation: () -> Long
) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val model = request.data
        if (model is Int) return chain.proceed(request) // compiled Android resources
        val url = when (model) {
            is String, is Uri, is HttpUrl -> model.toString()
            else -> ""
        }
        val face = request.tags.tag(AvatarFaceOnly::class.java) != null
        val access = artworkAccess(url, request.headers.size != 0, face, face && signedIn())
        if (access == ArtworkAccess.PACKAGED) return chain.proceed(request)
        val next = request.newBuilder()
        when (access) {
            ArtworkAccess.ANONYMOUS -> {
                next.tag(AnonymousArtwork::class.java, AnonymousArtwork)
                    .diskCacheKey("public-art-v1:" + url)
                    .memoryCacheKey(null as String?)
                    .setParameter("dc.art.scope", "anonymous-v1")
            }
            ArtworkAccess.SESSION_AVATAR -> {
                next.diskCachePolicy(CachePolicy.DISABLED)
                    .memoryCacheKey(null as String?)
                    .setParameter("dc.art.scope", "avatar:" + generation())
            }
            else -> next.diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED)
        }
        val result = chain.proceed(next.build())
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
    return routeArtworkCalls(authenticated, anonymous)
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
