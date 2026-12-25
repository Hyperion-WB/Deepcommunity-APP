package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.FarmPlot

/** A self-contained native game material. The treasure, resource and crop colors
 * remain semantic; compact mode uses the caller's normal community palette. */
internal data class FarmGameLook(
    val plain: Boolean,
    val ground: Color,
    val paper: Color,
    val rim: Color,
    val board: Color,
    val green: Color,
    val grass: Color,
    val leaf: Color,
    val gold: Color,
    val sky: Color,
    val wood: Color,
    val soil: Color,
)
internal val LocalFarmGameLook = compositionLocalOf<FarmGameLook?> { null }

@Composable
internal fun FarmGameScaffold(
    plain: Boolean, onPlainChanged: () -> Unit, title: String, subtitle: String?,
    onBack: () -> Unit, onRefresh: () -> Unit, content: @Composable ColumnScope.() -> Unit,
) {
    val outer = MaterialTheme.colorScheme
    val dark = DeepTheme.extended.dark
    val look = remember(dark, plain, outer) {
        if (plain) FarmGameLook(true, outer.background, outer.surface, outer.outlineVariant,
            outer.surfaceVariant, outer.primary, outer.surfaceVariant, outer.primary,
            outer.secondary, outer.surfaceVariant, outer.outline, outer.surface)
        else if (dark) FarmGameLook(false, Color(0xFF102319), Color(0xFF24392A), Color(0xFF648252),
            Color(0xFF354D35), Color(0xFFB9E58F), Color(0xFF5B8747), Color(0xFF96C768),
            Color(0xFFF1C66E), Color(0xFF406B70), Color(0xFFBA8755), Color(0xFF79563A))
        else FarmGameLook(false, Color(0xFFE9F0D8), Color(0xFFFFF7DB), Color(0xFF83A469),
            Color(0xFFD4E6B9), Color(0xFF2E653A), Color(0xFF86B64E), Color(0xFF40813B),
            Color(0xFFE1A342), Color(0xFFAEDCE8), Color(0xFFC98B56), Color(0xFFA47547))
    }
    val gameColors = if (plain) outer else outer.copy(
        background = look.ground, surface = look.paper, surfaceVariant = look.board,
        surfaceContainer = look.paper, surfaceContainerHigh = look.board,
        primary = look.green, onPrimary = if (dark) Color(0xFF18281B) else Color(0xFFFFF9E7),
        primaryContainer = look.board, onPrimaryContainer = look.green,
        secondaryContainer = look.board, onSecondaryContainer = outer.onSurface,
        outline = look.rim, outlineVariant = look.rim,
        onSurface = if (dark) Color(0xFFF0EBDD) else Color(0xFF2C3A29),
        onSurfaceVariant = if (dark) Color(0xFFC1C9B7) else Color(0xFF506047),
        onBackground = if (dark) Color(0xFFF0EBDD) else Color(0xFF293B29)
    )
    CompositionLocalProvider(LocalFarmGameLook provides look) {
        MaterialTheme(colorScheme = gameColors) {
            Column(Modifier.fillMaxSize().background(look.ground).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassBackButton(onClick = onBack)
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                        subtitle?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    // Show the *active* presentation, not the destination. A
                    // previous screenshot labelled 田园 while actually in 简洁.
                    GlyphFilledTonalButton(onClick = onPlainChanged, contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.semantics {
                            stateDescription = if (plain) "当前简洁模式，点击切换田园模式" else "当前田园模式，点击切换简洁模式"
                        }) {
                        Text(if (plain) "简洁模式" else "田园模式", color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    GlyphTextButton(onClick = onRefresh, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        FarmActionIcon(FarmGlyph.Refresh, Modifier.size(20.dp), description = "刷新菜园")
                    }
                }
                // Fixed top navigation, rather than each farm section recreating a page header.
                Box(Modifier.fillMaxWidth().height(1.dp).background(look.rim.copy(alpha = .6f)))
                content()
            }
        }
    }
}

@Composable
internal fun FarmGamePanel(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val look = LocalFarmGameLook.current
    if (look == null || look.plain) {
        GlassBox(modifier, shape = top.deepcommunity.app.core.designsystem.theme.DeepCorners.Card, content = content)
        return
    }
    val shape = RoundedCornerShape(13.dp)
    Surface(modifier = modifier, shape = shape, color = look.paper,
        border = BorderStroke(1.dp, look.rim), contentColor = MaterialTheme.colorScheme.onSurface) {
        Box(Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
internal fun FarmLocationHeading(glyph: FarmGlyph, title: String, detail: String? = null,
    modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (LocalDensity.current.fontScale < 1.45f) FarmLocationArt(glyph, Modifier.size(46.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            detail?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun FarmLocationArt(glyph: FarmGlyph, modifier: Modifier = Modifier) {
    val look = LocalFarmGameLook.current
    if (look == null || look.plain) {
        Box(modifier, contentAlignment = Alignment.Center) {
            FarmActionIcon(glyph, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
        }
        return
    }
    Canvas(modifier.clip(RoundedCornerShape(9.dp))) {
        // Deliberately illustrated object silhouettes, no remote artwork/decode.
        drawRect(look.sky)
        block(look.grass, 0f, .58f, 1f, .42f)
        block(look.soil, 0f, .86f, 1f, .14f)
        when (glyph) {
            FarmGlyph.Orchard, FarmGlyph.Seed -> {
                tree(look, .28f, .24f, .37f)
                tree(look, .72f, .17f, .47f)
                dot(look.gold, .70f, .38f, .05f)
                dot(Color(0xFFD16A49), .32f, .39f, .05f)
            }
            FarmGlyph.Fish, FarmGlyph.Water -> {
                polygon(Color(0xFF6C9CA1), 0f,.61f, .57f,.42f, 1f,.58f,1f,1f,0f,1f)
                stroke(look.sky, .04f,.76f,.38f,.72f,.035f)
                stroke(look.sky, .55f,.89f,.94f,.84f,.035f)
                oval(look.gold, .40f,.62f,.30f,.13f)
                polygon(look.gold,.68f,.68f,.80f,.57f,.80f,.81f)
                stroke(look.wood,.17f,.15f,.62f,.56f,.035f)
                stroke(look.paper,.62f,.56f,.62f,.70f,.014f)
            }
            FarmGlyph.Market -> {
                house(look, .18f, .22f, .64f, .56f, market = true)
            }
            FarmGlyph.Barn, FarmGlyph.Neighbors -> house(look, .20f,.18f,.60f,.62f)
            FarmGlyph.Workshop, FarmGlyph.Tools -> {
                house(look, .14f,.26f,.72f,.54f)
                block(look.wood, .70f,.13f,.12f,.30f)
                dot(look.paper.copy(alpha = .7f), .76f,.12f,.08f)
            }
            FarmGlyph.Shield -> {
                block(look.sky.copy(alpha=.65f), .13f,.35f,.74f,.46f)
                polygon(look.paper, .08f,.35f,.5f,.08f,.92f,.35f)
                stroke(look.wood,.5f,.36f,.5f,.81f,.025f)
                stroke(look.wood,.14f,.58f,.86f,.58f,.025f)
                block(look.leaf,.24f,.67f,.18f,.13f)
                block(look.leaf,.61f,.67f,.18f,.13f)
            }
            else -> {
                block(look.wood,.20f,.22f,.60f,.58f)
                block(look.paper,.25f,.25f,.50f,.48f)
                repeat(3) { i -> block(look.green,.32f,.34f+i*.105f,.35f,.035f) }
                block(look.wood,.44f,.78f,.12f,.15f)
            }
        }
    }
}

@Composable
internal fun FarmGameTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit,
    farmGlyphs: List<FarmGlyph> = emptyList()) {
    val look = LocalFarmGameLook.current
    if (look == null || look.plain) {
        GlassTabs(labels, selected, onSelect, farmGlyphs = farmGlyphs)
        return
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        labels.forEachIndexed { index, label ->
            FarmSelectableTile(index == selected, true, { onSelect(index) }, Modifier.heightIn(min = 48.dp)) {
                Row(Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    farmGlyphs.getOrNull(index)?.let { FarmActionIcon(it, Modifier.size(17.dp), selected = selected == index) }
                    Text(label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
internal fun FarmInventoryLabel(glyph: FarmGlyph, title: String, detail: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        FarmLocationArt(glyph, Modifier.size(36.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
internal fun FarmPastoralArt(modifier: Modifier, weather: String) {
    val look = LocalFarmGameLook.current ?: return
    if (look.plain) return
    val isRain = weather.contains("雨") || weather.contains("rain", ignoreCase = true)
    Canvas(modifier.clip(RoundedCornerShape(10.dp))) {
        drawRect(look.sky)
        dot(if (isRain) look.paper.copy(alpha=.55f) else look.gold, .78f,.19f,.10f)
        polygon(look.leaf.copy(alpha=.55f),0f,.55f,.22f,.32f,.47f,.56f,.80f,.35f,1f,.51f,1f,1f,0f,1f)
        polygon(look.grass,0f,.64f,.29f,.56f,.62f,.68f,1f,.55f,1f,1f,0f,1f)
        polygon(look.soil,.38f,1f,.52f,.67f,.66f,.69f,.80f,1f)
        house(look,.32f,.29f,.36f,.42f)
        tree(look,.16f,.35f,.40f)
        tree(look,.82f,.28f,.46f)
        repeat(4) { i -> block(look.paper, .06f+i*.09f,.80f,.035f,.20f) }
        block(look.paper,.035f,.86f,.36f,.045f)
        if (isRain) repeat(6) { i -> stroke(look.paper.copy(alpha=.65f),.08f+i*.16f,.09f,.04f+i*.16f,.24f,.014f) }
    }
}

/** Responsive board dimensions depend only on viewport and font scale. */
internal fun farmBoardColumns(widthDp: Float, fontScale: Float): Int = when {
    fontScale >= 1.65f || widthDp < 220f -> 1
    fontScale >= 1.25f || widthDp < 340f -> 2
    widthDp >= 620f -> 5
    widthDp >= 455f -> 4
    else -> 3
}

internal fun farmResourceColumns(widthDp: Float, fontScale: Float): Int = when {
    widthDp < 230f || fontScale >= 1.65f -> 1
    widthDp >= 480f && fontScale < 1.25f -> 4
    else -> 2
}

internal enum class FarmPlantArtStage { Empty, Seed, Sprout, Growing, Ripe, Unwell }

internal fun farmPlantArtStage(plot: FarmPlot): FarmPlantArtStage = when {
    plot.evil || plot.rotten || plot.withered -> FarmPlantArtStage.Unwell
    plot.crop == null -> FarmPlantArtStage.Empty
    plot.ready -> FarmPlantArtStage.Ripe
    plot.progress < 16 -> FarmPlantArtStage.Seed
    plot.progress < 54 -> FarmPlantArtStage.Sprout
    else -> FarmPlantArtStage.Growing
}

@Composable
internal fun FarmPlotArt(plot: FarmPlot, modifier: Modifier) {
    val look = LocalFarmGameLook.current ?: return
    Canvas(modifier) {
        val stage = farmPlantArtStage(plot)
        val ground = if (plot.soil == "dry") Color(0xFFB28D5C) else look.soil
        drawRect(look.grass)
        val inset = .035f
        val shadow = Color(0xFF4E432A)
        block(shadow, inset,.13f,1f-2*inset,.82f)
        block(ground, inset,.07f,1f-2*inset,.80f)
        block(look.wood.copy(alpha=.55f), inset,.07f,1f-2*inset,.065f)
        repeat(3) { row ->
            val y = .27f + row * .25f
            stroke(shadow.copy(alpha=.4f), .10f,y,.90f,y,.035f)
        }
        if (plot.soil == "untilled" && stage == FarmPlantArtStage.Empty) {
            repeat(4) { i -> block(look.leaf.copy(alpha=.72f), .12f+i*.21f,.40f+(.15f*(i%2)),.08f,.045f) }
        } else if (stage != FarmPlantArtStage.Empty) {
            val palette = listOf(Color(0xFFE8B35C), Color(0xFFC87445), Color(0xFFC65A49), Color(0xFFB2CA62), Color(0xFF8E749E))
            val fruit = palette[((plot.crop?.hashCode() ?: 0) and Int.MAX_VALUE) % palette.size]
            repeat(3) { i ->
                val x = .23f + .27f*i
                val y = .69f - (i%2)*.12f
                val h = when(stage) {
                    FarmPlantArtStage.Seed -> .06f
                    FarmPlantArtStage.Sprout -> .18f
                    FarmPlantArtStage.Growing -> .32f
                    FarmPlantArtStage.Ripe -> .43f
                    FarmPlantArtStage.Unwell -> .23f
                    FarmPlantArtStage.Empty -> 0f
                }
                val foliage = if (stage == FarmPlantArtStage.Unwell) Color(0xFF81705D) else look.leaf
                if (stage == FarmPlantArtStage.Seed) dot(look.paper,.02f+x,y,.034f)
                else {
                    stroke(foliage,x,y,x,y-h,.043f)
                    oval(foliage,x-.13f,y-h*.78f,.15f,.16f)
                    oval(foliage,x,y-h*.86f,.15f,.14f)
                    if (stage == FarmPlantArtStage.Ripe) {
                        if (plot.tea) {
                            oval(look.green,x-.13f,y-h,.25f,.20f)
                            oval(look.leaf,x-.07f,y-h-.07f,.17f,.16f)
                        } else {
                            dot(fruit,x,y-h,.10f)
                            dot(look.paper.copy(alpha=.60f),x-.027f,y-h-.04f,.027f)
                        }
                    }
                }
            }
        }
        if (plot.soil == "dry" && plot.crop != null) {
            stroke(shadow,.10f,.30f,.18f,.37f,.016f)
            stroke(shadow,.18f,.37f,.13f,.45f,.016f)
        }
    }
}

private fun DrawScope.block(color: Color,x: Float,y: Float,w: Float,h: Float) =
    drawRect(color,Offset(x*size.width,y*size.height),Size(w*size.width,h*size.height))
private fun DrawScope.dot(color: Color,x:Float,y:Float,r:Float) =
    drawCircle(color,r*minOf(size.width,size.height),Offset(x*size.width,y*size.height))
private fun DrawScope.oval(color: Color,x:Float,y:Float,w:Float,h:Float) =
    drawOval(color,Offset(x*size.width,y*size.height),Size(w*size.width,h*size.height))
private fun DrawScope.stroke(color:Color,x1:Float,y1:Float,x2:Float,y2:Float,w:Float) =
    drawLine(color,Offset(x1*size.width,y1*size.height),Offset(x2*size.width,y2*size.height),w*minOf(size.width,size.height),StrokeCap.Round)
private fun DrawScope.polygon(color:Color,vararg pts:Float) {
    val path=Path().apply {
        moveTo(pts[0]*size.width,pts[1]*size.height)
        for (i in 2 until pts.size step 2) lineTo(pts[i]*size.width,pts[i+1]*size.height)
        close()
    }
    drawPath(path,color)
}
private fun DrawScope.tree(look: FarmGameLook,x:Float,y:Float,h:Float){
    block(look.wood,x-.035f,y+h*.52f,.07f,h*.60f)
    oval(look.green,x-.13f,y+.08f,.26f,h*.72f)
    oval(look.leaf,x-.11f,y,.22f,h*.70f)
}
private fun DrawScope.house(look:FarmGameLook,x:Float,y:Float,w:Float,h:Float,market:Boolean=false) {
    block(look.wood,x,y+h*.32f,w,h*.68f)
    block(look.paper,x+.025f,y+h*.36f,w-.05f,h*.60f)
    polygon(if(market) look.green else Color(0xFFA05C46), x-.06f,y+h*.35f,x+w*.5f,y,x+w+.06f,y+h*.35f)
    block(look.wood,x+w*.40f,y+h*.66f,w*.20f,h*.33f)
    block(look.sky,x+w*.12f,y+h*.48f,w*.20f,h*.19f)
    block(look.sky,x+w*.68f,y+h*.48f,w*.20f,h*.19f)
    if(market) repeat(5){ i -> block(if (i%2==0) look.gold else look.paper,x+w*i/5f,y+h*.40f,w/5f,h*.14f) }
}
