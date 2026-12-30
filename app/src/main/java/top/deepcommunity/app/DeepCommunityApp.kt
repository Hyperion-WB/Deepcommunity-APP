package top.deepcommunity.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.imageLoader
import kotlinx.coroutines.flow.collect
import coil.memory.MemoryCache
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import top.deepcommunity.app.core.media.ArtworkCacheInterceptor
import top.deepcommunity.app.core.media.artworkCalls
import javax.inject.Inject

@HiltAndroidApp
class DeepCommunityApp : Application(), ImageLoaderFactory {

    @Inject
    lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var notificationSession: top.deepcommunity.app.core.network.TokenManager

    override fun onCreate() {
        super.onCreate()
        // Previous versions mixed authenticated and public images in this Coil-only
        // cache. Never reopen it; discard disposable old thumbnails off the UI thread.
        CoroutineScope(Dispatchers.IO).launch { cacheDir.resolve("image_cache").deleteRecursively(); cacheDir.resolve("public_art_v1").deleteRecursively() }
        // Account namespaces prevent old entries from ever being read. Also reclaim
        // local media on logout/replacement without touching persistent user data.
        val initialArtworkGeneration = notificationSession.chatSessionGeneration.value
        CoroutineScope(Dispatchers.IO).launch {
            notificationSession.chatSessionGeneration.collect { generation ->
                if (generation != initialArtworkGeneration) {
                    imageLoader.memoryCache?.clear()
                    imageLoader.diskCache?.clear()
                }
            }
        }
        // 初始化主题配置与原生通知渠道
        top.deepcommunity.app.core.common.ThemeManager.init(this)
        top.deepcommunity.app.core.notification.DeepNotificationHelper.createNotificationChannel(this)
        top.deepcommunity.app.core.notification.ArtistLiveNotifications.initialize(this)
        top.deepcommunity.app.core.notification.BackgroundGroupChecks.observeSession(this, notificationSession)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .callFactory { artworkCalls(okHttpClient) }
            .components { add(ArtworkCacheInterceptor(
                session = notificationSession::artworkSession
            )) }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("artwork_v2"))
                    .maxSizePercent(0.02)
                    .minimumMaxSizeBytes(16L * 1024 * 1024)
                    .maximumMaxSizeBytes(192L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
