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
    TIDE("tide", "潮汐", 0xFF294889, 0xFFA9C8FF, 0xFF0B6257, 0xFF8DE1C0),
    TWILIGHT("twilight", "暮光", 0xFF3D4895, 0xFFB4C5FF, 0xFF863958, 0xFFF2B1D3),
    DAWN("dawn", "朝霞", 0xFF943957, 0xFFF3ABD0, 0xFF8A4D20, 0xFFFFC78F),
    AURORA("aurora", "极光", 0xFF146064, 0xFF84DCC8, 0xFF5A4686, 0xFFCCBBFA),
    CITRUS("citrus", "青柚", 0xFF3E5E24, 0xFFB5D990, 0xFF7D5129, 0xFFEDC286),
    BERRY("berry", "莓果", 0xFF713788, 0xFFDDB6F4, 0xFF8C3D43, 0xFFF5AEA9);

    val isGradient: Boolean get() = day != dayEnd || night != nightEnd
    fun argb(dark: Boolean): Long = if (dark) night else day
    fun endArgb(dark: Boolean): Long = if (dark) nightEnd else dayEnd

    companion object {
        fun fromKey(key: String?): AppAccent = entries.firstOrNull { it.key == key } ?: INK
    }
}
