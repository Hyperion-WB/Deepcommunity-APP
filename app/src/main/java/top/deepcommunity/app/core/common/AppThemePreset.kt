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
        ThemeTones(0xFFEDF4FA, 0xFFF9FCFF, 0xFFDDEBF5, 0xFFE2F1FF, 0xFFD9EEED),
        ThemeTones(0xFF101923, 0xFF192637, 0xFF293B4D, 0xFF253D58, 0xFF19383C)),
    MOSS("moss", "松间", "晨雾绿与松林深绿", AppAccent.PINE,
        ThemeTones(0xFFEEF5F1, 0xFFF9FCF8, 0xFFE1ECE3, 0xFFDDEEE5, 0xFFECF3DC),
        ThemeTones(0xFF111C19, 0xFF1A2924, 0xFF273A30, 0xFF234439, 0xFF334525)),
    LAVENDER("lavender", "暮紫", "浅藤紫与蓝调夜色", AppAccent.IRIS,
        ThemeTones(0xFFF5F0F9, 0xFFFBFAFF, 0xFFEAE3F3, 0xFFF0E1FA, 0xFFE5E8FF),
        ThemeTones(0xFF1B1726, 0xFF252037, 0xFF352C47, 0xFF372855, 0xFF2A3557)),
    OAT("oat", "燕麦", "纸页米与温暖栗棕", AppAccent.AMBER,
        ThemeTones(0xFFF8F2E8, 0xFFFFFBF4, 0xFFEFE3D3, 0xFFFBEAD2, 0xFFF7E4CF),
        ThemeTones(0xFF201913, 0xFF2B221A, 0xFF3A3024, 0xFF483422, 0xFF48392D)),
    ROSEWOOD("rosewood", "玫瑰木", "灰粉与柔和木玫瑰", AppAccent.ROSE,
        ThemeTones(0xFFF8EFF2, 0xFFFFF8FA, 0xFFF1DFE7, 0xFFF7E1EA, 0xFFEEDCF0),
        ThemeTones(0xFF23181E, 0xFF30222B, 0xFF42313C, 0xFF4A2A3A, 0xFF392946));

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
