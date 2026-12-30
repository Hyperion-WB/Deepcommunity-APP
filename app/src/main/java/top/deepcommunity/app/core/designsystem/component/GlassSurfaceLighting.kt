package top.deepcommunity.app.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

internal fun glassNeutralBody(plane: GlassPlane, dark: Boolean): Color {
    val base = when (plane) {
        GlassPlane.Segments -> if (dark) Color(0xFF29292C) else Color(0xFFDEDFE1)
        GlassPlane.Tool -> if (dark) Color(0xFF414144) else Color(0xFFE4E5E7)
        GlassPlane.Search -> if (dark) Color(0xFF29292C) else Color(0xFFF4F4F5)
        else -> if (dark) Color(0xFF252527) else Color(0xFFF9F9FA)
    }
    return base.copy(alpha = glassOpticProfile(plane, dark).bodyOpacity)
}

internal fun glassControlHueWeight(plane: GlassPlane, dark: Boolean, tension: Float): Float {
    val pressure = tension.coerceIn(0f, 1f)
    return when (plane) {
        GlassPlane.Action -> if (dark) .20f + .10f * pressure else .25f + .14f * pressure
        GlassPlane.Tool -> if (dark) .15f + .11f * pressure else .18f + .15f * pressure
        else -> 0f
    }
}

/** Shared reflections for small or fixed faces. Caller clips only the optical
 * backing. No bitmap/shader allocations on scroll or individual press frames. */
internal fun Modifier.glassFaceLighting(
    plane: GlassPlane,
    dark: Boolean,
    tension: () -> Float = { 0f },
    opticalGain: Float = 1f
): Modifier = composed {
    val localTint = DeepTheme.extended.interactionGlow
    drawWithCache {
        val w = size.width
        val h = size.height
        if (w < 1f || h < 1f) return@drawWithCache onDrawBehind { }
        val film = glassOpticProfile(plane, dark)
        val sheet = plane == GlassPlane.Sheet
        // Keep sheet lighting fixed at the header, independently of scroll length.
        val reach = if (sheet) minOf(h, 92.dp.toPx()) else h
        val lowFilm = glassKeyStrength(plane, dark)
        val key = Brush.radialGradient(
            .0f to Color.White.copy(alpha = film.keyLight),
            .45f to Color.White.copy(alpha = film.keyLight * .27f),
            1f to Color.Transparent,
            center = Offset(minOf(reach * .62f, w * .36f), -reach * .37f),
            radius = reach * 1.09f
        )
        if (sheet) {
            // The radial key is fully transparent below radius minus its
            // negative centre (about 72% of reach). Preserve that exact sheen
            // while painting only the first small strip and allocating no
            // bottom bevel, lower reflection or pigment shaders for a sheet.
            val band = sheetGlowBandPx(h, reach)
            val cap = minOf(8.dp.toPx(), band).coerceAtLeast(1f)
            val capLight = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (dark) .56f else .82f),
                .20f to Color.White.copy(alpha = if (dark) .18f else .25f),
                1f to Color.Transparent, endY = cap
            )
            return@drawWithCache onDrawBehind {
                val p = tension().coerceIn(0f, 1f)
                drawRect(key, size = Size(w, band), alpha = (.57f + .31f * p) * opticalGain * lowFilm)
                // Only an 8dp header edge, never another full-sheet overlay.
                drawRect(capLight, size = Size(w, cap), alpha = opticalGain)
            }
        }
        val lower = Brush.radialGradient(
            listOf(Color.White.copy(alpha = film.rimLight), Color.Transparent),
            center = Offset(w - minOf(w * .25f, h * .51f), h * 1.11f),
            radius = h * .58f
        )
        val bevel = Brush.verticalGradient(
            .0f to Color.White.copy(alpha = film.rimLight * .46f),
            .075f to Color.Transparent,
            .76f to Color.Transparent,
            .94f to Color.Black.copy(alpha = film.shadowLobe * .74f),
            1f to Color.Transparent,
            endY = h
        )
        val pigment = localTint?.takeIf { glassControlHueWeight(plane, dark, 0f) > 0f }?.let { tint ->
            // A small, feathered reflection hugging one shoulder. It never becomes
            // a tinted field across the control or a page-wide wash.
            Brush.radialGradient(
                0f to tint, .32f to tint.copy(alpha = .66f),
                .7f to tint.copy(alpha = .12f), 1f to Color.Transparent,
                center = Offset(w * .82f, h * .89f),
                radius = minOf(w * .62f, h * .85f).coerceAtLeast(1f),
            )
        }
        onDrawBehind {
            val p = tension().coerceIn(0f, 1f)
            drawRect(bevel, alpha = opticalGain * lowFilm)
            if (pigment != null) drawRect(pigment, alpha = glassControlHueWeight(plane, dark, p) * opticalGain)
            drawRect(key, alpha = (.57f + .31f * p) * opticalGain * lowFilm)
            drawRect(lower, alpha = (.45f + .28f * p) * opticalGain * lowFilm)
        }
    }
}

