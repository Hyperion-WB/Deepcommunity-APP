package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.ChatContentParser
import top.deepcommunity.app.data.model.BookListResponse
import top.deepcommunity.app.data.model.CommunityRulesDto
import top.deepcommunity.app.data.model.DrawGuessBoardStateDto
import top.deepcommunity.app.data.model.FeedbackItemDto
import top.deepcommunity.app.data.model.FeihuaStateDto
import top.deepcommunity.app.data.model.FriendLinkDto
import top.deepcommunity.app.data.model.HabitGoalDto
import top.deepcommunity.app.data.model.HelpCatalogResponse
import top.deepcommunity.app.data.model.LunchWheelStateDto
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.data.model.UndercoverStateDto

/**
 * 社区原生模型契约与消息解析单元测试
 */
class CommunityContractAndParserTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        isLenient = true
    }

    @Test
    fun parseChatMessages_coversAllGroupActivities() {
        val dice = ChatContentParser.parse("""{"points": 6}""", msgType = "dice")
        assertTrue(dice.isDice)
        assertEquals(6, dice.dicePoints)

        val feihua = ChatContentParser.parse("""{"kind":"start","flag":"月","text":"🏮 飞花令开局！"}""", msgType = "feihua")
        assertTrue(feihua.isFeihua)
        assertFalse(feihua.isChain)

        val chain = ChatContentParser.parse("""{"text":"成语接龙开局！"}""", msgType = "chain")
        assertTrue(chain.isChain)

        val fortune = ChatContentParser.parse("""{"text":"每日求签结果"}""", msgType = "fortune")
        assertTrue(fortune.isFortune)

        val poll = ChatContentParser.parse("""{"text":"发起了群投票"}""", msgType = "poll")
        assertTrue(poll.isPoll)
    }

    @Test
    fun decodeCommunityToolboxDtos_matchesBackendSchemas() {
        val post = json.decodeFromString<PostItemDto>(
            """{"id":"p1","title":"Kotlin 协程指南","content_md":"正文内容","like_count":12,"comment_count":3,"created_at":"2026-12-12T10:00:00Z"}"""
        )
        assertEquals("Kotlin 协程指南", post.title)
        assertEquals(12, post.likeCount)
        assertEquals(3, post.commentCount)

        val habit = json.decodeFromString<HabitGoalDto>(
            """{"id":"h1","owner":{"id":"u1","username":"geek","nickname":"极客"},"title":"每日算法","description":"1题","visibility":"public","current_streak":5,"longest_streak":10,"checked_in_today":false,"is_following":false,"created_at":"2026-12-01"}"""
        )
        assertEquals("每日算法", habit.title)
        assertEquals(5, habit.currentStreak)

        val books = json.decodeFromString<BookListResponse>(
            """{"items":[{"id":"b1","title":"Compose 实战","description":"详解","kind":"long","completed":false,"author_id":"u1","author_username":"geek","chapter_count":8}],"has_more":false}"""
        )
        assertEquals(1, books.items.size)
        assertEquals(8, books.items.first().chapterCount)

        val links = json.decodeFromString<List<FriendLinkDto>>(
            """[{"id":"l1","site_name":"DeepBlog","url":"https://deepcommunity.top","description":"技术站","icon_url":"","icon_status":"ok","click_count":9}]"""
        )
        assertEquals("DeepBlog", links.first().siteName)

        val feedback = json.decodeFromString<FeedbackItemDto>(
            """{"id":"f1","feedback_type":"feature","title":"支持深色模式","content":"希望适配深色","status":"accepted","upvotes_count":20,"has_upvoted":true,"author_username":"geek","created_at":"2026-12-10"}"""
        )
        assertTrue(feedback.hasUpvoted)
        assertEquals(20, feedback.upvotesCount)

        val help = json.decodeFromString<HelpCatalogResponse>(
            """{"folders":[{"id":"fld1","parent_id":null,"title":"新手入门","status":"published"}],"guides":[{"id":"g1","folder_id":"fld1","title":"如何发帖","author":"admin","updated_at":"2026-12-01"}]}"""
        )
        assertEquals("新手入门", help.folders.first().title)

        val rules = json.decodeFromString<CommunityRulesDto>(
            """{"id":1,"title":"社区自治公约","content":"# 公约","version":"v2.0","endorsements_count":100,"user_endorsed":true}"""
        )
        assertTrue(rules.userEndorsed)
        assertEquals(100, rules.endorsementsCount)
    }

    @Test
    fun decodeGroupGameDtos_matchesBackendSchemas() {
        val feihua = json.decodeFromString<FeihuaStateDto>(
            """{"active":true,"game_id":"g1","state":{"flag":"月","flag_mode":"strict","duration_minutes":10,"starter":"极客","library_count":50,"used":["床前明月光"],"round":1},"remaining_seconds":420,"can_manage":true}"""
        )
        assertTrue(feihua.active)
        assertEquals("月", feihua.state?.flag)

        val wheel = json.decodeFromString<LunchWheelStateDto>(
            """{"personal":{"options":["黄焖鸡","麻辣烫"],"limit":20},"group":{"pool_id":"p1","status":"open","freeze_time":"11:30","cap":24,"dishes":[{"id":"d1","name":"牛肉面","mine":true}],"my_count":1,"spin_used":0,"spin_left":10,"can_manage":false}}"""
        )
        assertEquals("牛肉面", wheel.group?.dishes?.first()?.name)

        val undercover = json.decodeFromString<UndercoverStateDto>(
            """{"id":"u1","phase":"speaking","round":1,"viewer_id":"me","players":[{"id":"me","name":"我","alive":true}],"can_speak":true,"my_word":"奶茶"}"""
        )
        assertEquals("奶茶", undercover.myWord)
        assertTrue(undercover.canSpeak)

        val drawGuess = json.decodeFromString<DrawGuessBoardStateDto>(
            """{"board_id":"b1","round_id":"r1","status":"drawing","drawer_id":"me","drawer_name":"我","is_drawer":true,"answer":"风筝","answer_mask":"风筝","answer_length":2,"canvas_version":1,"strokes":[{"color":"#111827","width":6.0,"points":[{"x":0.1,"y":0.2}]}]}"""
        )
        assertTrue(drawGuess.isDrawer)
        assertEquals(1, drawGuess.strokes.size)
    }
}
