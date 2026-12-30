package top.deepcommunity.app.core.common

/** Upper bound the sampled texture even on tablets and xxxhdpi screens. */
internal data class DockSample(val width: Int, val height: Int) {
    companion object {
        fun fit(width: Int, height: Int, detailed: Boolean = false): DockSample {
            require(width > 0 && height > 0)
            // AGSL keeps a bounded but sharper shoulder sample. Size is fixed by renderer,
            // never the current theme, so a day/night switch cannot resize its texture.
            val maxWidth = if (detailed) 480 else 360
            val maxHeight = if (detailed) 96 else 72
            // A round tool or collapsed navigation ball has little area, so retain
            // more pixels for its visible bevel without raising the frame budget.
            val compact = maxOf(width, height) <= 240 && maxOf(width, height) <= minOf(width, height) * 1.55f
            val density = when {
                detailed && compact -> .80f
                detailed -> .60f
                else -> .4f
            }
            val scale = minOf(density, maxWidth.toFloat() / width, maxHeight.toFloat() / height)
            return DockSample(
                (width * scale).toInt().coerceIn(1, maxWidth),
                (height * scale).toInt().coerceIn(1, maxHeight)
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

/**
 * One optical blend per renderer. No scroll/route/animation progress input:
 * only selected glyphs and the dock geometry animate, never the material mix.
 */
internal fun dockSceneOpacity(sdk: Int, dark: Boolean = true): Float = when {
    sdk >= 33 -> if (dark) .69f else .83f
    sdk >= 31 -> if (dark) .30f else .37f
    else -> 0f
}
