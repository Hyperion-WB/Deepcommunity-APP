package top.deepcommunity.app.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DesktopIconPolicyTest {
    private val anchor = LocalDate.of(2026, 2, 1)

    @Test fun defaultsAreManualClassic() {
        assertEquals(DesktopIcon.CLASSIC, DesktopIconChoice().effective(anchor, null))
        assertEquals(DesktopIcon.CLASSIC, DesktopIcon.parse("incompatible-preference"))
    }

    @Test fun manualTakesEffectWhenAutomationIsOffEvenOnHoliday() {
        val choice = DesktopIconChoice(DesktopIcon.PIXEL)
        assertEquals(DesktopIcon.PIXEL, choice.effective(anchor, LunarIconDate(1, 1, false)))
    }

    @Test fun rotationIsDeterministicWeeklyAndWraps() {
        val choice = DesktopIconChoice(DesktopIcon.PIXEL, anchor)
        assertEquals(DesktopIcon.PIXEL, choice.effective(anchor.minusDays(4), null))
        assertEquals(DesktopIcon.PIXEL, choice.effective(anchor.plusDays(6), null))
        assertEquals(DesktopIcon.FELT, choice.effective(anchor.plusDays(7), null))
        assertEquals(DesktopIcon.PIXEL, choice.effective(anchor.plusWeeks(DesktopIcon.everyday.size.toLong()), null))
        assertTrue((0L..52L).none { choice.effective(anchor.plusWeeks(it), null).festive })
    }

    @Test fun holidayTemporarilyOverridesButDoesNotResetRotation() {
        val choice = DesktopIconChoice(DesktopIcon.PIXEL, anchor, true)
        assertEquals(DesktopIcon.SPRING, choice.effective(anchor.plusDays(16), LunarIconDate(1, 1, false)))
        assertEquals(DesktopIcon.GLASS, choice.effective(anchor.plusDays(23), LunarIconDate(1, 8, false)))
    }

    @Test fun leapMonthsDoNotRepeatHolidays() {
        assertEquals(DesktopIcon.LANTERN, festivalIcon(anchor, LunarIconDate(1, 15, false)))
        assertEquals(DesktopIcon.DRAGONBOAT, festivalIcon(anchor, LunarIconDate(5, 5, false)))
        assertEquals(DesktopIcon.MIDAUTUMN, festivalIcon(anchor, LunarIconDate(8, 15, false)))
        assertNull(festivalIcon(anchor, LunarIconDate(8, 15, true)))
    }

    @Test fun fixedHolidaysHaveExplicitStartAndEnd() {
        fun d(date: String) = festivalIcon(LocalDate.parse(date), null)
        assertEquals(DesktopIcon.NEWYEAR, d("2026-01-01"))
        assertEquals(DesktopIcon.NATIONAL, d("2026-10-03"))
        assertNull(d("2026-10-04"))
        assertEquals(DesktopIcon.HALLOWEEN, d("2026-10-31"))
        assertEquals(DesktopIcon.CHRISTMAS, d("2026-12-24"))
        assertNull(d("2026-12-26"))
    }

    @Test fun aliasesHaveUniqueStableNamesAndManualIncludesFestivals() {
        assertEquals(33, DesktopIcon.entries.size)
        assertEquals(33, DesktopIcon.entries.map { it.alias }.toSet().size)
        assertEquals(8, DesktopIcon.entries.count { it.festive })
        assertFalse(DesktopIcon.CLASSIC.festive)
        assertEquals(DesktopIcon.LANTERN, DesktopIconChoice(DesktopIcon.LANTERN).effective(anchor, null))
    }

    @Test fun newMaterialsRotateButAreNotSeasonal() {
        assertEquals(12, DesktopIcon.newMaterials.size)
        assertEquals(25, DesktopIcon.everyday.size)
        assertTrue(DesktopIcon.newMaterials.none { it.festive })
        val choice = DesktopIconChoice(DesktopIcon.NEON, anchor)
        assertEquals(DesktopIcon.ENAMEL, choice.effective(anchor.plusWeeks(1), null))
        assertEquals(DesktopIcon.TERRACOTTA, choice.effective(anchor.plusWeeks(12), null))
        assertEquals(DesktopIcon.CLASSIC, choice.effective(anchor.plusWeeks(13), null))
    }

    @Test fun launcherChangesEnableBeforeDisable() {
        val selected = DesktopIcon.PIXEL
        assertEquals(
            listOf(DesktopAliasChange(selected, true), DesktopAliasChange(DesktopIcon.CLASSIC, false)),
            launcherChanges(selected, setOf(DesktopIcon.CLASSIC)),
        )
        assertEquals(
            listOf(DesktopAliasChange(DesktopIcon.CLASSIC, false)),
            launcherChanges(selected, setOf(selected, DesktopIcon.CLASSIC)),
        )
        assertTrue(launcherChanges(selected, setOf(selected)).isEmpty())
    }
}
