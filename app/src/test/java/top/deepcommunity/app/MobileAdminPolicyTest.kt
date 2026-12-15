package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.admin.MobileAdminScope
import top.deepcommunity.app.ui.admin.mobileAdminAllows
import top.deepcommunity.app.ui.admin.mobileAdminScope

class MobileAdminPolicyTest {
    @Test fun workbenchDoesNotPromoteSiteOrGroupRoles() {
        listOf(null, "", "member", "moderator", "auditor", "owner", "root", "admin ", "SUPER_ADMIN").forEach {
            assertNull(mobileAdminScope(it))
            assertFalse(mobileAdminAllows(mobileAdminScope(it), superOnly = false))
        }
    }

    @Test fun onlyServerSuperAdminScopeEnablesSiteMemberManagement() {
        assertEquals(MobileAdminScope.Admin, mobileAdminScope("admin"))
        assertTrue(mobileAdminAllows(mobileAdminScope("admin"), superOnly = false))
        assertFalse(mobileAdminAllows(mobileAdminScope("admin"), superOnly = true))
        assertEquals(MobileAdminScope.Super, mobileAdminScope("super_admin"))
        assertTrue(mobileAdminAllows(mobileAdminScope("super_admin"), superOnly = true))
    }
}
