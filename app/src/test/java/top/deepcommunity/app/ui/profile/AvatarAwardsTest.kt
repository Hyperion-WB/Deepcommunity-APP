package top.deepcommunity.app.ui.profile

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.avatarFrameArtUrl
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString

class AvatarAwardsTest {
    @Test fun knownArtworkOnlyUsesOfficialCompactPaths() {
        assertTrue(avatarFrameArtUrl("sprout")!!.endsWith("/avatar-frames/sprout.small.webp?v=20261223a"))
        assertTrue(avatarFrameArtUrl("year_2026", gallery = true)!!.endsWith("/avatar-frames/annual.gallery.webp?v=20261223a"))
        val dedicated2027 = avatarFrameArtUrl("year_2027")!!
        val gallery2027 = avatarFrameArtUrl("year_2027", gallery = true)!!
        assertTrue(dedicated2027.endsWith("/avatar-frames/year_2027.small.webp?v=20261227b"))
        assertTrue(gallery2027.endsWith("/avatar-frames/year_2027.gallery.webp?v=20261227b"))
        assertTrue(dedicated2027 in top.deepcommunity.app.core.designsystem.component.publicFrameArtwork)
        assertTrue(gallery2027 in top.deepcommunity.app.core.designsystem.component.publicFrameArtwork)
        assertTrue(avatarFrameArtUrl("year_2028")!!.endsWith("/avatar-frames/annual.small.webp?v=20261223a"))
        assertNull(avatarFrameArtUrl("../secret"))
        assertNull(avatarFrameArtUrl("https://elsewhere.test/picture.webp"))
        assertNull(avatarFrameArtUrl("unknown_code"))
    }
    @Test fun serverEligibilityControlsUiWithoutGrantingOwnership() {
        val item = AvatarFrameItem("sprout", "青禾初醒", category = "achievement", price = 112000, eligible = true)
        assertFalse(mayEquipFrame(item))
        assertTrue(mayUnlockFrame(item, 112000))
        assertFalse(mayUnlockFrame(item, 111999))
        assertFalse(mayUnlockFrame(item.copy(eligible = false), 112000))
        assertTrue(mayEquipFrame(item.copy(owned = true)))
        assertFalse(mayUnlockFrame(item.copy(owned = true), 112000))
        val festive = AvatarFrameItem("festival_christmas", "圣诞雪松", category = "festival", eligible = true)
        assertTrue(mayEquipFrame(festive))
        assertFalse(mayUnlockFrame(festive, 0))
        assertFalse(mayEquipFrame(festive.copy(eligible = false)))
        assertTrue(mayUnlockFrame(AvatarFrameItem("founder_50", "开拓先驱", category = "founder", eligible = true), 0))
    }
    @Test fun expiredFramesDoNotRender() {
        val now = "2026-12-24T12:00:00Z"
        assertNull(verifiedFrame("festival_christmas", null, now))
        assertNull(verifiedFrame("festival_christmas", "2026-12-24T12:00:00Z", now))
        assertNull(verifiedFrame("festival_christmas", "bad", now))
        assertEquals("festival_christmas", verifiedFrame("festival_christmas", "2026-12-27T00:00:00Z", now))
        assertEquals("sprout", verifiedFrame("sprout", null, now))
    }
    @Test fun actualWireShapeAndUnequip() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val lookup = json.decodeFromString<FrameLookupResult>("""{"enabled":true,"frames":{"test":{"code":"sprout","expires_at":null}},"server_now":"2026-12-24T12:00:00Z"}""")
        assertEquals("sprout", lookup.frames["test"]?.code)
        assertEquals("""{"code":null}""", json.encodeToString(FrameCodeRequest()))
        assertEquals("""{"codes":[]}""", json.encodeToString(MedalEquipRequest(emptyList())))
        val catalog = json.decodeFromString<AvatarFrameCatalog>("""{"items":[{"code":"year_2026","name":"2026 年度纪念","rarity":"annual","category":"annual","price":0,"eligible":true,"owned":true,"condition":"年度"}],"coins":123,"equipped":null,"equipped_expires_at":null,"server_now":"2026-12-24T12:00:00Z"}""")
        assertEquals(123L, catalog.coins)
        assertTrue(mayEquipFrame(catalog.items.single()))
    }
}
