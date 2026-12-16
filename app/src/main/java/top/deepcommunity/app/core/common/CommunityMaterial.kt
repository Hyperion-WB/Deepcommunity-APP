package top.deepcommunity.app.core.common

import kotlin.math.roundToInt

/** Actual canvas and sample-card stops, independent of the compositing backend. */
internal data class CommunityMaterial(
    val base: Long,
    val keyLight: Long,
    val reflectedLight: Long,
    val floor: Long,
    val face: Long,
    val elevated: Long
)

internal fun communityMaterial(preset: AppThemePreset, dark: Boolean): CommunityMaterial {
    val tones = preset.tones(dark)
    val neutral = preset == AppThemePreset.CLASSIC
    val key = if (neutral && dark) 0xFF242424 else tones.glow
    val bounce = if (neutral && dark) 0xFF1B1B1B else tones.ambient
    return CommunityMaterial(
        base = tones.background,
        keyLight = key,
        reflectedLight = bounce,
        floor = mixMaterialTones(tones.background, bounce, if (dark) .16f else .26f),
        face = tones.surface,
        elevated = tones.elevated
    )
}

/** Theme tones are opaque sRGB; do not interpolate or change preference IDs. */
internal fun mixMaterialTones(from: Long, to: Long, lobe: Float): Long =
    listOf(16, 8, 0).fold(0xFF000000L) { result, shift ->
        val a = (from shr shift) and 255L
        val b = (to shr shift) and 255L
        result or ((a + (b - a) * lobe.coerceIn(0f, 1f)).roundToInt().toLong() shl shift)
    }
