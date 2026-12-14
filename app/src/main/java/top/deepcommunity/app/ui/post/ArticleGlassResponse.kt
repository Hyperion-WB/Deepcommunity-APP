package top.deepcommunity.app.ui.post

internal enum class ArticleGlassFace(
    private val spread: Float,
    private val compression: Float,
    private val travel: Float
) {
    Rail(.025f, .080f, 1.25f),
    Editor(.009f, .029f, 1.15f);

    fun scaleX(pressure: Float) = 1f + spread * bounded(pressure)
    fun scaleY(pressure: Float) = 1f - compression * bounded(pressure)
    fun offsetDp(pressure: Float) = travel * bounded(pressure)

    private fun bounded(pressure: Float) = pressure.coerceIn(-.25f, 1f)
}

/** A completed quick tap should show pressure even if released within one frame.
 * A drag, selection hold or canceled pointer just settles from its present value. */
internal fun articleTapPeak(pressed: Float, completed: Boolean): Float? =
    .66f.takeIf { completed && pressed < .53f }
