package top.deepcommunity.app.launcher

import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal enum class DesktopIcon(val title: String, val alias: String, val art: String?) {
    CLASSIC("经典", "IconClassic", null),
    PIXEL("像素", "IconPixel", "pixel"),
    FELT("手工毛毡", "IconFelt", "felt"),
    CLAY("软陶", "IconClay", "clay"),
    GLASS("液态玻璃", "IconGlass", "glass"),
    ACRYLIC("透明亚克力", "IconAcrylic", "acrylic"),
    WATERCOLOR("水彩", "IconWatercolor", "watercolor"),
    KRAFT("牛皮纸", "IconKraft", "kraft"),
    DOT("点阵", "IconDot", "dot"),
    CARTOON("复古动画", "IconCartoon", "cartoon"),
    TOY("软胶盲盒", "IconToy", "toy"),
    DEPTH("立体雕塑", "IconDepth", "depth"),
    NEON("霓虹", "IconNeon", "neon"),
    ENAMEL("珐琅", "IconEnamel", "enamel"),
    CHROME("镜面银", "IconChrome", "chrome"),
    OBSIDIAN("黑曜石", "IconObsidian", "obsidian"),
    JADE("青玉", "IconJade", "jade"),
    DENIM("牛仔布", "IconDenim", "denim"),
    ORIGAMI("折纸", "IconOrigami", "origami"),
    HOLOGRAM("全息镭射", "IconHologram", "hologram"),
    PORCELAIN("青花瓷", "IconPorcelain", "porcelain"),
    CARBON("碳纤维", "IconCarbon", "carbon"),
    AMBER("琥珀", "IconAmber", "amber"),
    BLUEPRINT("工程蓝图", "IconBlueprint", "blueprint"),
    TERRACOTTA("赤陶", "IconTerracotta", "terracotta"),
    NEWYEAR("元旦", "IconNewyear", "newyear"),
    SPRING("春节", "IconSpring", "spring"),
    LANTERN("元宵", "IconLantern", "lantern"),
    DRAGONBOAT("端午", "IconDragonboat", "dragonboat"),
    MIDAUTUMN("中秋", "IconMidautumn", "midautumn"),
    NATIONAL("国庆", "IconNational", "national"),
    HALLOWEEN("万圣节", "IconHalloween", "halloween"),
    CHRISTMAS("圣诞", "IconChristmas", "christmas");

    val festive: Boolean get() = ordinal >= NEWYEAR.ordinal

    companion object {
        fun parse(value: String?): DesktopIcon = entries.firstOrNull { it.name == value } ?: CLASSIC
        val everyday = entries.filterNot { it.festive }
        val newMaterials = entries.subList(ENAMEL.ordinal, TERRACOTTA.ordinal + 1)
    }
}

internal data class LunarIconDate(val month: Int, val day: Int, val leapMonth: Boolean)
internal data class DesktopIconChoice(
    val manual: DesktopIcon = DesktopIcon.CLASSIC,
    val rotationSince: LocalDate? = null,
    val holidays: Boolean = false,
) {
    // Holiday override > weekly rotation > selected icon. Disabling overrides restores the manual choice.
    fun effective(today: LocalDate, lunar: LunarIconDate?): DesktopIcon {
        if (holidays) festivalIcon(today, lunar)?.let { return it }
        val since = rotationSince ?: return manual
        val weeks = (ChronoUnit.DAYS.between(since, today).coerceAtLeast(0) / 7)
        val base = DesktopIcon.everyday.indexOf(manual).coerceAtLeast(0)
        return DesktopIcon.everyday[((weeks + base) % DesktopIcon.everyday.size).toInt()]
    }
}

internal fun festivalIcon(date: LocalDate, lunar: LunarIconDate?): DesktopIcon? {
    if (lunar != null && !lunar.leapMonth) {
        when (lunar.month) {
            1 -> {
                if (lunar.day in 1..7) return DesktopIcon.SPRING
                if (lunar.day == 15) return DesktopIcon.LANTERN
            }
            5 -> if (lunar.day == 5) return DesktopIcon.DRAGONBOAT
            8 -> if (lunar.day == 15) return DesktopIcon.MIDAUTUMN
        }
    }
    return when (date.monthValue) {
        1 -> if (date.dayOfMonth == 1) DesktopIcon.NEWYEAR else null
        10 -> when (date.dayOfMonth) {
            in 1..3 -> DesktopIcon.NATIONAL
            31 -> DesktopIcon.HALLOWEEN
            else -> null
        }
        12 -> if (date.dayOfMonth in 24..25) DesktopIcon.CHRISTMAS else null
        else -> null
    }
}


internal data class DesktopAliasChange(val icon: DesktopIcon, val enabled: Boolean)

/** Order is important on Android 8–12: enabling the new alias must precede any disables. */
internal fun launcherChanges(selected: DesktopIcon, currentlyEnabled: Set<DesktopIcon>): List<DesktopAliasChange> =
    buildList {
        if (selected !in currentlyEnabled) add(DesktopAliasChange(selected, true))
        currentlyEnabled.filterNot { it == selected }.forEach { add(DesktopAliasChange(it, false)) }
    }
