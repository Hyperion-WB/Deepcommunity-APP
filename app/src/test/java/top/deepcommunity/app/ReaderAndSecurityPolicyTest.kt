package top.deepcommunity.app

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.profile.validNewPassword
import top.deepcommunity.app.ui.profile.mayBindSecurityEmail
import top.deepcommunity.app.ui.profile.canSelfDeactivate
import top.deepcommunity.app.ui.profile.mayDeactivateSecurityAccount
import top.deepcommunity.app.ui.toolbox.ReaderCatalogRequest
import top.deepcommunity.app.ui.toolbox.readerCatalogPageCount

class ReaderAndSecurityPolicyTest {
    @Test fun catalogUsesCurrentChapterOnlyUntilTheReaderExplicitlySearchesOrPages() {
        val start = ReaderCatalogRequest()
        assertTrue(start.around)
        assertFalse(start.browse(3).around)
        assertFalse(start.search("第 52 章", false).around)
        assertFalse(start.search("", true).around)
        assertTrue(start.search("第 52 章", true).locate().around)
        assertEquals(3, readerCatalogPageCount(81))
    }

    @Test fun emailProofCannotBeReusedForAnEditedAddress() {
        assertTrue(mayBindSecurityEmail("a@example.com", "012345", "a@example.com"))
        assertFalse(mayBindSecurityEmail("b@example.com", "012345", "a@example.com"))
        assertFalse(mayBindSecurityEmail("a@example.com", "１２３４５６", "a@example.com"))
        assertFalse(mayBindSecurityEmail("a@example.com", "012345", null))
    }

    @Test fun passwordAndAccountConfirmationMatchServerConstraints() {
        assertTrue(validNewPassword("Atlas99!"))
        assertFalse(validNewPassword("Atlas 99!"))
        assertFalse(validNewPassword("12345678"))
        assertFalse(validNewPassword("AtlasABC!"))
        assertTrue(mayDeactivateSecurityAccount(" Alice ", "alice", true))
        assertFalse(mayDeactivateSecurityAccount("not-alice", "alice", true))
        assertFalse(canSelfDeactivate("super_admin"))
        assertTrue(canSelfDeactivate("user"))
    }
}
