package top.deepcommunity.app.core.designsystem.component

internal fun glyphStage(progress: Float, start: Float, end: Float): Float =
    ((progress - start) / (end - start)).coerceIn(0f, 1f)

internal fun glyphMix(from: Float, to: Float, progress: Float): Float =
    from + (to - from) * progress.coerceIn(0f, 1f)

/** Stagger the three drawing layers without moving the icon's outer bounds. */
internal data class GlyphStages(val contour: Float, val pigment: Float, val detail: Float) {
    companion object {
        fun at(progress: Float) = GlyphStages(
            glyphStage(progress, 0f, .72f),
            glyphStage(progress, .12f, .84f),
            glyphStage(progress, .42f, 1f)
        )
    }
}


/** Transient accent is zero at rest and at the selected end state. */
internal fun glyphAccent(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return 4f * p * (1f - p)
}

internal fun glyphPulse(progress: Float, start: Float, peak: Float, end: Float): Float =
    glyphStage(progress, start, peak) * (1f - glyphStage(progress, peak, end))

internal const val GlyphSelectionMs = 340
internal const val GlyphReturnMs = 220
internal const val GlyphPressMs = 112
internal const val GlyphCommitMs = 155
internal const val GlyphSettleMs = 150
internal const val GlyphCancelMs = 95

/** Retarget a new press from the current optical pose, not a blank glyph. */
internal fun glyphReentryPhase(pressure: Float): Float =
    when {
        !pressure.isFinite() -> 0f
        pressure <= 1f -> pressure.coerceIn(0f, 1f)
        else -> .76f * glyphTouchBloom(pressure)
    }

/** Release settles from 1 to 1.6 without replaying the drawing in reverse. */
internal fun glyphTouchBloom(pressure: Float): Float =
    if (pressure <= 1f) glyphStage(pressure, 0f, .76f)
    else 1f - glyphStage(pressure, 1f, 1.6f)

internal fun actionStrokeFraction(touch: Float, selection: Float, enabled: Boolean): Float {
    if (!enabled) return 1f
    val touchInk = glyphPulse(touch, .015f, .28f, .91f)
    val selectedInk = glyphPulse(selection, .02f, .30f, .89f)
    return 1f - .52f * maxOf(touchInk, selectedInk)
}


/** A complete Tab silhouette accent is visible at both a short tap and
 * a keyboard-driven selection, and never moves the whole Tab button. */
internal fun dockGlyphEnergy(selection: Float, touch: Float, enabled: Boolean): Float {
    if (!enabled) return 0f
    return maxOf(glyphAccent(selection), glyphTouchBloom(touch)).coerceIn(0f, 1f)
}

/** Visual-only send sequence. While a glyph is in flight, newer launches
 * share its continuous optical motion. They never queue or replay sends. */
internal class SendGlyphCoalescer(initialSequence: Int) {
    private var observed = initialSequence

    fun begin(sequence: Int): Boolean {
        if (sequence == observed) return false
        observed = sequence
        return true
    }

    fun settle(latestSequence: Int) {
        observed = latestSequence
    }
}

/** One finite, confirmed send. The glyph folds, travels, then passes into
 * the pending/idle mark; a fast result cannot truncate that sequence. */
internal data class SendGlyphFrame(val fold: Float, val flight: Float, val fade: Float, val trail: Float)

internal fun sendGlyphFrame(progress: Float): SendGlyphFrame {
    val phase = progress.coerceIn(0f, 1f)
    return SendGlyphFrame(
        fold = glyphPulse(phase, 0f, .25f, .72f),
        flight = glyphStage(phase, .20f, .86f),
        fade = glyphStage(phase, .60f, .94f),
        trail = glyphPulse(phase, .24f, .53f, .92f),
    )
}

/** Cyclic with matching values and slopes at the loop boundary. */
internal fun activityDotWave(clock: Float, index: Int): Float {
    val angle = (clock - index * .19f) * (2.0 * kotlin.math.PI)
    val wave = (.5 + .5 * kotlin.math.cos(angle)).toFloat()
    return wave * wave * wave
}
