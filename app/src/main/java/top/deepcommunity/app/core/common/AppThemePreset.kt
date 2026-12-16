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
        ThemeTones(0xFFECF3F8, 0xFFF8FCFF, 0xFFDCEAF2, 0xFFD7EAFA, 0xFFDDF0EB),
        ThemeTones(0xFF101922, 0xFF182633, 0xFF283C4C, 0xFF243B56, 0xFF1C3A3B)),
    MOSS("moss", "松间", "晨雾绿与松林深绿", AppAccent.PINE,
        ThemeTones(0xFFEEF4EF, 0xFFF9FCF8, 0xFFDFECE2, 0xFFD6E9E0, 0xFFEBF2D8),
        ThemeTones(0xFF111B17, 0xFF1A2922, 0xFF293C31, 0xFF214337, 0xFF364526)),
    LAVENDER("lavender", "暮紫", "浅藤紫与蓝调夜色", AppAccent.IRIS,
        ThemeTones(0xFFF4EFF8, 0xFFFBF9FE, 0xFFE9E0F0, 0xFFEADCF6, 0xFFE6E9FB),
        ThemeTones(0xFF1B1624, 0xFF261F34, 0xFF382C47, 0xFF3C2955, 0xFF283352)),
    OAT("oat", "燕麦", "纸页米与温暖栗棕", AppAccent.AMBER,
        ThemeTones(0xFFF7F1E7, 0xFFFFFBF4, 0xFFF0E3D1, 0xFFF8E7CC, 0xFFF4E3D5),
        ThemeTones(0xFF211913, 0xFF2C221B, 0xFF3D3025, 0xFF4A3321, 0xFF493A2E)),
    ROSEWOOD("rosewood", "玫瑰木", "灰粉与柔和木玫瑰", AppAccent.ROSE,
        ThemeTones(0xFFF7EFF0, 0xFFFFF9FA, 0xFFF0E0E4, 0xFFF4DDE5, 0xFFECE0EE),
        ThemeTones(0xFF22171D, 0xFF30222A, 0xFF42313B, 0xFF4D2C3A, 0xFF3B2B46));

    internal fun tones(dark: Boolean): ThemeTones = if (dark) night else day

    companion object {
        fun fromKey(value: String?): AppThemePreset = entries.firstOrNull { it.key == value } ?: CLASSIC
    }
}

data class ThemeTones(
    val background: Long,
    val surface: Long,
    val elevated: Long,
    val glow: Long,
    val ambient: Long = glow
)

internal fun effectiveAccent(preset: AppThemePreset, saved: AppAccent): AppAccent =
    if (preset == AppThemePreset.CLASSIC) saved else preset.accent

internal fun presetGalleryColumns(availableDp: Float, fontScale: Float): Int =
    if (availableDp >= 294f && fontScale <= 1.22f) 2 else 1
