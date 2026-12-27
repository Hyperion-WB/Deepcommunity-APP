package top.deepcommunity.app.core.designsystem.component

/** Optical compression by role, shared by native and glass controls. The
 * measured size, semantics and touch target never move with this value. */
internal enum class ControlFaceStyle(val xCompression: Float, val yCompression: Float) {
    Filled(.018f, .040f),
    Tonal(.021f, .036f),
    Outline(.019f, .032f),
    Text(.012f, .020f),
    Pill(.020f, .043f),
    Tool(.068f, .068f),
}

internal fun controlFacePressure(progress: Float, motionAllowed: Boolean): Float =
    if (motionAllowed && progress.isFinite()) progress.coerceIn(-.075f, 1f) else 0f

internal fun ControlFaceStyle.scaleX(progress: Float, motionAllowed: Boolean = true): Float =
    1f - xCompression * controlFacePressure(progress, motionAllowed)

internal fun ControlFaceStyle.scaleY(progress: Float, motionAllowed: Boolean = true): Float =
    1f - yCompression * controlFacePressure(progress, motionAllowed)

/** Stale release/cancel must not interrupt the most recent physical press. */
internal class GlyphPressOwnership<T : Any> {
    private var active: T? = null

    fun begin(token: T): Boolean {
        active = token
        return true
    }

    fun finish(token: T): Boolean {
        if (active !== token) return false
        active = null
        return true
    }
}
