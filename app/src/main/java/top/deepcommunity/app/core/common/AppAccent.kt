package top.deepcommunity.app.core.common

/** Stable preference keys: adding or rearranging swatches must not change a saved choice. */
enum class AppAccent(
    val key: String,
    val title: String,
    private val day: Long,
    private val night: Long
) {
    INK("ink", "原色", 0xFF171717, 0xFFFAFAFA),
    OCEAN("ocean", "海蓝", 0xFF0A55AF, 0xFFA9CFFF),
    PINE("pine", "松绿", 0xFF006450, 0xFF7FE0BB),
    IRIS("iris", "藤紫", 0xFF663BB3, 0xFFCDBAFF),
    ROSE("rose", "蔷薇", 0xFFA12D61, 0xFFFFB2D0),
    AMBER("amber", "琥珀", 0xFF8E4510, 0xFFFFC384);

    fun argb(dark: Boolean): Long = if (dark) night else day

    companion object {
        fun fromKey(key: String?): AppAccent = entries.firstOrNull { it.key == key } ?: INK
    }
}
