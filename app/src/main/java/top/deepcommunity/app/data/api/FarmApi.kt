package top.deepcommunity.app.data.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import top.deepcommunity.app.data.model.*

interface FarmApi {
    @GET("api/farm/me")
    suspend fun me(): Response<FarmSnapshot>

    @POST("api/farm/plot/action")
    suspend fun plot(@Body body: FarmPlotRequest): Response<FarmSnapshot>

    @POST("api/farm/plot/batch")
    suspend fun batch(@Body body: FarmBatchRequest): Response<FarmSnapshot>

    @POST("api/farm/grandpa")
    suspend fun grandpa(): Response<FarmSnapshot>

    @GET("api/farm/plot/preview")
    suspend fun preview(@Query("crop_id") cropId: String, @Query("plot_ids") plotId: Int): Response<FarmSowingQuote>

    @POST("api/farm/shop/buy")
    suspend fun buy(@Body body: FarmBuyRequest): Response<FarmSnapshot>
}
