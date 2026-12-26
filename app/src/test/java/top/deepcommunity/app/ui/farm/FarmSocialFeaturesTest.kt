package top.deepcommunity.app.ui.farm

import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.Json
import top.deepcommunity.app.data.model.FarmSnapshot
import top.deepcommunity.app.data.model.FarmState
import top.deepcommunity.app.data.model.FarmWeather

class FarmSocialFeaturesTest {
    private val json=Json { ignoreUnknownKeys=true }
    private val day=20814
    private val now=day.toLong()*86400L-28800L+5
    private val offer=FarmTraderOffer("field","养护包",items=listOf(FarmTraderItem("compost","堆肥",3)),price=108,original=120)
    private fun snapshot(trader:FarmTraderView?=FarmTraderView(day,true,day+5,remaining=2,offers=listOf(offer)),coins:Int=500)=
        FarmSnapshot(FarmState(coins=coins),FarmWeather(day),wanderingTrader=trader,serverTime=now)

    @Test fun traderCommandUsesServerDayAndNeverRebuysOrOverspends() {
        val f=snapshot()
        assertEquals(FarmTraderRequest(day,"greet"),f.traderRequest("greet",now=now))
        assertEquals(FarmTraderRequest(day,"buy","field"),f.traderRequest("buy","field",now))
        assertNull(f.traderRequest("buy","forged",now))
        assertNull(f.traderRequest("buy","field",now+86400))
        assertNull(snapshot(coins=107).traderRequest("buy","field",now))
        val merchant=f.wanderingTrader!!
        assertNull(snapshot(merchant.copy(remaining=0)).traderRequest("buy","field",now))
        assertNull(snapshot(merchant.copy(offers=listOf(offer.copy(purchased=true)))).traderRequest("buy","field",now))
        assertNull(snapshot(merchant.copy(greeted=true)).traderRequest("greet",now=now))
        assertNull(snapshot(null).traderRequest("greet",now=now))
    }

    @Test fun snapshotCompatibleWithOldAndNewServers() {
        assertNull(json.decodeFromString<FarmSnapshot>("""{"state":{},"world":{"day":20814}}""").wanderingTrader)
        val f=json.decodeFromString<FarmSnapshot>("""{"state":{"garden_coins":300,"arrangement":[{"item":"wood_fence","x":20,"y":50}]},"world":{"day":20814},"wandering_trader":{"day":20814,"available":true,"next_day":20819,"greeted":true,"remaining":1,"offers":[{"id":"field","name":"养护包","note":"test","items":[{"item_id":"compost","name":"堆肥","quantity":3,"original":120,"price":108}],"price":108,"original":120,"purchased":false}],"stamps":[{"name":"青铜路牌","owned":true}]}}""")
        assertEquals(1,f.wanderingTrader!!.remaining)
        assertEquals("wood_fence",f.state.arrangement.single().item)
        assertEquals("field",f.traderRequest("buy","field",now)?.offerId)
    }

    private fun history(complete:Boolean=false,claimed:Boolean=false,settlement:FarmCoopSettlement?=null)=
        FarmCoopHistory(1,1,"备菜","冬",3,claimed,complete,gift=120,seals=listOf("visit"),settlement=settlement)

    @Test fun cooperativeFallbackOnlyAppearsWhenServerAllowsIt() {
        assertNull(history().claimPrompt())
        assertEquals("领取奖励",history(complete=true).claimPrompt()?.label)
        val pending=FarmCoopSettlement(1,1000,1000,1300,false,"pending")
        assertNull(history(settlement=pending).claimPrompt())
        val fallback=pending.copy(status="fallback",claimable=true)
        assertEquals("领取补偿",history(settlement=fallback).claimPrompt()?.label)
        assertTrue(history(settlement=fallback).claimPrompt()!!.description.contains("1000"))
        assertNull(history(claimed=true,settlement=fallback).claimPrompt())
        assertNull(history(complete=true,settlement=fallback).claimPrompt())
        assertNull(history(settlement=fallback.copy(version=99)).claimPrompt())
        assertEquals("领取奖励",history(complete=true,settlement=fallback.copy(status="success")).claimPrompt()?.label)
    }

    @Test fun courtyardRejectsUnownedDuplicateAndOutOfBounds() {
        val owned=setOf("wood_fence")
        val p=FarmPlacement("wood_fence",5,92)
        assertTrue(listOf(p).validArrangement(owned))
        assertTrue(emptyList<FarmPlacement>().validArrangement(owned))
        assertFalse(listOf(p,p).validArrangement(owned))
        assertFalse(listOf(p.copy(x=0)).validArrangement(owned))
        assertFalse(listOf(p.copy(item="unknown")).validArrangement(owned))
    }

    @Test fun analyticsDistinguishesMissingFromZeroAndVisitorsOptionalFields() {
        val data=json.decodeFromString<FarmAnalytics>("""{"periods":{"today":{"coverage":"missing","totals":null,"series":[{"date":"2026-12-27","net":null}]},"yesterday":{"coverage":"covered","totals":{"net":0},"series":[{"date":"2026-12-26","net":0}]}},"stock":{"fish":23},"ranking":[{"id":"a","name":"A","seed":3,"seconds":600,"margin":12,"hourly":72.0}]}""")
        assertNull(data.periods["today"]?.totals)
        assertNull(data.periods["today"]?.series?.single()?.net)
        assertEquals(0L,data.periods["yesterday"]?.totals?.net)
        assertEquals(23L,data.stock["fish"])
        val journal=json.decodeFromString<FarmJournal>("""{"day":20814,"guest":1,"outcome":null,"stamps":[],"paused":false,"revision":0}""")
        assertNull(journal.outcome)
        val story=json.decodeFromString<FarmVisitorAdventures>("""{"day":20814,"offers":{},"gallery":[],"recent":[],"prior_days":0}""")
        assertTrue(story.offers.isEmpty())
    }
}
