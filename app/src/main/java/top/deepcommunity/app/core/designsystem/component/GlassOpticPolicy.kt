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
        GlassPlane.Dock -> if (dark) .71f else .67f
        GlassPlane.Composer -> if (dark) .81f else .73f
        GlassPlane.Segments -> if (dark) .64f else .61f
        GlassPlane.Search -> if (dark) .73f else .67f
        GlassPlane.Tool -> if (dark) .70f else .61f
        GlassPlane.Action -> .98f
        GlassPlane.Panel -> if (dark) .66f else .58f
        GlassPlane.Sheet -> if (dark) .955f else .965f
    }
    return GlassOpticProfile(
        bodyOpacity = opacity,
        keyLight = when (plane) {
            GlassPlane.Action -> if (dark) .22f else .28f
            GlassPlane.Sheet -> if (dark) .34f else .70f
            else -> if (dark) .39f else .82f
        },
        rimLight = if (dark) .34f else .56f,
        shadowLobe = if (dark) .32f else .16f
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
    GlassSceneProfile(brightness = -.31f, contrast = .31f, saturation = .48f)
} else {
    GlassSceneProfile(brightness = .44f, contrast = .30f, saturation = .48f)
}


/** Backed floating surfaces can expose a little more of the refracted image.
 * Without a sample, keep the existing readable backing on low-end devices. */
internal fun glassBackingOpacity(plane: GlassPlane, dark: Boolean, hasBackdrop: Boolean): Float {
    val base = glassOpticProfile(plane, dark).bodyOpacity
    if (!hasBackdrop) return base
    return when (plane) {
        GlassPlane.Dock -> base - if (dark) .045f else .035f
        GlassPlane.Composer -> base - if (dark) .035f else .025f
        GlassPlane.Search -> base - .025f
        else -> base
    }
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
