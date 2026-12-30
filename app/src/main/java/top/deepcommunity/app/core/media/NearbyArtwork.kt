package top.deepcommunity.app.core.media

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import top.deepcommunity.app.core.common.Constants
import java.net.URLEncoder

/** Derivatives only: never warm unobserved original images, animated photos,
 * arbitrary remote resources or whole history. Match the actual chat tile URL. */
internal fun artworkDerivativePixels(requested: Int): Int = when {
    requested <= 320 -> 320
    requested <= 640 -> 640
    else -> 960
}

internal fun artworkThumbnailUrl(raw: String): String? = artworkThumbnailUrl(raw, 320)

internal fun artworkThumbnailUrl(raw: String, pixels: Int): String? {
    if (pixels !in setOf(320, 640, 960)) return null
    val origin = Constants.BASE_URL.trimEnd('/')
    val url = if (raw.startsWith("/uploads/")) origin + raw else raw
    if (!sessionMediaUrl(url) || !url.startsWith("$origin/uploads/") ||
        url.endsWith(".gif", true)) return null
    val path = url.removePrefix(origin)
    // The existing derivative API rejects its own output/proxy directories and
    // paths over 300 characters. Preserve the visible original in those cases.
    val sourceDir = path.removePrefix("/uploads/").substringBefore('/').lowercase()
    if (path.length > 300 || sourceDir in setOf("derived", "proxy")) return null
    return "$origin/api/users/avatar?path=" + URLEncoder.encode(path, "UTF-8") + "&w=$pixels&private=true"
}

internal fun nearbyArtworkRows(visible: List<Int>, count: Int, radius: Int = 8): List<Int> {
    if (visible.isEmpty() || count <= 0 || radius <= 0) return emptyList()
    val first = visible.minOrNull()!!.coerceAtLeast(0)
    val last = visible.maxOrNull()!!.coerceAtMost(count - 1)
    if (last < first) return emptyList()
    return (1..radius).flatMap { step -> listOf(last + step, first - step) }
        .filter { it in 0 until count }
}

private val warmSlots = Semaphore(2)

internal fun artworkWarmBudget(context: Context): Int {
    val network = context.getSystemService(ConnectivityManager::class.java) ?: return 0
    if (network.getNetworkCapabilities(network.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) != true) return 0
    val lowRam = context.getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice != false
    return if (network.isActiveNetworkMetered || lowRam) 2 else 6
}

internal suspend fun warmArtwork(context: Context, thumbnail: String): Boolean {
    if (!sessionMediaUrl(thumbnail) || "/api/users/avatar?path=" !in thumbnail ||
        !thumbnail.endsWith("&w=320&private=true")) return false
    return warmSlots.withPermit {
        val model = ImageRequest.Builder(context).data(thumbnail).sessionMedia(context)
            .tag(ArtworkWarmup::class.java, ArtworkWarmup)
            .size(320, 320).crossfade(false).build()
        context.imageLoader.execute(model) is SuccessResult
    }
}

/** Called outside lazy rows. Collect only changes in adjacent URLs, not every
 * pixel of a fling. Cancel immediately on new viewport/disposal/background. */
@Composable
internal fun <T> WarmNearbyArtwork(
    rows: List<T>,
    visibleIndices: () -> List<Int>,
    photos: (T) -> List<String>,
    enabled: Boolean = true,
    headerCount: Int = 0,
    budget: (Context) -> Int = ::artworkWarmBudget,
    warmer: suspend (Context, String) -> Boolean = ::warmArtwork,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentRows by rememberUpdatedState(rows)
    val currentVisible by rememberUpdatedState(visibleIndices)
    val currentPhotos by rememberUpdatedState(photos)
    val header by rememberUpdatedState(headerCount)
    val currentBudget by rememberUpdatedState(budget)
    val currentWarmer by rememberUpdatedState(warmer)
    LaunchedEffect(context, lifecycle, enabled) {
        if (!enabled) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val completed = LinkedHashSet<String>()
            snapshotFlow {
                val data = currentRows
                val indices = currentVisible().map { it - header }.filter { it >= 0 }
                nearbyArtworkRows(indices, data.size).asSequence()
                    .flatMap { index -> currentPhotos(data[index]).take(2).asSequence() }
                    .distinct().take(12).toList()
            }.collectLatest { urls ->
                delay(90)
                val limit = currentBudget(context).coerceIn(0, 6)
                if (limit <= 0) return@collectLatest
                for (url in urls.filterNot { it in completed }.take(limit)) {
                    if (currentBudget(context) <= 0) break
                    if (currentWarmer(context, url)) {
                        if (completed.size >= 128) completed.remove(completed.first())
                        completed.add(url)
                    }
                }
            }
        }
    }
}

/** Apply the existing verified-site/session cache policy to an already visible, authorized image. */
@Composable
internal fun rememberSessionArtwork(url: String): ImageRequest {
    val context = LocalContext.current
    return remember(context, url) {
        ImageRequest.Builder(context).data(url).sessionMedia(context).crossfade(false).build()
    }
}
