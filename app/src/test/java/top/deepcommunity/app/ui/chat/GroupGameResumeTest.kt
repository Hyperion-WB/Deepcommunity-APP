package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupGameResumeTest {
    private val point = GroupGameResumePoint(GroupGameResumeKind.DrawGuess, "board-id", "round-1", "猜测草稿")

    @Test fun continuationIsScopedToSameAccountAndGroup() {
        val saved = scopedGroupGameResume("viewer", "group", point)!!
        assertTrue(saved.belongsTo("viewer", "group", true))
        assertFalse(saved.belongsTo("viewer", "other-group", true))
        assertFalse(saved.belongsTo("other-viewer", "group", true))
        assertFalse(saved.belongsTo("viewer", "group", false))
        assertFalse(saved.belongsTo(null, "group", true))
        assertNull(scopedGroupGameResume(null, "group", point))
    }

    @Test fun draftCanOnlyRestoreWithinTheSameWritableRound() {
        assertEquals("猜测草稿", point.safeDraft("round-1", true))
        assertEquals("", point.safeDraft("round-2", true))
        assertEquals("", point.safeDraft("round-1", false))
        assertEquals("", point.copy(roundKey = "2:speaking:turn").safeDraft("2:tie_speaking:turn", true))
    }

    @Test fun overlongDraftIsOmittedAndIncompleteGameIsNotArchived() {
        val normal = "😀".repeat(64)
        assertEquals(normal, scopedGroupGameResume("a", "r", point.copy(draft = normal))?.point?.draft)
        assertEquals("", scopedGroupGameResume("a", "r", point.copy(draft = "${normal}呀"))?.point?.draft)
        assertNull(scopedGroupGameResume("a", "r", point.copy(roundKey = "")))
        assertNull(scopedGroupGameResume("a", "r", point.copy(gameId = "")))
    }

    @Test fun missingWrongAndExpiredSessionsAreNotSilentlyOpenedAsOtherGames() {
        assertTrue(matchesResumeGame("game-a", "game-a"))
        assertFalse(matchesResumeGame("game-a", "game-b"))
        assertFalse(matchesResumeGame("game-a", null))
        assertTrue("speaking".isUndercoverResumablePhase())
        assertFalse("finished".isUndercoverResumablePhase())
        assertTrue(groupGameResumeDefinitelyUnavailable(404))
        assertTrue(groupGameResumeDefinitelyUnavailable(403))
        assertFalse(groupGameResumeDefinitelyUnavailable(503))
        assertFalse(groupGameResumeDefinitelyUnavailable(null))
    }
}
