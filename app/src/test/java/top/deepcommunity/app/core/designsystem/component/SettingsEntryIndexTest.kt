package top.deepcommunity.app.core.designsystem.component

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.admin.MobileAdminScope
import top.deepcommunity.app.ui.navigation.Screen

class SettingsEntryIndexTest {
    @Test fun recentNativeFeaturesMatchChineseAliasesAndUseRealRoutes() {
        assertEquals(SettingsEntryTarget.Route(Screen.TravelOffice.route), searchNativeSettings("明信片", null).first().target)
        assertEquals(SettingsEntryTarget.Route(Screen.BlessingHistory.createRoute()), searchNativeSettings("全站横幅", null).first().target)
        assertEquals(SettingsEntryTarget.Route(Screen.NativeFarm.route), searchNativeSettings("刮刮乐", null).single().target)
        assertEquals(SettingsEntryTarget.Route(Screen.Feedback.route), searchNativeSettings("意见反馈", null).single().target)
    }

    @Test fun normalizesFullWidthEnglishSpacesAndChineseTerms() {
        assertEquals("反馈与建议", searchNativeSettings("ＢＵＧ", null).single().title)
        assertEquals("D小妹旅行邮局", searchNativeSettings("d 小妹", null).first().title)
        assertEquals("交互与体验", searchNativeSettings("触感 动效", null).single().title)
        assertTrue(searchNativeSettings("不存在的设置项", null).isEmpty())
        assertTrue(searchNativeSettings("！？", null).isEmpty())
    }

    @Test fun administratorEntriesRequireVerifiedScopeAndAreNotPublic() {
        assertTrue(searchNativeSettings("管理工作台", null).isEmpty())
        assertTrue(searchNativeSettings("全站祝福墙管理", MobileAdminScope.Admin).isEmpty())
        assertEquals(SettingsEntryTarget.Route(Screen.BlessingAdmin.route), searchNativeSettings("全站祝福墙管理", MobileAdminScope.Super).single().target)
        assertEquals(SettingsEntryTarget.Route(Screen.AdminWorkspace.route), searchNativeSettings("管理工作台", MobileAdminScope.Admin).single().target)
        assertTrue(searchNativeSettings("成员管理", MobileAdminScope.Admin).isEmpty())
    }

    @Test fun anchorsDoNotExecuteDestructiveSettingsAndCatalogHasNoWebview() {
        assertEquals(SettingsEntryTarget.Anchor(SettingsAnchor.Cache), searchNativeSettings("清理缓存", null).single().target)
        assertEquals(SettingsEntryTarget.Colors, searchNativeSettings("主题与强调色", null).first().target)
        assertEquals(SettingsEntryTarget.Anchor(SettingsAnchor.Appearance), searchNativeSettings("深色", null).single().target)
        assertEquals(nativeSettingsEntries.size, nativeSettingsEntries.map { it.title }.toSet().size)
        assertTrue(nativeSettingsEntries.none { (it.target as? SettingsEntryTarget.Route)?.route?.startsWith("web_view") == true })
    }
}
