package top.deepcommunity.app.ui.geng

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test

class GengNativeFieldsTest {
    private val json = Json { ignoreUnknownKeys = true }
    private fun snapshot(revision: Int, available: Boolean = true): GengSnapshot =
        json.decodeFromString(GengSnapshot.serializer(), """
            {
                "revision": $revision, "view": {
                    "revision": $revision, "wallet": {"tickets": 5, "experience": 110, "sweeps": 3},
                    "pity": {"draws": 10, "single": true, "ten": false},
                    "mode": {"story": {"available": $available}},
                    "presets": [null, ["h01", null, null, null, "h02"]],
                    "recruitResults": [{"id":"h01", "rarity":"SSR", "hero": {"id":"h01", "name":"憨笑蛙仔","rarity":"SSR", "gear": null}}],
                    "daily": {"key": 22321, "objectives": [{"id":"recruit","ready":true}]},
                    "fish": {"left": 3}
                }
            }
        """.trimIndent())

    @Test fun decodesBothNullableRecruitGearAndOwnedEconomy() {
        val s = snapshot(3)
        assertNull(s.view.recruitResults.single().hero?.gear)
        assertEquals(110, s.view.wallet.experience)
        assertEquals("h02", s.view.presets[1]?.last())
        assertTrue(s.view.daily.rows("objectives").single().flag("ready"))
        assertEquals(3, s.view.fish.number("left"))
    }

    @Test fun combatCueUsesSignedRealSlotsAndBackwardsCompatibleMissingCue() {
        fun frame(cue: String) = json.parseToJsonElement("""{"cue":$cue}""").jsonObject
        assertNull(buildJsonObject {}.combatCue())
        assertNull(frame("[1,2,0,25]").combatCue())
        assertNull(frame("[0,-2,1,5]").combatCue())
        assertNull(frame("[1,-6,0,5]").combatCue())
        assertNull(frame("[1,-2,16,5]").combatCue())
        assertNull(frame("[1,-2,1,-5]").combatCue())
        val hit = requireNotNull(frame("[4,-2,7,123]").combatCue())
        assertEquals(4, hit.attacker)
        assertEquals(-2, hit.target)
        assertEquals(123, hit.damage)
        assertTrue(hit.blocked)
        assertTrue(hit.broken)
        assertTrue(hit.critical)
    }

    @Test fun autoUsesOnlyFreshServerWinsAndStopsAtLimitOrLoss() {
        val run = GengNextRun("story", startRevision = 10, remaining = 2)
        val win = buildJsonObject { put("mode","story"); put("won",true) }
        val loss = buildJsonObject { put("mode","story"); put("won",false) }
        assertNull(run.afterBattle(snapshot(10), win))
        assertNull(run.afterBattle(snapshot(11, available = false), win))
        assertNull(run.afterBattle(snapshot(11), loss))
        assertNull(run.afterBattle(snapshot(11), null))
        val next = requireNotNull(run.afterBattle(snapshot(11), win))
        assertEquals(11, next.startRevision)
        assertEquals(1, next.remaining)
        assertNull(next.afterBattle(snapshot(12), win))
    }
}