/**
 * A small cast reflection under one shoulder, independent of the clipped glass
 * face. Draw before clipping the face, with no added layout or pointer region.
 */
internal fun Modifier.glassAccentSpill(
    dark: Boolean, strength: () -> Float, enabled: Boolean = true,
): Modifier = composed {
    val tint = DeepTheme.extended.interactionGlow
    if (tint == null || !enabled) Modifier else drawWithCache {
        val w = size.width
        val h = size.height
        if (w < 1f || h < 1f) return@drawWithCache onDrawBehind { }
        val reach = minOf(4.5.dp.toPx(), h * .18f)
        val centre = Offset(w * .60f, h - reach * .35f)
        val extent = minOf(w * .44f, 40.dp.toPx()).coerceAtLeast(1f)
        val halo = Brush.radialGradient(
            0f to tint, .36f to tint.copy(alpha = .72f),
            .71f to tint.copy(alpha = .21f), 1f to Color.Transparent,
            center = centre, radius = extent,
        )
        onDrawBehind {
            val opacity = strength().coerceIn(0f, 1f) * if (dark) .43f else .39f
            if (opacity > .005f) scale(1f, reach * 1.35f / extent, pivot = centre) {
                drawRect(halo, topLeft = centre - Offset(extent, extent),
                    size = Size(extent * 2f, extent * 2f), alpha = opacity)
            }
        }
    }
}

internal enum class GlassPigment { Rest, Selected, Prominent }

/** Avoid a white rim as the only color cue. The lens itself retains its hue. */
internal fun glassPigmentAlpha(kind: GlassPigment, dark: Boolean, rawStrength: Float = 1f): Float {
    val strength = if (rawStrength.isFinite()) rawStrength.coerceIn(0f, 1f) else 0f
    val fill = when (kind) {
        GlassPigment.Rest -> if (dark) .17f else .25f
        GlassPigment.Selected -> if (dark) .26f else .35f
        // Prominent surfaces already have an opaque contrasting accent undercoat.
        GlassPigment.Prominent -> if (dark) .17f else .21f
    }
    return fill * strength
}

internal fun Modifier.glassPigmentedFace(
    kind: GlassPigment, dark: Boolean, strength: () -> Float = { 1f },
    enabled: Boolean = true, color: Color? = null,
): Modifier = composed {
    val tint = color ?: DeepTheme.extended.interactionGlow
    if (!enabled || tint == null) Modifier else drawWithCache {
        val fill = Brush.verticalGradient(
            0f to tint.copy(alpha = .67f),
            .44f to tint,
            .82f to tint.copy(alpha = .85f),
            1f to tint.copy(alpha = .62f),
        )
        onDrawBehind {
            val alpha = glassPigmentAlpha(kind, dark, strength())
            if (alpha > .002f) drawRect(fill, alpha = alpha)
        }
    }
}

/** Selected lens hints at transmission, not a solid opaque white tile. */
internal fun glassLensFill(dark: Boolean, height: Float): Brush = Brush.verticalGradient(
    .0f to (if (dark) Color(0xD9626265) else Color(0xD9FFFFFF)),
    .17f to (if (dark) Color(0xB147474A) else Color(0x9AFBFCFE)),
    .58f to (if (dark) Color(0x832C2C2F) else Color(0x40F3F6F9)),
    .89f to (if (dark) Color(0xB4434346) else Color(0x88E9EEF2)),
    1f to (if (dark) Color(0xB8555558) else Color(0xCEFFFFFF)),
    endY = height
)
