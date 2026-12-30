package top.deepcommunity.app.core.designsystem.component

/** Surface roles share one neutral material; only density and optical reach
 * change. No dynamic background reads for repeated controls or list rows. */
internal enum class GlassPlane { Dock, Composer, Segments, Search, Tool, Action, Panel, Sheet }

internal data class GlassOpticProfile(
    val bodyOpacity: Float,
    val keyLight: Float,
    val rimLight: Float,
    val shadowLobe: Float
)

internal fun glassOpticProfile(plane: GlassPlane, dark: Boolean): GlassOpticProfile {
    val opacity = when (plane) {
        GlassPlane.Dock -> if (dark) .71f else .63f
        GlassPlane.Composer -> if (dark) .81f else .69f
        GlassPlane.Segments -> if (dark) .64f else .57f
        GlassPlane.Search -> if (dark) .73f else .63f
        GlassPlane.Tool -> if (dark) .70f else .58f
        GlassPlane.Action -> .98f
        GlassPlane.Panel -> if (dark) .66f else .52f
        GlassPlane.Sheet -> if (dark) .94f else .93f
    }
    return GlassOpticProfile(
        bodyOpacity = opacity,
        keyLight = when (plane) {
            GlassPlane.Action -> if (dark) .22f else .28f
            GlassPlane.Sheet -> if (dark) .34f else .70f
            else -> if (dark) .39f else .64f
        },
        rimLight = if (dark) .34f else .67f,
        shadowLobe = if (dark) .32f else .21f
    )
}

internal data class GlassSceneProfile(
    val brightness: Float,
    val contrast: Float,
    val saturation: Float
)

/** Parameters for Backdrop's colorControls transform. Neutralize busy photo
 * detail without tinting the stationary glass body or processing the glyphs. */
internal fun glassSceneProfile(dark: Boolean): GlassSceneProfile = if (dark) {
    GlassSceneProfile(brightness = -.33f, contrast = .36f, saturation = .60f)
} else {
    // Keep the live image just light enough for dark ink, without clipping
    // almost every bright pixel to white (the previous milky film).
    GlassSceneProfile(brightness = .275f, contrast = .50f, saturation = .78f)
}


/** Backed floating surfaces can expose a little more of the refracted image.
 * Without a sample, keep the existing readable backing on low-end devices. */
internal fun glassBackingOpacity(plane: GlassPlane, dark: Boolean, hasBackdrop: Boolean): Float {
    val base = glassOpticProfile(plane, dark).bodyOpacity
    if (!hasBackdrop) return base
    return when (plane) {
        GlassPlane.Dock -> base - if (dark) .045f else .09f
        GlassPlane.Composer -> base - if (dark) .035f else .075f
        GlassPlane.Search -> base - if (dark) .025f else .07f
        else -> base
    }
}

/** AGSL lens parameters in physical dp, scaled only into the bounded sample.
 * Old renderers retain a clear static shell and a subtle blur, not fake refraction. */
internal data class GlassLensProfile(val shoulderDp: Float, val offsetDp: Float, val fallbackBlurDp: Float)

internal fun glassLensProfile(dark: Boolean): GlassLensProfile =
    if (dark) GlassLensProfile(15f, 27f, 1f)
    else GlassLensProfile(17f, 32f, .45f)

/** Only the center of a sampled input needs a neutral supporting veil.
 * The navigation dock and glass shoulders remain clear and retain the live lens. */
internal fun glassReadabilityOpacity(plane: GlassPlane, dark: Boolean, sampled: Boolean): Float =
    if (dark || !sampled) 0f else when (plane) {
        GlassPlane.Composer -> .45f
        GlassPlane.Search -> .46f
        GlassPlane.Segments -> .47f
        else -> 0f
    }

internal fun glassContactStrength(rawPressure: Float): Float {
    val p = if (rawPressure.isFinite()) rawPressure.coerceIn(0f, 1f) else 0f
    // Starts gently, and remains visible for the short release tail.
    return p * (.66f + .34f * p)
}

internal fun glassContactAxis(position: Float, inset: Float, extent: Float): Float =
    if (!extent.isFinite() || extent <= 0f) 0f
    else if (!position.isFinite() || !inset.isFinite()) extent / 2f
    else (position - inset).coerceIn(0f, extent)

/** Sampled fixed tools need only a thin neutral face, not a second milky
 * backing. Prominent buttons retain contrast for white/accent foreground ink. */
internal fun glassToolFilmOpacity(dark: Boolean, prominent: Boolean): Float = when {
    prominent -> if (dark) .76f else .72f
    dark -> .27f
    else -> .22f
}

/** The central surface remains calm; directional light stays on the shoulders. */
internal fun glassKeyStrength(plane: GlassPlane, dark: Boolean): Float = when (plane) {
    GlassPlane.Dock, GlassPlane.Composer, GlassPlane.Search, GlassPlane.Segments -> if (dark) .78f else .58f
    else -> if (dark) 1f else .82f
}
