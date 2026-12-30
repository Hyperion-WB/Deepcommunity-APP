package top.deepcommunity.app.data.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query
import top.deepcommunity.app.data.model.*
import top.deepcommunity.app.ui.farm.*

interface ScratchApi {
    // Catalog v4 is required for the sixth tier, batch receipts and server-confirmed cells.
    @GET("api/farm-scratch/me?catalog_version=4")
    suspend fun scratchStatus(@retrofit2.http.Tag session: top.deepcommunity.app.core.network.EditorSession,
        @Query("batch_id") batchId: String? = null): Response<ScratchStatus>

    @POST("api/farm-scratch/buy?catalog_version=4")
    suspend fun scratchBuy(@retrofit2.http.Tag session: top.deepcommunity.app.core.network.EditorSession,
        @Body request: ScratchPurchase): Response<ScratchStatus>

    @POST("api/farm-scratch/tickets/{ticket}/reveal?catalog_version=4")
    suspend fun scratchReveal(@retrofit2.http.Tag session: top.deepcommunity.app.core.network.EditorSession,
        @Path("ticket") id: String): Response<ScratchStatus>

    @POST("api/farm-scratch/tickets/{ticket}/scratch")
    suspend fun scratchCells(@retrofit2.http.Tag session: top.deepcommunity.app.core.network.EditorSession,
        @Path("ticket") id: String, @Body request: ScratchCells): Response<ScratchCellReply>

    @POST("api/farm-scratch/batches/{batch}/reveal")
    suspend fun scratchRevealBatch(@retrofit2.http.Tag session: top.deepcommunity.app.core.network.EditorSession,
        @Path("batch") id: String): Response<ScratchStatus>

    @GET("api/chat/groups")
    suspend fun scratchGroups(@retrofit2.http.Tag session: top.deepcommunity.app.core.network.EditorSession):
        Response<List<GroupRoomDto>>

    @POST("api/farm-scratch/tickets/{ticket}/share")
    suspend fun scratchShare(@retrofit2.http.Tag session: top.deepcommunity.app.core.network.EditorSession,
        @Path("ticket") id: String, @Body request: ScratchShare): Response<ScratchShareResult>
}

interface FarmApi : ScratchApi {
    @POST("api/farm/barn/sell-scoped-preview")
    suspend fun previewScope(@retrofit2.http.Tag session: top.deepcommunity.app.core.network.EditorSession,
        @Body request: ScopedPreview): Response<FarmSaleQuote>

    @POST("api/farm/barn/sell-scoped")
    suspend fun sellScope(@retrofit2.http.Tag session: top.deepcommunity.app.core.network.EditorSession,
        @Body request: ScopedSale): Response<FarmSnapshot>

    @GET("api/farm/me")
    suspend fun me(): Response<FarmSnapshot>

    @POST("api/farm/trader/action")
    suspend fun traderAction(@Body body: FarmTraderRequest): Response<FarmSnapshot>

    @GET("api/farm/visitors/journal")
    suspend fun visitorJournal(): Response<FarmJournal>

    @POST("api/farm/visitors/journal/visit")
    suspend fun visitorVisit(@Body body: FarmVisitorRequest): Response<FarmJournal>

    @PUT("api/farm/visitors/journal/preference")
    suspend fun visitorPreference(@Body body: FarmVisitorPreference): Response<FarmJournal>

    @GET("api/farm/visitors/journal/adventures")
    suspend fun visitorAdventures(): Response<FarmVisitorAdventures>

    @POST("api/farm/visitors/journal/adventures")
    suspend fun visitorAdventure(@Body body: FarmAdventureRequest): Response<FarmVisitorAdventures>

    @GET("api/farm/analytics")
    suspend fun farmAnalytics(): Response<FarmAnalytics>

    @POST("api/farm/decorations/arrange")
    suspend fun arrangeCourtyard(@Body body: FarmArrangement): Response<FarmSnapshot>

