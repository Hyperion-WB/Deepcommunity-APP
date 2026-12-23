package top.deepcommunity.app.ui.profile

import org.junit.Test
import org.junit.Assert.*
import kotlinx.serialization.json.Json

class IdentityCardStudioTest {
    @Test fun onlyAllowlistedArtPathsArePackaged() {
        assertEquals(32, identityArtCodes.size)
        for (code in identityArtCodes) assertEquals("file:///android_asset/identity-cards/$code.svg", identityArtPath(code))
        assertEquals(identityArtPath("standard"), identityArtPath("../private/token"))
    }
    @Test fun eligibilityAndOwnershipAreServerAuthority() {
        val paid = IdentityItemDto("amber", "Amber", price = 500000, category = "paid", eligible = true)
        assertFalse(mayEquipIdentity(paid))
        assertFalse(mayBuyIdentity(paid,499999))
        assertTrue(mayBuyIdentity(paid,500000))
        assertFalse(mayBuyIdentity(paid.copy(eligible=false),900000))
        assertFalse(mayBuyIdentity(paid.copy(owned=true),900000))
        assertTrue(mayEquipIdentity(paid.copy(owned=true)))
        val festival = paid.copy(category="festival", price=0)
        assertTrue(mayEquipIdentity(festival))
        assertFalse(mayEquipIdentity(festival.copy(eligible=false)))
        assertFalse(mayBuyIdentity(festival,900000))
    }
    @Test fun privacyFieldsAreCanonicalAndDropUnknowns() {
        assertEquals(listOf("avatar","level"), normalizedIdentityFields(listOf("email","level","avatar","avatar","ip")))
        assertEquals(emptyList<String>(), normalizedIdentityFields(listOf("secret")))
    }
    @Test fun wireContractHandlesGateCatalogAndHistory() {
        val json = Json { ignoreUnknownKeys = true }
        assertFalse(json.decodeFromString<IdentityStatusDto>("{}").enabled)
        val catalog = json.decodeFromString<IdentityCatalogDto>("""{"items":[{"code":"standard","name":"经典","category":"standard","owned":true}],"coins":5,"background_code":"standard","fields":["avatar"],"profile":{"name":"Demo","avatar_url":"/avatar.png","joined_on":"2026-12-23"},"server_now":"2026-12-23T12:00:00Z"}""")
        assertEquals("standard", catalog.backgroundCode)
        assertEquals("/avatar.png", catalog.profile.avatarUrl)
        assertEquals(5L,catalog.coins)
        val history = json.decodeFromString<IdentityShareHistoryDto>("""{"items":[{"id":"demo","scope":"post","draft_id":"private-draft","created_at":"2026-12-23"}]}""")
        assertEquals("post",history.items.single().scope)
        val share = json.decodeFromString<IdentityShareResponse>("""{"id":"demo","scope":"post","draft_id":"private-draft"}""")
        assertEquals("private-draft",share.draftId)
        val s = IdentityStudioState(enabled=true, open=true, data=catalog, selected="standard", fresh=true)
        assertTrue(s.canShare)
        assertFalse(s.copy(fresh=false).canShare)
        assertFalse(s.copy(selected="amber").canShare)
    }
}
