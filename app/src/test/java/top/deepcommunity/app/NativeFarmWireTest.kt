package top.deepcommunity.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.core.network.NetworkModule
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.*

class NativeFarmWireTest {
    private val json = NetworkModule.provideJson()
    private val type = "application/json".toMediaType()
    private val lot = "7c2f0071-a5b5-4b02-8846-bcfe98f1af53"

    @Test fun stagesBatchSowingAndSaleAgainstAnOfflineServerFixture() = runBlocking {
        val calls = mutableListOf<String>()
        val stocked = """{"state":{"unlocked_plots":4},"world":{"day":11},"storage":[{"id":"$lot","kind":"harvested","item":"white_radish","count":4,"freshness":0.94}]}"""
        val empty = """{"state":{"unlocked_plots":4,"garden_coins":79},"world":{"day":11},"storage":[]}"""
        val api = Retrofit.Builder().baseUrl("https://offline.invalid/")
            .addConverterFactory(json.asConverterFactory(type))
            .client(OkHttpClient.Builder().addInterceptor { chain ->
                val req = chain.request()
                val path = req.url.encodedPath
                calls += path
                val body = Buffer().also { req.body?.writeTo(it) }.readUtf8()
                fun expect(expected: String) = assertEquals(json.parseToJsonElement(expected), json.parseToJsonElement(body))
                val payload = when (path) {
                    "/api/farm/me" -> stocked
                    "/api/farm/plot/preview" -> {
                        assertEquals(listOf("0", "2"), req.url.queryParameterValues("plot_ids"))
                        assertEquals("white_radish", req.url.queryParameter("crop_id"))
                        """{"needed":2,"stock":1,"missing":1,"unit_price":12,"cost":12,"earliest":12345,"latest":12500}"""
                    }
                    "/api/farm/shop/buy" -> {
                        expect("""{"item_id":"white_radish","selected_plots":[0,2],"expected_missing":1,"max_unit_price":12}""")
                        stocked
                    }
                    "/api/farm/plot/selection" -> {
                        expect("""{"plot_ids":[0,2],"crop_id":"white_radish","action":"plant"}""")
                        stocked
                    }
                    "/api/farm/barn/sell-batch-preview" -> {
                        expect("""{"lots":[{"lot_id":"$lot","amount":4}]}""")
                        """{"gross":80,"tax":1,"wallet":79,"reserve":0}"""
                    }
                    "/api/farm/barn/sell-batch" -> {
                        expect("""{"lots":[{"lot_id":"$lot","amount":4}],"min_total":80}""")
                        empty
                    }
                    else -> error("Unexpected path: $path")
                }
                Response.Builder().request(req).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK").body(payload.toResponseBody(type)).build()
            }.build()).build().create(FarmApi::class.java)

        val farm = requireNotNull(api.me().body())
        val quote = requireNotNull(api.preview("white_radish", listOf(0, 2)).body())
        assertEquals(12500L, quote.latest)
        assertTrue(api.buy(requireNotNull(quote.buyRequest(listOf(0, 2), "white_radish"))).isSuccessful)
        assertTrue(api.plantSelection(FarmPlotSelection(listOf(0, 2), "white_radish")).isSuccessful)
        val selection = farm.storage.saleLines(setOf(lot))
        val sale = requireNotNull(api.previewSale(FarmSalePreview(selection)).body())
        assertEquals(79, sale.wallet)
        assertFalse("/api/farm/barn/sell-batch" in calls)
        val result = requireNotNull(api.sell(FarmSaleRequest(selection, sale.gross)).body())
        assertTrue(result.storage.isEmpty())
        assertEquals(79, result.state.coins)
        assertEquals(6, calls.size)
    }
}
