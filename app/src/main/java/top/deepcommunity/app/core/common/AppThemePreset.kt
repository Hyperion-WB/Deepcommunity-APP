package top.deepcommunity.app.core.common

/** Presets are complete surface palettes, not aliases for the legacy swatches. */
enum class AppThemePreset(
    val key: String,
    val title: String,
    val subtitle: String,
    val accent: AppAccent,
    private val day: ThemeTones,
    private val night: ThemeTones
) {
    CLASSIC("classic", "原色", "素净白与墨黑", AppAccent.INK,
        ThemeTones(0xFFF3F3F3, 0xFFFFFFFF, 0xFFE7E7E7, 0xFFFFFFFF),
        ThemeTones(0xFF0D0D0D, 0xFF1B1B1B, 0xFF2B2B2B, 0xFF242424)),
    TIDEPOOL("tidepool", "雾海", "海雾蓝与深海墨色", AppAccent.OCEAN,
        ThemeTones(0xFFEFF5FA, 0xFFF9FCFF, 0xFFE0ECF6, 0xFFE3F1FF),
        ThemeTones(0xFF101A26, 0xFF192637, 0xFF26384A, 0xFF22394F)),
    MOSS("moss", "松间", "晨雾绿与松林深绿", AppAccent.PINE,
        ThemeTones(0xFFF0F6EF, 0xFFFAFCF8, 0xFFE0EDDF, 0xFFE2F2DC),
        ThemeTones(0xFF101D19, 0xFF192A23, 0xFF263A30, 0xFF224135)),
    LAVENDER("lavender", "暮紫", "浅藤紫与蓝调夜色", AppAccent.IRIS,
        ThemeTones(0xFFF7F1FA, 0xFFFCF9FF, 0xFFEEE2F4, 0xFFF0E4FA),
        ThemeTones(0xFF1C1727, 0xFF272034, 0xFF382D46, 0xFF36274F)),
    OAT("oat", "燕麦", "纸页米与温暖栗棕", AppAccent.AMBER,
        ThemeTones(0xFFF8F2E8, 0xFFFFFAF2, 0xFFF0E3CF, 0xFFFFEFD7),
        ThemeTones(0xFF211A14, 0xFF2C231A, 0xFF3C3025, 0xFF463324)),
    ROSEWOOD("rosewood", "玫瑰木", "灰粉与柔和木玫瑰", AppAccent.ROSE,
        ThemeTones(0xFFF9F0F2, 0xFFFFF8FA, 0xFFF3E1E6, 0xFFF9E2E9),
        ThemeTones(0xFF24181E, 0xFF302029, 0xFF422D36, 0xFF462932));

    internal fun tones(dark: Boolean): ThemeTones = if (dark) night else day

    companion object {
        fun fromKey(value: String?): AppThemePreset = entries.firstOrNull { it.key == value } ?: CLASSIC
    }
}

data class ThemeTones(val background: Long, val surface: Long, val elevated: Long, val glow: Long)

internal fun effectiveAccent(preset: AppThemePreset, saved: AppAccent): AppAccent =
    if (preset == AppThemePreset.CLASSIC) saved else preset.accent

internal fun presetGalleryColumns(availableDp: Float, fontScale: Float): Int =
    if (availableDp >= 294f && fontScale <= 1.22f) 2 else 1
