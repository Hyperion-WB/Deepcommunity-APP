package top.deepcommunity.app.core.designsystem.component

import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.CommunityMaterial
import top.deepcommunity.app.core.common.communityMaterial
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** Static chrome uses a translucent fill and cached edge lighting, never a live
 * backdrop capture. Keep large shadows on modal/floating controls only. */
@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = DeepCorners.Panel,
    backgroundColor: Color = DeepTheme.extended.glassBackground,
    borderColor: Color? = null,
    borderWidth: Dp = 0.5.dp,
    elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = DeepTheme.extended.dark
    val edge = DeepTheme.extended.glassBorder
    val glass = if (backgroundColor == DeepTheme.extended.glassBackground) {
        themedGlassBody(GlassPlane.Panel, dark)
    } else backgroundColor
    // Pre-composite the lighting into a single fill. Even repeated GlassBoxes
    // in secondary pages never capture a backdrop or animate during scrolling.
    val fill = remember(dark, glass) {
        val key = Color.White.copy(alpha = if (dark) .15f else .29f)
        val bevelShade = Color.Black.copy(alpha = if (dark) .08f else .027f)
        val reflected = Color.White.copy(alpha = if (dark) .13f else .23f)
        Brush.verticalGradient(
            0f to key.compositeOver(glass),
            .12f to glass,
            .77f to glass,
            .94f to bevelShade.compositeOver(glass),
            1f to reflected.compositeOver(glass)
        )
    }
    val rim = remember(dark, edge) {
        Brush.linearGradient(
            0f to Color.White.copy(alpha = if (dark) .54f else .82f),
            .18f to Color.White.copy(alpha = if (dark) .28f else .39f),
            .49f to edge.copy(alpha = if (dark) .09f else .10f),
            .78f to edge.copy(alpha = if (dark) .15f else .17f),
            1f to Color.White.copy(alpha = if (dark) .36f else .55f)
        )
    }
    val floating = if (elevation > 0.dp) Modifier.shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = Color(0x27000000),
        spotColor = Color(0x47000000)
    ) else Modifier
    Box(
        modifier = modifier
            .then(floating)
            .clip(shape)
            .background(fill)
            .then(if (borderColor == null) Modifier.border(borderWidth, rim, shape)
                  else Modifier.border(borderWidth, borderColor, shape)),
        content = content
    )
}

/** One opaque, cached wash per screen; no capture, bitmap or scroll offset. */
@Composable
fun Modifier.communityCanvas(): Modifier {
    val palette = DeepTheme.extended
    val material = remember(palette.preset, palette.dark) { communityMaterial(palette.preset, palette.dark) }
    return background(rememberCommunityWash(material))
}

/** Gallery uses the exact same directional palette as the page it previews. */
@Composable
internal fun rememberCommunityWash(material: CommunityMaterial): Brush = remember(material) {
    Brush.linearGradient(
        0f to Color(material.keyLight),
        .27f to Color(material.reflectedLight),
        .63f to Color(material.base),
        1f to Color(material.floor)
    )
}

private val RowShape = DeepCorners.Card

/** List rows deliberately skip gradients, shadows and per-row press animations. */
@Composable
fun Modifier.communityRow(): Modifier = clip(RowShape)
    .background(MaterialTheme.colorScheme.surface)
    .border(0.5.dp, DeepTheme.extended.border, RowShape)

/** A single bounded texture behind fixed tools. Keep a paper-coloured veil
 * over the refracted page so moving prose cannot show through button labels. */
@Composable
internal fun BoxScope.ChromeBacking(
    scene: DockBackdrop? = LocalChromeScene.current,
    paper: Color = MaterialTheme.colorScheme.surface,
    radius: Dp = 16.dp,
    reading: Boolean = false,
) {
    if (scene == null || scene.owner !== androidx.compose.ui.platform.LocalView.current) return
    val dark = paper.luminance() < .5f
    Box(Modifier.matchParentSize().dockGlass(scene, 0.dp, dark, radius)
        .background(paper.copy(alpha = if (reading) .82f else .38f))
        .glassFaceLighting(GlassPlane.Panel, dark, opticalGain = if (reading) .38f else .65f))
}