    @POST("api/farm/plot/action")
    suspend fun plot(@Body body: FarmPlotRequest): Response<FarmSnapshot>

    @POST("api/farm/plot/batch")
    suspend fun batch(@Body body: FarmBatchRequest): Response<FarmSnapshot>

    @POST("api/farm/grandpa")
    suspend fun grandpa(): Response<FarmSnapshot>

    @GET("api/farm/plot/preview")
    suspend fun preview(@Query("crop_id") cropId: String, @Query("plot_ids") plotIds: List<Int>): Response<FarmSowingQuote>

    @POST("api/farm/plot/selection")
    suspend fun plantSelection(@Body body: FarmPlotSelection): Response<FarmSnapshot>

    @POST("api/farm/barn/sell-batch-preview")
    suspend fun previewSale(@Body body: FarmSalePreview): Response<FarmSaleQuote>

    @POST("api/farm/barn/sell-batch")
    suspend fun sell(@Body body: FarmSaleRequest): Response<FarmSnapshot>

    @POST("api/farm/shop/buy")
    suspend fun buy(@Body body: FarmBuyRequest): Response<FarmSnapshot>

    @GET("api/farm/market/quote")
    suspend fun marketQuote(@Query("item_id") itemId: String): Response<FarmMarketQuote>

    @GET("api/farm/calendar")
    suspend fun calendar(): Response<FarmCalendar>

    @POST("api/farm/calendar/claim")
    suspend fun claimCalendar(): Response<FarmCalendar>

    @GET("api/farm/leaderboards")
    suspend fun leaderboards(): Response<FarmBoards>

    @PATCH("api/farm/preferences")
    suspend fun changePreferences(@Body body: FarmPrefsPatch): Response<FarmSnapshot>

    @POST("api/farm/shop/buy")
    suspend fun buyShop(@Body body: FarmShopPurchase): Response<FarmSnapshot>

    @POST("api/farm/barn/cold")
    suspend fun moveCold(@Body body: FarmMoveCold): Response<FarmSnapshot>

    @POST("api/farm/barn/eat")
    suspend fun enjoyMeal(@Body body: FarmMealRequest): Response<FarmSnapshot>

    @POST("api/farm/barn/preserve")
    suspend fun preserveLot(@Body body: FarmLotRequest): Response<FarmSnapshot>

    @POST("api/farm/barn/recycle")
    suspend fun previewRecycle(@Body body: FarmRecyclePreview): Response<FarmRecycleQuote>

    @POST("api/farm/barn/recycle")
    suspend fun recycleSpoiled(@Body body: FarmRecycleRequest): Response<FarmSnapshot>


    @POST("api/farm/orchard/action")
    suspend fun orchardAction(@Body body: FarmOrchardRequest): Response<FarmSnapshot>

    @POST("api/farm/orchard/harvest-all")
    suspend fun harvestOrchard(): Response<FarmSnapshot>

    @POST("api/farm/river/supplies")
    suspend fun riverSupplies(@Body body: FarmRiverSupplies): Response<FarmSnapshot>

    @POST("api/farm/river/spot")
    suspend fun riverSpot(@Body body: FarmRiverSpot): Response<FarmSnapshot>

    @POST("api/farm/river/cast")
    suspend fun riverCast(@Body body: FarmRiverCast): Response<FarmSnapshot>

    @POST("api/farm/river/reel")
    suspend fun riverReel(@Body body: FarmRiverReel): Response<FarmSnapshot>

    @POST("api/farm/river/sale-preview")
    suspend fun riverSalePreview(@Body body: FarmRiverSale): Response<FarmSaleQuote>

    @POST("api/farm/river/sell")
    suspend fun riverSell(@Body body: FarmRiverSale): Response<FarmSnapshot>

    @GET("api/farm/workshop/values")
    suspend fun workshopValues(@Query("station") station: String): Response<Map<String, FarmRecipeValue>>

    @POST("api/farm/workshop/craft")
    suspend fun workshopCraft(@Body body: FarmCraft): Response<FarmSnapshot>

