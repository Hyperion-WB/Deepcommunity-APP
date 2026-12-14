package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.toolbox.NovelAnchor
import top.deepcommunity.app.ui.toolbox.NovelCheckpoint
import top.deepcommunity.app.ui.toolbox.NovelPaper
import top.deepcommunity.app.ui.toolbox.NovelReaderPolicy
import top.deepcommunity.app.ui.toolbox.NovelReaderPreferences

class NovelReaderPolicyTest {
    private val policy = NovelReaderPolicy

    @Test fun screenAwakeRequiresOptInReadyChapterAndActiveReader() {
        assertFalse(NovelReaderPreferences().keepAwake)
        assertTrue(NovelReaderPreferences(keepAwake = true).normalized().keepAwake)
        for (optedIn in listOf(false, true)) for (ready in listOf(false, true)) for (resumed in listOf(false, true)) {
            assertEquals(optedIn && ready && resumed, NovelReaderPolicy.keepScreenOn(optedIn, ready, resumed))
        }
    }

    @Test fun clampsSettingsAndLendsTheSameOptionsToFixedAndNewChapters() {
        assertEquals(NovelReaderPreferences(16, 0, NovelPaper.Night),
            NovelReaderPreferences(-900, -2, NovelPaper.Night).normalized())
        assertEquals(NovelReaderPreferences(32, 3, NovelPaper.Paper),
            NovelReaderPreferences(500, 20, NovelPaper.Paper).normalized())
        assertTrue(NovelReaderPreferences(spacing = 0).lineMultiplier < NovelReaderPreferences(spacing = 3).lineMultiplier)
    }

    @Test fun relativeOffsetSurvivesFontAndDensityChanges() {
        assertEquals(300, policy.fraction(90, 300))
        assertEquals(144, policy.offset(300, 480))
        assertEquals(0, policy.fraction(16, 0))
        assertEquals(999, policy.fraction(Int.MAX_VALUE, 1))
        assertEquals(0, policy.offset(-50, 500))
    }

    @Test fun findsTheNearestMatchingParagraphAfterAnEdit() {
        val old = NovelAnchor(2, 321, policy.signature("目标段落"))
        val newOrder = listOf("标题", "序言", "新增", "目标段落", "下一段").map(policy::signature)
        assertEquals(3, policy.restoreIndex(old, newOrder))
        assertEquals(4, policy.restoreIndex(old.copy(index = 169, signature = "deadbeef"), newOrder))
        assertEquals(0, policy.restoreIndex(old, emptyList()))
    }

    @Test fun identicalFingerprintBegsNoScrollWhenContentIsStable() {
        val order = listOf("章标题", "晚风吹来", "骤雨刚停").map(policy::signature)
        val original = NovelAnchor(1, 450, order[1])
        assertEquals(1, policy.restoreIndex(original, order))
        assertEquals(policy.signature("  晚风   吹来  "), policy.signature("晚风\n吹来"))
        assertNotEquals(policy.signature("晚风😀"), policy.signature("晚风🌙"))
    }

    @Test fun neverSharesCheckpointKeysAcrossAccountsOrGuest() {
        assertNotEquals(policy.slotKey("accountA", "novel1"), policy.slotKey("accountB", "novel1"))
        assertNotEquals(policy.slotKey("accountA", "novel1"), policy.slotKey("accountA", "novel2"))
        assertNull(policy.slotKey(null, "novel1"))
        assertNull(policy.slotKey("accountA:accountB", "novel1"))
    }

    @Test fun validCheckpointRoundTripsWithoutTextAndInvalidStorageFallsBack() {
        val saved = NovelCheckpoint("c-12", NovelAnchor(30, 425, "deadbeef"))
        assertEquals(saved, policy.decode(policy.encode(saved)))
        assertNull(policy.decode("bad chapter|12|40|deadbeef"))
        assertNull(policy.decode("chapter|-1|100|deadbeef"))
        assertNull(policy.decode("chapter|1|1000|deadbeef"))
        assertNull(policy.decode("c|1|32|这并不是一个指纹"))
        assertNull(policy.encode(saved.copy(anchor = saved.anchor.copy(index = -1))))
    }
}
