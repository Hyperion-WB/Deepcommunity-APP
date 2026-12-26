package top.deepcommunity.app.ui.navigation

import org.junit.Assert.*
import org.junit.Test

class TabletPaneSceneTest {
    private fun mode(width: Float, scale: Float = 1f) =
        TabletWindowProfile(width, scale, heightDp = 365f, smallestWidthDp = 390f).presentationKey
    private val open = TabletPaneScene("account-generation", "entry-a", TabletPaneKind.Article, mode(850f), false, true)

    @Test fun rotationResizeAndScaledTextNeverImpersonateAToggle() {
        val narrow = open.copy(layoutMode = mode(779f), shown = false)
        assertNotEquals(mode(779f), mode(780f))
        assertEquals(mode(779f), mode(810f, 1.5f))
        assertEquals(mode(780f), mode(900f, 1.5f))
        assertEquals(TabletPaneMove.Settle, narrow.moveFrom(open))
        assertEquals(TabletPaneMove.Settle, open.moveFrom(narrow))
        assertEquals(TabletPaneMove.Settle, open.copy(layoutMode = "tablet-rail").moveFrom(narrow))
    }

    @Test fun rapidExplicitToggleReversesOnTheSameReaderOnly() {
        val closed = open.copy(shown = false)
        assertEquals(TabletPaneMove.Resize, closed.moveFrom(open))
        assertEquals(TabletPaneMove.Resize, open.moveFrom(closed))
        assertEquals(TabletPaneMove.Settle, closed.moveFrom(closed))
        assertEquals(TabletPaneMove.Settle, closed.copy(detail = "entry-b").moveFrom(open))
        assertEquals(TabletPaneMove.RevealIndex, open.copy(detail = "entry-b").moveFrom(closed))
        assertEquals(TabletPaneMove.Settle, open.copy(owner = "new-account").moveFrom(closed))
        assertEquals(TabletPaneMove.Settle, open.copy(primary = true).moveFrom(closed))
    }
}
