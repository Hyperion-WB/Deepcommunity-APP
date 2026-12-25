package top.deepcommunity.app.ui.geng

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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

private val gengAtlases = LruCache<String, ImageBitmap>(5)
private fun loadGengAtlas(context: Context, key: String): ImageBitmap? = synchronized(gengAtlases) {
    gengAtlases.get(key)?.let { return@synchronized it }
    runCatching {
        context.assets.open("geng-brawl/redraw-$key.webp").use { input ->
            BitmapFactory.decodeStream(input)
                ?.takeIf { it.width == 448 && it.height == 448 }
                ?.asImageBitmap()
                ?.also { gengAtlases.put(key, it) }
        }
    }.getOrNull()
}

/** Uses the same 112×112 tile as the Web account; artwork has no accessibility duplication. */
@Composable
internal fun GengPortrait(heroId: String, modifier: Modifier = Modifier) {
    val sheet = gengSheet(heroId)
    val app = LocalContext.current.applicationContext
    // A tab switch or returning combatant can draw a resident atlas immediately, avoiding a blank frame.
    val cached = remember(sheet?.asset) { sheet?.let { source -> gengAtlases.get(source.asset)?.let { source.asset to it } } }
    val atlas by produceState<Pair<String, ImageBitmap>?>(initialValue = cached, key1 = sheet?.asset) {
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

private val foeNames = listOf(
    "纸箱门卫", "续费墙", "挪车大爷", "贴膜盾友",
    "赶稿学徒", "周会拳手", "排队领班", "大字报踢馆人",
    "已读刺客", "请假潜水员", "抓包影子", "截屏快手",
    "弹幕小贩", "闪屏术师", "番茄风暴师", "时钟法务",
    "热茶队长", "楼道充电站", "保温桶助手", "售后回音",
)
private val villainNames = listOf(
    "保温杯堡主", "空话秘书长", "热搜炸锅王", "纸签大管家", "摸鱼镜监", "末班收税官",
    "断网总管", "红点催更师", "撤回档案官", "已读风控员",
    "倒伞守门员", "门禁铁牌手", "碎稿夜鸦", "台灯鱼术师", "发条修表师", "催件甲虫",
)
private data class FoeSheet(val asset: String, val gridColumns: Int, val gridRows: Int, val cell: Int)
private val gengFoeAtlas = LruCache<String, ImageBitmap>(3)
private fun loadGengFoe(context: Context, name: String): ImageBitmap? = synchronized(gengFoeAtlas) {
    gengFoeAtlas.get(name)?.let { return@synchronized it }
    runCatching { context.assets.open("geng-brawl/$name.webp").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }
        .getOrNull()?.also { gengFoeAtlas.put(name, it) }
}

@Composable
internal fun GengBattlePortrait(id: String, name: String, role: String, modifier: Modifier = Modifier) {
    if (gengSheet(id) != null) {
        GengPortrait(id, modifier)
        return
    }
    val app = LocalContext.current.applicationContext
    val bossIndex = villainNames.indexOf(name)
    val mobIndex = foeNames.indexOf(name)
    val sheet = when {
        bossIndex >= 0 -> FoeSheet("redraw-villains", 4, 4, bossIndex)
        mobIndex >= 0 -> FoeSheet("mobs", 4, 5, mobIndex)
        // Some older servers rename the same roles by chapter; do not reuse an allied hero as a fallback.
        else -> listOf("tank", "warrior", "assassin", "mage", "support").indexOf(role).takeIf { it >= 0 }
            ?.let { FoeSheet("mobs", 4, 5, it * 4 + (name.hashCode().ushr(1) % 4)) }
    }
    val atlas by produceState<Pair<FoeSheet, ImageBitmap>?>(null, sheet) {
        value = if (sheet == null) null else withContext(Dispatchers.IO) {
            val preferred = loadGengFoe(app, sheet.asset)
            if (preferred != null) sheet to preferred
            else if (bossIndex in 0..9) loadGengFoe(app, "bosses")?.let { FoeSheet("bosses", 5, 2, bossIndex) to it }
            else null
        }
    }
    val ready = atlas?.takeIf { it.first == sheet || it.first.asset == "bosses" && it.first.cell == bossIndex }
    if (ready == null) {
        androidx.compose.foundation.layout.Box(modifier, contentAlignment = androidx.compose.ui.Alignment.Center) {
            androidx.compose.material3.Text(name.take(1), style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        }
    } else Canvas(modifier) {
        val (source, asset) = ready
        val w = asset.width / source.gridColumns
        val h = asset.height / source.gridRows
        if (size.width >= 1f && size.height >= 1f && w > 0 && h > 0) drawImage(
            image = asset, srcOffset = IntOffset((source.cell % source.gridColumns) * w, (source.cell / source.gridColumns) * h),
            srcSize = IntSize(w, h), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.None,
        )
    }
}
