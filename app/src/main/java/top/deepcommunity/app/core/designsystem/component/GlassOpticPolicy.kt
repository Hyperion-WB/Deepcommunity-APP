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
        GlassPlane.Dock -> if (dark) .80f else .73f
        GlassPlane.Composer -> if (dark) .84f else .77f
        GlassPlane.Segments -> if (dark) .64f else .61f
        GlassPlane.Search -> if (dark) .79f else .73f
        GlassPlane.Tool -> if (dark) .70f else .61f
        GlassPlane.Action -> .98f
        GlassPlane.Panel -> if (dark) .71f else .63f
        GlassPlane.Sheet -> if (dark) .93f else .95f
    }
    return GlassOpticProfile(
        bodyOpacity = opacity,
        keyLight = when (plane) {
            GlassPlane.Action -> if (dark) .22f else .28f
            GlassPlane.Sheet -> if (dark) .34f else .70f
            else -> if (dark) .39f else .82f
        },
        rimLight = if (dark) .29f else .57f,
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
    GlassSceneProfile(brightness = -.27f, contrast = .25f, saturation = .42f)
} else {
    GlassSceneProfile(brightness = .39f, contrast = .20f, saturation = .44f)
}
