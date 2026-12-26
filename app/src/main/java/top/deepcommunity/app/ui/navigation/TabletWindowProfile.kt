package top.deepcommunity.app.ui.navigation

/** Window dimensions, not the device model. Use stable configuration height
 * (before keyboard insets) so showing the IME does not switch layouts. */
internal data class TabletWindowProfile(
    val widthDp: Float,
    val fontScale: Float = 1f,
    val heightDp: Float = Float.POSITIVE_INFINITY,
    val smallestWidthDp: Float = 0f,
    val landscapeWindow: Boolean = true,
) {
    private val safeWidth = widthDp.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    private val textScale = fontScale.takeIf { it.isFinite() }?.coerceIn(1f, 2f) ?: 1f
    private val safeHeight = heightDp.takeIf { it.isFinite() && it > 0f } ?: Float.POSITIVE_INFINITY
    // A short landscape viewport cannot afford a tablet master/detail.
    // Smallest width disambiguates a tall high-density folded phone from a
    // full tablet; a short freeform/split tablet window uses the same fallback.
    val compactLandscape: Boolean get() = landscapeWindow && safeWidth >= 540f &&
        safeWidth >= safeHeight * 1.20f &&
        (safeHeight < 500f || (smallestWidthDp in 1f..599f && safeHeight < 600f))
    val medium: Boolean get() = !compactLandscape && safeWidth >= 600f
    val split: Boolean get() = !compactLandscape && safeWidth >= 720f + (textScale - 1f) * 300f
    val rail: Boolean get() = !compactLandscape && safeWidth >= 840f + (textScale - 1f) * 260f
    // Wide phones can fit a compact reading/chat index alongside the detail,
    // while normal short landscape screens retain a single focused pane.
    val landscapeDetailSplit: Boolean get() = compactLandscape && safeWidth >= 780f + (textScale - 1f) * 240f
    val detailSplit: Boolean get() = split || landscapeDetailSplit
    // A window-mode transition owns changes of available geometry. A wide
    // landscape phone gaining its index is a real mode change, not a user toggle.
    val presentationKey: String get() = when {
        landscapeDetailSplit -> "landscape-phone-split"
        compactLandscape -> "landscape-phone"
        rail -> "tablet-rail"
        split -> "tablet-split"
        medium -> "tablet-compact"
        else -> "phone"
    }
    val sideNavigation: Boolean get() = rail || compactLandscape
    val sideNavigationWidth: Float get() = if (compactLandscape) 60f else if (rail) 94f else 0f
    val masterWidth: Float get() = if (landscapeDetailSplit) (safeWidth * .29f).coerceIn(225f, 300f) else (safeWidth * .36f).coerceIn(306f, 420f)
    val gameWorkspace: Boolean get() = !compactLandscape && safeWidth >= 810f + (textScale - 1f) * 250f
    val landscapeGameWorkspace: Boolean get() = compactLandscape && safeWidth >= 640f + (textScale - 1f) * 150f
}

/** Use the width of the workspace itself (excluding any navigation rail).
 * Keep both panes usable, even at the smallest tablet width. */
internal const val TabletDividerDp = 28f

internal data class TabletPaneLimits(val minimum: Float, val maximum: Float) {
    fun clamp(width: Float): Float = width.takeIf { it.isFinite() }?.coerceIn(minimum, maximum) ?: minimum
}

internal fun tabletPaneLimits(workspace: Float, fontScale: Float, compactLandscape: Boolean = false): TabletPaneLimits {
    val available = workspace.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val scale = fontScale.takeIf { it.isFinite() }?.coerceIn(1f, 2f) ?: 1f
    val minimumDetail = if (compactLandscape) 420f else 364f
    val max = (available - TabletDividerDp - (minimumDetail + (scale - 1f) * 180f)).coerceIn(0f, if (compactLandscape) 340f else 560f)
    val minimumMaster = if (compactLandscape) 210f else 280f
    return TabletPaneLimits(minOf(minimumMaster + (scale - 1f) * 90f, max), max)
}

/** Only snap when close to a useful berth; arbitrary user widths are retained. */
internal fun tabletPaneRestWidth(width: Float, workspace: Float, limits: TabletPaneLimits): Float {
    val clamped = limits.clamp(width)
    val targets = listOf(limits.minimum, limits.clamp(workspace * .36f),
        limits.clamp(workspace * .42f), limits.maximum)
    val nearest = targets.minByOrNull { kotlin.math.abs(it - clamped) } ?: clamped
    return if (kotlin.math.abs(nearest - clamped) <= 26f) nearest else clamped
}

/** Geometry for a single measurement through manual pane animation. Its
 * viewport can reveal independently without forcing the text to rewrap. */
internal fun tabletReaderFinalWidth(workspace: Float, master: Float, expanded: Boolean): Float {
    val available = workspace.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
    val index = master.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    return (available - if (expanded) index + TabletDividerDp else 0f).coerceIn(1f, available)
}
