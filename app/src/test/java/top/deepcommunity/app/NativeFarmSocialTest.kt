package top.deepcommunity.app

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.core.common.ChatContentParser
import top.deepcommunity.app.data.model.*
import top.deepcommunity.app.ui.farm.*

class NativeFarmSocialTest {
    private val one = "2c4274fc-c05c-433a-8a35-a59ac322b849"
    private val two = "21bc920b-ded7-4244-b6f2-1622f1c91fe3"
    private val three = "bf47b0dc-c889-4ee8-bffc-a7b8109bb7df"
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    @Test fun caretakerGrantsAreExplicitDatedAndLimitedToFollowedUsers() {
        val response = NativeCareBoard(contacts = listOf(NativeCareContact(two, "邻居")),
            outgoing = listOf(NativeCareGrant(two, "邻居", listOf("water"), 200)),
            incoming = listOf(NativeCareGrant(three, "园主", listOf("harvest"), 120)))
        assertNull(response.grantRequest(three, 3, setOf("water"), 100))
        assertNull(response.grantRequest(two, 8, setOf("water"), 100))
        assertNull(response.grantRequest(two, 3, setOf("steal"), 100))
        assertEquals(NativeCareGrantBody(two, 5, listOf("water", "fruit")), response.grantRequest(two, 5, setOf("fruit", "water"), 100))
        assertEquals(emptyList<String>(), response.grantRequest(two, 1, emptySet(), 100)?.actions)
        assertNull(response.grantRequest(two, 1, emptySet(), 201))
        assertEquals(NativeCareWorkBody("harvest"), response.workRequest(three, "harvest", 100))
        assertNull(response.workRequest(three, "harvest", 120))
        assertNull(response.workRequest(three, "fruit", 100))
    }

    @Test fun bountyOwnerAndStockGuardsDoNotMatchByNameOrSpendRareCrops() {
        val data = FarmSnapshot(FarmState(orders = listOf(FarmDailyOrder("普通", "wheat", 8, 40))), FarmWeather(7), storage = listOf(
            FarmStorageLot("a", "harvested", "wheat_normal", 2, expiresAt = 10_800),
            FarmStorageLot("b", "harvested", "wheat_gold", 3),
            FarmStorageLot("c", "harvested", "wheat_normal", 9, reserved = "7:0:1"),
            FarmStorageLot("d", "harvested", "wheat_normal", 1, reserved = "7:0:0")
        ), serverTime = 100)
        val row = FarmBounty(three, two, "wheat", 20, 15, "同名")
        assertFalse(row.belongsTo(one))
        assertTrue(row.belongsTo(two))
        assertEquals(2, data.bountyShortage(0))
        assertEquals(2, data.bountyFillLimit(row, one))
        assertEquals(0, data.bountyFillLimit(row, two))
        assertEquals(0, data.bountyFillLimit(row, null))
        val wire = json.encodeToString(FarmBountyAction(three, 2, one))
        assertEquals(json.parseToJsonElement("""{"bounty_id":"$three","amount":2,"request_id":"$one"}"""), json.parseToJsonElement(wire))
    }

    @Test fun sharePickerUsesJoinedCanonicalGroupsAndChatShowsTheCanonicalCard() {
        val rooms = listOf(GroupRoomDto(one, "已加入", isMember = true), GroupRoomDto(two, "公开但未加入"),
            GroupRoomDto(one, "另一条", isMember = true), GroupRoomDto("invalid", "无效", isMember = true))
        assertEquals(listOf(one), fishShareRooms(rooms).map { it.id })
        val card = ChatContentParser.parse("""{"name":"草鱼","spot":"村边河湾","rarity":"黄金","badge":"鱼谱首收","detail":"1.70 斤 · 估价 240 金币","caption":"今晚下锅。","urls":["https://example.invalid"]}""", "farm_river")
        assertEquals("草鱼", card.fishShare?.name)
        assertEquals("今晚下锅。", card.fishShare?.caption)
        assertEquals("[鱼获分享] 草鱼", card.pureText)
        assertTrue(card.imageUrls.isEmpty())
        assertEquals("[鱼获分享]", ChatContentParser.parse("{\"caption\":\"orphan\"}", "farm_river").pureText)
        assertNull(ChatContentParser.parse("a".repeat(5000), "farm_river").fishShare)
    }
}
