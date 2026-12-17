package top.deepcommunity.app.ui.expedition

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class ExpeditionRaidContractTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun snapshot(defeated: Boolean = false, day: String = "2026-12-17", run: String = "null") =
        json.decodeFromString<ExpeditionRaidSnapshot>(
            """
            {"cycle":{"id":"2026-12-14","starts_at":1797177600,"ends_at":1797782400,
            "hp":${if (defeated) 0 else 782},"max_hp":1000,"status":"${if (defeated) "defeated" else "active"}"},
            "server_time":1797454800,
            "stage":{"id":"raid-harvest-guardian","name":"丰收守卫","chapter":"群聊讨伐","boss":true,
            "description":"全服首领","max_turns":4,"goals":{},"forecast":[{"name":"微风"}]},
            "today":{"day_key":"$day","can_start":${!defeated && run == "null"},"run":$run},
            "my_damage":12,"projected_reward":116,
            "last_reward":{"cycle_id":"2026-12-07","damage":11,"coins":113,"earned_at":1797177600},
            "eligible":true,"coins":930}
            """.trimIndent()
        )

    private val run = """
        {"id":"746836f6-6be2-4a02-a7c4-f1e5259c2b99","revision":1,"weekly":false,"raid_damage":3,
        "state":{"stage_id":"raid-harvest-guardian","deck":["potato"],"turn":2,"max_turns":4,"energy":3,
        "hand":["potato"],"goals":{},"progress":{},"forecast":{"name":"微风"},"status":"playing","log":[],
        "duel":{"hp":9,"max_hp":12,"enemy_hp":9997,"enemy_max_hp":10000,
                "intent":{"name":"蓄力","attack":4,"shield":2},
                "items":[{"id":"tonic","name":"暖身汤","description":"恢复生命","heal":4}]}}}
    """.trimIndent()

    @Test fun readsCanonicalCoinsDamageAndDailyRun() {
        val state = snapshot(run = run)
        assertEquals(782L, state.cycle.hp)
        assertEquals(12L, state.myDamage)
        assertEquals(116, state.projectedReward)
        assertEquals(113, state.lastReward?.coins)
        assertEquals(930L, state.coins)
        assertEquals(3, state.today.run?.damage)
        assertEquals(4, state.today.run?.state?.duel?.items?.single()?.heal)
    }

    @Test fun pendingStartIsOnlyValidForTheOriginalDayIfUnused() {
        val command = ExpeditionRaidCommand("2026-12-14", "2026-12-17")
        assertTrue(command.current(snapshot()))
        assertFalse(command.current(snapshot(day = "2026-12-18")))
        assertFalse(command.current(snapshot(run = run)))
        assertFalse(command.current(snapshot(defeated = true)))
    }

    @Test fun pendingMoveDoesNotFollowNewRevisionOrDeadGlobalBoss() {
        val playing = snapshot(run = run)
        val current = playing.today.run!!
        val command = ExpeditionRaidCommand(playing.cycle.id, playing.today.dayKey, current.id, current.revision,
            listOf("potato"), "tonic")
        val saved = json.encodeToString(ExpeditionRaidCommand.serializer(), command)
        assertEquals(command, json.decodeFromString<ExpeditionRaidCommand>(saved))
        assertTrue(command.current(playing))
        assertFalse(command.copy(revision = 0).current(playing))
        assertFalse(command.current(snapshot(defeated = true, run = run)))
        assertFalse(command.current(snapshot(day = "2026-12-18", run = run)))
    }

    @Test fun startPayloadSendsExplicitServerDayCycleAndIdempotencyKey() {
        val id = UUID.randomUUID().toString()
        val payload = ExpeditionRaidStart(id, "2026-12-14", "2026-12-17")
        val fields = json.decodeFromString<JsonObject>(json.encodeToString(ExpeditionRaidStart.serializer(), payload))
        assertEquals(setOf("action_id", "cycle_id", "day_key"), fields.keys)
        assertEquals(id, fields.getValue("action_id").jsonPrimitive.content)
        assertEquals("2026-12-17", fields.getValue("day_key").jsonPrimitive.content)
    }
}
