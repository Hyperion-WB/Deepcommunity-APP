package top.deepcommunity.app.core.common

internal enum class ThemePresetFamily(val title: String) {
    CLEAR("清透"), SEASONAL("四季"), FESTIVE("节日"), CLASSIC("经典")
}

/** Presets are complete surface palettes, not aliases for the legacy swatches. */
enum class AppThemePreset(
    val key: String,
    val title: String,
    val subtitle: String,
    val accent: AppAccent,
    private val day: ThemeTones,
    private val night: ThemeTones,
    internal val family: ThemePresetFamily = ThemePresetFamily.CLASSIC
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
        ThemeTones(0xFF22171D, 0xFF30222A, 0xFF42313B, 0xFF4D2C3A, 0xFF3B2B46)),

    SPROUT("sprout", "酸柠", "雾白底与明亮黄绿", AppAccent.OLIVE,
        ThemeTones(0xFFF8F9F5, 0xFFFFFFFD, 0xFFEDEFE8, 0xFFF5F8E9, 0xFFFDFEF5, 0xFFB4D400),
        ThemeTones(0xFF141710, 0xFF1B1F16, 0xFF2A3022, 0xFF303B1E, 0xFF272D21, 0xFFB7D44C),
        ThemePresetFamily.CLEAR),
    POMELO("pomelo", "青柚", "米白底与偏黄柚绿", AppAccent.OLIVE,
        ThemeTones(0xFFFAF9F0, 0xFFFFFFF8, 0xFFF0F0E2, 0xFFF5F3D9, 0xFFFAFAEE, 0xFFD7D950),
        ThemeTones(0xFF191A10, 0xFF202218, 0xFF2D3021, 0xFF373A21, 0xFF303326, 0xFFD5D675),
        ThemePresetFamily.CLEAR),
    TENDER("tender", "嫩芽", "瓷白底与偏绿新叶色", AppAccent.PINE,
        ThemeTones(0xFFF4F8F0, 0xFFFDFFF8, 0xFFEBF2E5, 0xFFEDF6E3, 0xFFF8FCF1, 0xFFA6DC62),
        ThemeTones(0xFF131B11, 0xFF1B2418, 0xFF293522, 0xFF2B3E22, 0xFF263424, 0xFF9BD374),
        ThemePresetFamily.CLEAR),
    DEW("dew", "薄荷露", "清瓷白与薄荷绿", AppAccent.PINE,
        ThemeTones(0xFFF5F9F7, 0xFFFCFFFD, 0xFFE8EFEA, 0xFFF0FAF4, 0xFFF8FEFB, 0xFF8FE3BB),
        ThemeTones(0xFF101915, 0xFF18221C, 0xFF24312A, 0xFF253D33, 0xFF202D25, 0xFF7AD2AD),
        ThemePresetFamily.CLEAR),
    PEARL("pearl", "月贝", "珍珠白与清冷银蓝", AppAccent.SLATE,
        ThemeTones(0xFFF6F8FA, 0xFFFEFEFF, 0xFFE9EEF3, 0xFFF1F6FC, 0xFFF9FBFF, 0xFFB8D6F2),
        ThemeTones(0xFF141820, 0xFF1A2029, 0xFF282F3A, 0xFF2D3B4B, 0xFF252D3A, 0xFFA4C4E8),
        ThemePresetFamily.CLEAR),
    SPRING_BLOOM("spring-bloom", "春 · 樱信", "花瓣粉与绛红墨色", AppAccent.ROSE,
        ThemeTones(0xFFFAF3F6, 0xFFFFFAFD, 0xFFF1E6EB, 0xFFF9E9F0, 0xFFF6F0FB, 0xFFF5BCD2),
        ThemeTones(0xFF24191F, 0xFF2D2027, 0xFF3D2B34, 0xFF49303D, 0xFF34293E, 0xFFEFAAC7),
        ThemePresetFamily.SEASONAL),
    SUMMER_RAIN("summer-rain", "夏 · 骤雨", "水雾青与湖蓝", AppAccent.LAGOON,
        ThemeTones(0xFFEFF7F8, 0xFFF8FDFE, 0xFFE1EEF0, 0xFFE0F1F6, 0xFFE5F7F2, 0xFF98DDED),
        ThemeTones(0xFF0F1B20, 0xFF18262B, 0xFF25353B, 0xFF21414D, 0xFF203835, 0xFF82CADC),
        ThemePresetFamily.SEASONAL),
    AUTUMN_MAPLE("autumn-maple", "秋 · 枫笺", "麦芽纸与熟柿橙", AppAccent.AMBER,
        ThemeTones(0xFFFBF4E9, 0xFFFFFCF6, 0xFFF2E8D9, 0xFFFBECD6, 0xFFF9EEE7, 0xFFF6B37C),
        ThemeTones(0xFF221912, 0xFF2B2119, 0xFF3A2E23, 0xFF483322, 0xFF41302E, 0xFFEAA879),
        ThemePresetFamily.SEASONAL),
    WINTER_SNOW("winter-snow", "冬 · 初雪", "雪白纸与蓝紫光", AppAccent.IRIS,
        ThemeTones(0xFFF3F4FA, 0xFFFDFDFF, 0xFFE9EAF3, 0xFFEDEDF8, 0xFFEDF3FC, 0xFFD5C7FF),
        ThemeTones(0xFF181925, 0xFF202232, 0xFF303249, 0xFF383454, 0xFF283749, 0xFFC5B6F6),
        ThemePresetFamily.SEASONAL),
    LANTERN("lantern-festival", "春节 · 灯火", "暖白窗纸与灯笼红", AppAccent.CORAL,
        ThemeTones(0xFFFAF3EF, 0xFFFFFBF7, 0xFFF4E7E2, 0xFFFBEAE2, 0xFFF9F0E9, 0xFFF5A78F),
        ThemeTones(0xFF241B18, 0xFF2D211D, 0xFF3E2B27, 0xFF492D26, 0xFF3D2D27, 0xFFEF9C88),
        ThemePresetFamily.FESTIVE),
    MOONCAKE("mid-autumn", "中秋 · 月满", "桂花米白与月饼浅金", AppAccent.AMBER,
        ThemeTones(0xFFFBF7EA, 0xFFFFFDF5, 0xFFF0EAD8, 0xFFFBF1D6, 0xFFF8F1E1, 0xFFEFCB79),
        ThemeTones(0xFF211B10, 0xFF2A2317, 0xFF382E1E, 0xFF44371F, 0xFF392F20, 0xFFE2C479),
        ThemePresetFamily.FESTIVE),
    WINTER_PINE("christmas-pine", "圣诞 · 雪松", "雪色底与淡绿松枝", AppAccent.PINE,
        ThemeTones(0xFFF4F8F6, 0xFFFCFFFC, 0xFFE7F0E9, 0xFFE8F4EA, 0xFFEEF7F3, 0xFFB0D8A8),
        ThemeTones(0xFF14201A, 0xFF1C2821, 0xFF26382C, 0xFF2B3F31, 0xFF26372A, 0xFF9AD0A5),
        ThemePresetFamily.FESTIVE);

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
    val ambient: Long = glow,
    /** Expressive solid fill; never reused as heading, text or icon ink. */
    val outgoingBubble: Long? = null
)

internal const val PresetOutgoingInk = 0xFF171A12L

internal fun themePresets(family: ThemePresetFamily): List<AppThemePreset> =
    AppThemePreset.entries.filter { it.family == family }

internal fun effectiveAccent(preset: AppThemePreset, saved: AppAccent): AppAccent =
    if (preset == AppThemePreset.CLASSIC) saved else preset.accent

internal fun presetGalleryColumns(availableDp: Float, fontScale: Float): Int =
    if (availableDp >= 294f && fontScale <= 1.22f) 2 else 1
