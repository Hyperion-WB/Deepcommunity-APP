package top.deepcommunity.app.core.common

internal enum class ThemePresetFamily(val title: String) {
    CLEAR("清透"), SEASONAL("四季"), FESTIVE("节日"), CLASSIC("经典")
}

/** Stable accent profiles. Reading surfaces belong to light/night mode, not the accent. */
enum class AppThemePreset(
    val key: String,
    val title: String,
    val subtitle: String,
    val accent: AppAccent,
    private val daylightGlow: Long?,
    private val nightGlow: Long?,
    internal val family: ThemePresetFamily = ThemePresetFamily.CLASSIC
) {
    CLASSIC("classic", "原色", "素净白与墨黑", AppAccent.INK,
        null, null),
    TIDEPOOL("tidepool", "雾海", "海蓝按键与水光", AppAccent.OCEAN,
        0xFF75B8FA, 0xFF91C3FF),
    MOSS("moss", "松间", "松绿按键与叶影", AppAccent.PINE,
        0xFF49C898, 0xFF83DBAF),
    LAVENDER("lavender", "暮紫", "浅藤紫的按键光感", AppAccent.IRIS,
        0xFFB99BEA, 0xFFC6ADFC),
    OAT("oat", "燕麦", "温暖琥珀点缀", AppAccent.AMBER,
        0xFFF7B879, 0xFFF1C38C),
    ROSEWOOD("rosewood", "玫瑰木", "柔和木玫瑰点缀", AppAccent.ROSE,
        0xFFF198BF, 0xFFF4ADD0),

    SPROUT("sprout", "酸柠", "明亮黄绿按键光感", AppAccent.OLIVE,
        0xFFB4D400, 0xFFB7D44C,
        ThemePresetFamily.CLEAR),
    POMELO("pomelo", "青柚", "偏黄柚绿按键光感", AppAccent.OLIVE,
        0xFFD7D950, 0xFFD5D675,
        ThemePresetFamily.CLEAR),
    TENDER("tender", "嫩芽", "偏绿新叶按键光感", AppAccent.PINE,
        0xFFA6DC62, 0xFF9BD374,
        ThemePresetFamily.CLEAR),
    DEW("dew", "薄荷露", "薄荷绿按键光感", AppAccent.PINE,
        0xFF8FE3BB, 0xFF7AD2AD,
        ThemePresetFamily.CLEAR),
    PEARL("pearl", "月贝", "清冷银蓝按键光感", AppAccent.SLATE,
        0xFFB8D6F2, 0xFFA4C4E8,
        ThemePresetFamily.CLEAR),
    SPRING_BLOOM("spring-bloom", "春 · 樱信", "花瓣粉色按键光感", AppAccent.ROSE,
        0xFFF5BCD2, 0xFFEFAAC7,
        ThemePresetFamily.SEASONAL),
    SUMMER_RAIN("summer-rain", "夏 · 骤雨", "湖蓝按键与水光", AppAccent.LAGOON,
        0xFF98DDED, 0xFF82CADC,
        ThemePresetFamily.SEASONAL),
    AUTUMN_MAPLE("autumn-maple", "秋 · 枫笺", "熟柿橙的按键光感", AppAccent.AMBER,
        0xFFF6B37C, 0xFFEAA879,
        ThemePresetFamily.SEASONAL),
    WINTER_SNOW("winter-snow", "冬 · 初雪", "蓝紫色的按键光感", AppAccent.IRIS,
        0xFFD5C7FF, 0xFFC5B6F6,
        ThemePresetFamily.SEASONAL),
    LANTERN("lantern-festival", "春节 · 灯火", "灯笼红色按键光感", AppAccent.CORAL,
        0xFFF5A78F, 0xFFEF9C88,
        ThemePresetFamily.FESTIVE),
    MOONCAKE("mid-autumn", "中秋 · 月满", "桂月浅金按键光感", AppAccent.AMBER,
        0xFFEFCB79, 0xFFE2C479,
        ThemePresetFamily.FESTIVE),
    WINTER_PINE("christmas-pine", "圣诞 · 雪松", "雪松淡绿按键光感", AppAccent.PINE,
        0xFFB0D8A8, 0xFF9AD0A5,
        ThemePresetFamily.FESTIVE);

    internal fun tones(dark: Boolean): ThemeTones = if (dark) NeutralNight else NeutralDay

    internal fun interactionGlow(dark: Boolean, resolvedAccent: AppAccent): Long? =
        (if (dark) nightGlow else daylightGlow)
            ?: resolvedAccent.takeUnless { it == AppAccent.INK }?.argb(dark = true)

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

private val NeutralDay = ThemeTones(0xFFF6F6F6, 0xFFFFFFFF, 0xFFECECEC, 0xFFFDFDFD, 0xFFF5F5F5)
private val NeutralNight = ThemeTones(0xFF070707, 0xFF111111, 0xFF232323, 0xFF171717, 0xFF0D0D0D)
internal const val PresetGlowInk = 0xFF171717L

internal fun themePresets(family: ThemePresetFamily): List<AppThemePreset> =
    AppThemePreset.entries.filter { it.family == family }

internal fun effectiveAccent(preset: AppThemePreset, saved: AppAccent): AppAccent =
    if (preset == AppThemePreset.CLASSIC) saved else preset.accent

internal fun presetGalleryColumns(availableDp: Float, fontScale: Float): Int =
    if (availableDp >= 294f && fontScale <= 1.22f) 2 else 1
