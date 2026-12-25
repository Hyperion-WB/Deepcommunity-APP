package top.deepcommunity.app.ui.navigation

/** Window width, not device model/orientation: split-screen and freeform resizing
 * use the same policy. IME height deliberately does not affect the layout. */
internal data class TabletWindowProfile(val widthDp: Float, val fontScale: Float = 1f) {
    private val safeWidth = widthDp.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    private val textScale = fontScale.takeIf { it.isFinite() }?.coerceIn(1f, 2f) ?: 1f
    val medium: Boolean get() = safeWidth >= 600f
    val split: Boolean get() = safeWidth >= 720f + (textScale - 1f) * 300f
    val rail: Boolean get() = safeWidth >= 840f + (textScale - 1f) * 260f
    val masterWidth: Float get() = (safeWidth * .36f).coerceIn(306f, 420f)
    val gameWorkspace: Boolean get() = safeWidth >= 810f + (textScale - 1f) * 250f
}

/** Use the width of the workspace itself (excluding any navigation rail).
 * Keep both panes usable, even at the smallest tablet width. */
internal const val TabletDividerDp = 28f

internal data class TabletPaneLimits(val minimum: Float, val maximum: Float) {
    fun clamp(width: Float): Float = width.takeIf { it.isFinite() }?.coerceIn(minimum, maximum) ?: minimum
}

internal fun tabletPaneLimits(workspace: Float, fontScale: Float): TabletPaneLimits {
    val available = workspace.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val scale = fontScale.takeIf { it.isFinite() }?.coerceIn(1f, 2f) ?: 1f
    val max = (available - TabletDividerDp - (364f + (scale - 1f) * 180f)).coerceIn(0f, 560f)
    return TabletPaneLimits(minOf(280f + (scale - 1f) * 90f, max), max)
}

/** Only snap when close to a useful berth; arbitrary user widths are retained. */
internal fun tabletPaneRestWidth(width: Float, workspace: Float, limits: TabletPaneLimits): Float {
    val clamped = limits.clamp(width)
    val targets = listOf(limits.minimum, limits.clamp(workspace * .36f),
        limits.clamp(workspace * .42f), limits.maximum)
    val nearest = targets.minByOrNull { kotlin.math.abs(it - clamped) } ?: clamped
    return if (kotlin.math.abs(nearest - clamped) <= 26f) nearest else clamped
}
