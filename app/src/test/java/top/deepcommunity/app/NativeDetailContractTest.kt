package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.UserDto
import top.deepcommunity.app.ui.notification.InboxCategory
import top.deepcommunity.app.ui.profile.ProfileOptions

class NativeDetailContractTest {
    @Test fun profileOptionsOnlySendChangedKnownValues() {
        val initial = ProfileOptions(hideFavorites = true, dndEnabled = false)
        assertTrue(initial.changesFrom(initial).isEmpty())
        assertEquals(mapOf("hide_favorites" to false), initial.copy(hideFavorites = false).changesFrom(initial))
        assertEquals(mapOf("dnd_enabled" to true), initial.copy(dndEnabled = true).changesFrom(initial))
        assertTrue(initial.changesFrom(ProfileOptions(null, null)).isEmpty())
        val known = initial.copy(hideIpLocation = false, hideFollowing = true, hideFollowers = false, hideOnlineStatus = false)
        assertEquals(mapOf("hide_ip_location" to true, "hide_following" to false),
            known.copy(hideIpLocation = true, hideFollowing = false).changesFrom(known))
        assertEquals(mapOf("hide_followers" to true, "hide_online_status" to true),
            known.copy(hideFollowers = true, hideOnlineStatus = true).changesFrom(known))
        assertTrue(known.changesFrom(initial).isEmpty()) // old server did not provide those fields
    }

    @Test fun profileReadsTheRealFlagsWithoutMutatingScheduledQuietHours() {
        val me = Json.decodeFromString<UserDto>(
            """{"id":"me","username":"reader","dnd_enabled":false,"hide_favorites":true,"hide_ip_location":true,"hide_following":false,"hide_followers":true,"hide_online_status":true,"notification_prefs":{"quiet":true,"start":"23:45","end":"07:30"}}"""
        )
        assertEquals(false, me.dndEnabled)
        assertEquals(true, me.hideFavorites)
        assertEquals(true, me.hideIpLocation)
        assertEquals(false, me.hideFollowing)
        assertEquals(true, me.hideFollowers)
        assertEquals(true, me.hideOnlineStatus)
        assertNull(UserDto("me", "reader").hideIpLocation)
        assertEquals("23:45", me.notificationPrefs?.start)
        assertEquals(true, me.notificationPrefs?.quiet)
        assertNull(UserDto("me", "reader").hideFavorites)
    }

    @Test fun inboxFiltersKeepAllAsTheLegacyDefault() {
        assertEquals(listOf(null, "interaction", "follow", "system", "chat", "farm"),
            InboxCategory.entries.map { it.wire })
    }
}
