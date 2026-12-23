package top.deepcommunity.app.ui.post

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostManagementPolicyTest {
    @Test fun authorsManageOwnPosts() {
        assertTrue(mayManageArticle("alice", "user", "alice"))
    }

    @Test fun onlySuperAdminGetsCrossAuthorControls() {
        assertFalse(mayManageArticle("alice", "user", "bob"))
        assertFalse(mayManageArticle("alice", "admin", "bob"))
        assertTrue(mayManageArticle("alice", "super_admin", "bob"))
    }

    @Test fun absentIdentityCannotManageEvenWithRole() {
        assertFalse(mayManageArticle(null, "super_admin", null))
        assertFalse(mayManageArticle(" ", "super_admin", "bob"))
    }
}
