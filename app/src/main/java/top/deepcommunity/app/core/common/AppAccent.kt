package top.deepcommunity.app.core.common

/** Stable preference keys: adding or rearranging swatches must not change a saved choice. */
enum class AppAccent(
    val key: String,
    val title: String,
    private val day: Long,
    private val night: Long,
    private val dayEnd: Long = day,
    private val nightEnd: Long = night
) {
    INK("ink", "原色", 0xFF171717, 0xFFFAFAFA),
    OCEAN("ocean", "海蓝", 0xFF0A55AF, 0xFFA9CFFF),
    PINE("pine", "松绿", 0xFF006450, 0xFF7FE0BB),
    IRIS("iris", "藤紫", 0xFF663BB3, 0xFFCDBAFF),
    ROSE("rose", "蔷薇", 0xFFA12D61, 0xFFFFB2D0),
    AMBER("amber", "琥珀", 0xFF8E4510, 0xFFFFC384),
    SLATE("slate", "岩灰", 0xFF445767, 0xFFC4D6E5),
    LAGOON("lagoon", "湖青", 0xFF005D77, 0xFF86E2F4),
    OLIVE("olive", "苔绿", 0xFF46600F, 0xFFC6E690),
    CORAL("coral", "珊瑚", 0xFFA32B1D, 0xFFFFBBAF),
    COCOA("cocoa", "栗棕", 0xFF76462B, 0xFFEACAAD),
    INDIGO("indigo", "靛蓝", 0xFF3742B9, 0xFFB2C7FF),

    // The first color is also the solid glyph / text color. Keep both ends legible.
    TIDE("tide", "潮汐", 0xFF0049BB, 0xFF9CC7FF, 0xFF00614A, 0xFF79E5BA),
    TWILIGHT("twilight", "暮光", 0xFF293FB7, 0xFFA5D2FF, 0xFFA4216B, 0xFFFFAEDA),
    DAWN("dawn", "朝霞", 0xFFAC1646, 0xFFFFAEDB, 0xFF884209, 0xFFFFCC7E),
    AURORA("aurora", "极光", 0xFF005C60, 0xFF6EE5CD, 0xFF5B30B9, 0xFFCFB5FF),
    CITRUS("citrus", "青柚", 0xFF265703, 0xFF84E49D, 0xFF834609, 0xFFFFD16F),
    BERRY("berry", "莓果", 0xFF6A2290, 0xFFE2BAFF, 0xFFA22C26, 0xFFFFB6B1);

    val isGradient: Boolean get() = day != dayEnd || night != nightEnd
    fun argb(dark: Boolean): Long = if (dark) night else day
    fun endArgb(dark: Boolean): Long = if (dark) nightEnd else dayEnd

    companion object {
        fun fromKey(key: String?): AppAccent = entries.firstOrNull { it.key == key } ?: INK
    }
}