    @POST("api/farm/workshop/claim")
    suspend fun workshopClaim(@Body body: FarmClaim): Response<FarmSnapshot>

    @POST("api/farm/workshop/claim-all")
    suspend fun workshopClaimAll(): Response<FarmSnapshot>

    @POST("api/farm/orders/reserve")
    suspend fun dailyReserve(@Body body: FarmOrderRequest): Response<FarmSnapshot>

    @POST("api/farm/orders/unreserve")
    suspend fun dailyUnreserve(@Body body: FarmOrderRequest): Response<FarmSnapshot>

    @POST("api/farm/orders/submit")
    suspend fun dailySubmit(@Body body: FarmOrderRequest): Response<FarmSnapshot>

    @GET("api/farm/cooperative")
    suspend fun cooperative(): Response<FarmCoop>

    @GET("api/farm/cooperative/seals")
    suspend fun coopSeals(@Query("event_ids") ids: List<Int>): Response<Map<String, String>>

    @POST("api/farm/cooperative/contribute")
    suspend fun coopContribute(@Body body: FarmCoopDelivery): Response<FarmSnapshot>

    @POST("api/farm/cooperative/claim")
    suspend fun coopClaim(@Body body: FarmCoopClaim): Response<FarmSnapshot>

    @POST("api/farm/estate/purchase")
    suspend fun estatePurchase(@Body body: FarmEstateBuy): Response<FarmSnapshot>
    @POST("api/farm/estate/display")
    suspend fun estateDisplay(@Body body: FarmEstateDisplayRequest): Response<FarmSnapshot>
    @GET("api/farm/exchange")
    suspend fun exchangeBoard(): Response<FarmExchange>
    @POST("api/farm/exchange/post")
    suspend fun postExchange(@Body body: FarmExchangePost): Response<FarmSnapshot>
    @POST("api/farm/exchange/cancel")
    suspend fun cancelExchange(): Response<FarmSnapshot>
    @POST("api/farm/exchange/accept")
    suspend fun acceptExchange(@Body body: FarmExchangeAccept): Response<FarmSnapshot>

    @POST("api/farm/defense/feed")
    suspend fun feedFarmDog(): Response<FarmSnapshot>

    @POST("api/farm/cooperative/decorations/buy")
    suspend fun buyFarmDecor(@Body body: FarmDecorRequest): Response<FarmSnapshot>
    @POST("api/farm/decorations/equip")
    suspend fun equipFarmDecor(@Body body: FarmDecorRequest): Response<FarmSnapshot>
    @GET("api/farm/trade/commission")
    suspend fun commission(): Response<FarmCommission>
    @POST("api/farm/trade/commission")
    suspend fun submitCommission(@Body body: FarmCommissionSend): Response<FarmSnapshot>

    @GET("api/farm/care")
    suspend fun careBoard(): Response<NativeCareBoard>
    @POST("api/farm/care/grant")
    suspend fun careGrant(@Body request: NativeCareGrantBody): Response<FarmSnapshot>
    @POST("api/farm/visit/{owner}/care")
    suspend fun careWork(@Path("owner") owner: String, @Body request: NativeCareWorkBody): Response<FarmSnapshot>

    @POST("api/farm/river/{cast_id}/share")
    suspend fun riverShare(@Path("cast_id") castId: String, @Body body: FarmRiverShare): Response<FarmRiverShareResult>

    @GET("api/farm/trade/bounties")
    suspend fun bountyBoard(): Response<List<FarmBounty>>
    @POST("api/farm/trade/publish")
    suspend fun bountyPublish(@Body request: FarmOrderRequest): Response<FarmSnapshot>
    @POST("api/farm/trade/cancel")
    suspend fun bountyCancel(@Body request: FarmBountyAction): Response<FarmSnapshot>
    @POST("api/farm/trade/fill")
    suspend fun bountyFill(@Body request: FarmBountyAction): Response<FarmSnapshot>
}
