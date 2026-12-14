package top.deepcommunity.app.core.common

/** Upper bound the sampled texture even on tablets and xxxhdpi screens. */
internal data class DockSample(val width: Int, val height: Int) {
    companion object {
        fun fit(width: Int, height: Int): DockSample {
            require(width > 0 && height > 0)
            val scale = minOf(0.4f, 360f / width, 72f / height)
            return DockSample(
                (width * scale).toInt().coerceIn(1, 360),
                (height * scale).toInt().coerceIn(1, 72)
            )
        }
    }
}

internal fun supportsBackdrop(sdk: Int, accelerated: Boolean, lowRam: Boolean, batterySaver: Boolean) =
    sdk >= 31 && accelerated && !lowRam && !batterySaver

/** Pagination can overlap when new content arrives between page requests. */
internal fun <T> mergeUnique(
    existing: List<T>,
    page: List<T>,
    key: (T) -> String
): List<T> {
    val ids = existing.mapTo(HashSet(existing.size + page.size), key)
    return existing + page.filter { ids.add(key(it)) }
}

internal fun messageIndex(index: Int, hasHistory: Boolean): Int =
    index + if (hasHistory) 1 else 0

internal fun networkFraction(value: Float?): Float? =
    value?.takeIf { it.isFinite() && it >= 0f }?.coerceAtMost(1f)

/** A single, elastic sweep across the rail. Both ends disappear before repeat,
 * so the moving glint never teleports and does not imply measured progress. */
internal fun waitingSweep(progress: Float): ClosedFloatingPointRange<Float> {
    val phase = progress.coerceIn(0f, 1f)
    val front = (phase * 1.27f).coerceIn(0f, 1f)
    val tailPhase = ((phase - .15f) / .85f).coerceIn(0f, 1f)
    val back = (tailPhase * tailPhase * (3f - 2f * tailPhase)).coerceAtMost(front)
    return back..front
}

/** Only the optical detail fades. Even a black/white image can't replace the shell. */
internal fun dockTextureAlpha(progress: Float): Float = progress.coerceIn(0f, 1f) * 0.63f
