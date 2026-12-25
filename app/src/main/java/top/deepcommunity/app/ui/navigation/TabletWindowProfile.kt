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
