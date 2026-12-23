package top.deepcommunity.app.ui.chat

import org.junit.Assert.*
import org.junit.Test

class CommunityChatCardsTest {
    private val id = "7e196f4f-b8cc-4c4c-ba20-9a0568fd9b70"

    @Test fun identityIsStrictAndFirstParty() {
        assertEquals(CommunityChatCard.Identity(id), parseCommunityChatCard("text", "/?identityCard=$id", true))
        assertEquals(CommunityChatCard.Identity(id), parseCommunityChatCard("text", "[查看社区身份卡](/?identityCard=$id)", false))
        assertNull(parseCommunityChatCard("text", "https://deepcommunity.top.bad.test/?identityCard=$id", true))
        assertNull(parseCommunityChatCard("text", "/?identityCard=$id&token=x", true))
        assertNull(parseCommunityChatCard("image", "/?identityCard=$id", true))
    }

    @Test fun settlementPublicFieldsOnlyAndOnlyInRooms() {
        val raw = """{"game_id":"$id","winner":"undercover","title":"forged","players":5,"rounds":3,"reason":"正常结束","roles":["SECRET"],"text":"secret word"}"""
        assertEquals(CommunityChatCard.Settlement("卧底获胜",5,3,"正常结束"),
            parseCommunityChatCard("undercover_end",raw,true))
        assertEquals(CommunityChatCard.SettlementUnavailable, parseCommunityChatCard("undercover_end",raw,false))
        assertEquals(CommunityChatCard.SettlementUnavailable, parseCommunityChatCard("undercover_end","{broken}",true))
        assertNull(parseCommunityChatCard("text",raw,true))
    }
}
