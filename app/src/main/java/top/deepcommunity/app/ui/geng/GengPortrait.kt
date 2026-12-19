package top.deepcommunity.app.ui.geng

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class Sheet(val asset: String, val tile: Int)
private fun gengSheet(id: String): Sheet? {
    if (id.length != 3 || id[0] != 'h') return null
    val n = id.drop(1).toIntOrNull() ?: return null
    return when (n) {
        in 1..16 -> Sheet("cute", n - 1)
        in 17..31 -> Sheet("absurd", n - 17)
        in 32..45 -> Sheet("valor", n - 32)
        in 46..60 -> Sheet("odd", n - 46)
        in 61..73 -> Sheet("rift", n - 61)
        else -> null
    }
}

private val gengAtlases = LruCache<String, Bitmap>(5)
private fun loadGengAtlas(context: Context, key: String): ImageBitmap? = synchronized(gengAtlases) {
    gengAtlases.get(key)?.let { return@synchronized it.asImageBitmap() }
    runCatching {
        context.assets.open("geng-brawl/redraw-$key.webp").use { input ->
            BitmapFactory.decodeStream(input)
                ?.takeIf { it.width == 448 && it.height == 448 }
                ?.also { gengAtlases.put(key, it) }
                ?.asImageBitmap()
        }
    }.getOrNull()
}

/** Uses the same 112×112 tile as the Web account; artwork has no accessibility duplication. */
@Composable
internal fun GengPortrait(heroId: String, modifier: Modifier = Modifier) {
    val sheet = gengSheet(heroId)
    val app = LocalContext.current.applicationContext
    val atlas by produceState<Pair<String, ImageBitmap>?>(initialValue = null, key1 = sheet?.asset) {
        if (sheet != null) value = withContext(Dispatchers.IO) {
            loadGengAtlas(app, sheet.asset)?.let { sheet.asset to it }
        }
    }
    Canvas(modifier) {
        val asset = atlas?.takeIf { it.first == sheet?.asset }?.second
        if (asset != null && sheet != null && size.width >= 1f && size.height >= 1f) {
            drawImage(
                image = asset,
                srcOffset = IntOffset((sheet.tile % 4) * 112, (sheet.tile / 4) * 112),
                srcSize = IntSize(112, 112),
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.None,
            )
        }
    }
}
