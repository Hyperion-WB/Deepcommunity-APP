package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.chat.*

class GroupLifecyclePolicyTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val room = DiscoverGroup("r", "群聊", public = true)

    @Test fun discoveryRespectsMembershipApprovalAndSiteRole() {
        val p = GroupLifecyclePolicy
        assertEquals(GroupEntry.Open, p.entry(room.copy(member = true), "user"))
        assertEquals(GroupEntry.Request, p.entry(room, "moderator"))
        assertEquals(GroupEntry.Pending, p.entry(room.copy(pending = true), "user"))
        assertEquals(GroupEntry.Request, p.entry(room, "admin"))
        assertEquals(GroupEntry.Join, p.entry(room, "super_admin"))
        for (actor in listOf("user", "admin", "super_admin", "moderator")) {
            assertEquals(GroupEntry.Hidden, p.entry(room.copy(public = false), actor))
            assertEquals(GroupEntry.Open, p.entry(room.copy(public = false, member = true), actor))
        }
        val decoded = json.decodeFromString<DiscoverGroup>(
            """{"id":"r","name":"群","is_public":true,"is_member":false,"has_pending_apply":true,"creator_id":"u"}"""
        )
        assertEquals(GroupEntry.Pending, p.entry(decoded, null))
        assertEquals("u", decoded.creatorId)
    }

    @Test fun managerialAuthorityDoesNotConfuseRoomAndSiteRoles() {
        val p = GroupLifecyclePolicy
        assertFalse(p.canInvite(room, "moderator"))
        assertFalse(p.canInvite(room, "admin"))
        assertFalse(p.canInvite(room, "super_admin"))
        assertFalse(p.canInvite(room.copy(member = true, myRole = "member"), "admin"))
        assertFalse(p.canInvite(room.copy(myRole = "admin"), "user"))
        assertTrue(p.canInvite(room.copy(member = true, myRole = "admin"), "user"))
        assertFalse(p.canTransfer(room.copy(member = true, myRole = "admin"), "user"))
        assertTrue(p.canTransfer(room.copy(member = true, myRole = "owner"), "user"))
        assertTrue(p.canDissolve(room.copy(creatorId = "u"), "user", "u"))
        assertFalse(p.canDissolve(room, "user", null))
    }

    @Test fun quotaAndPayloadFollowServerContract() {
        val quota = json.decodeFromString<GroupQuota>(
            """{"can_create_public":true,"public_created_count":2,"public_max_limit":2,"private_created_count":4,"private_max_limit":5,"user_role":"moderator"}"""
        )
        assertFalse(quota.canCreate(true))
        assertTrue(quota.canCreate(false))
        assertFalse(GroupQuota(publicLimit = 10).canCreate(true))
        assertEquals("moderator", quota.role)
        assertTrue(GroupLifecyclePolicy.validName(" 技术群 "))
        assertFalse(GroupLifecyclePolicy.validName("群"))
        assertEquals("Alice", GroupLifecyclePolicy.inviteUsername(" @Alice "))
        assertEquals("""{"target_user_id":"u"}""", json.encodeToString(TransferGroupOwner.serializer(), TransferGroupOwner("u")))
        assertTrue(json.encodeToString(CreateGroup.serializer(), CreateGroup("室友", "", false)).contains("\"is_public\":false"))
    }
}
