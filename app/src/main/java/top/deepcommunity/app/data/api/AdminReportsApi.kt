package top.deepcommunity.app.data.api

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import top.deepcommunity.app.data.model.AdminPendingReportCount
import top.deepcommunity.app.data.model.AdminReportDto
import top.deepcommunity.app.data.model.AdminReportReceipt

internal interface AdminReportsApi {
    @GET("api/admin/reports")
    suspend fun page(
        @Header("Authorization") bearer: String,
        @Query("status") status: String,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int
    ): Response<List<AdminReportDto>>

    @GET("api/admin/reports/{id}")
    suspend fun detail(
        @Header("Authorization") bearer: String,
        @Path("id") id: Long
    ): Response<AdminReportDto>

    @GET("api/admin/reports/pending-count")
    suspend fun pendingCount(@Header("Authorization") bearer: String): Response<AdminPendingReportCount>

    @POST("api/admin/reports/{id}/resolve")
    suspend fun decide(
        @Header("Authorization") bearer: String,
        @Path("id") id: Long,
        @Query("action") action: String,
        @Query("note") note: String
    ): Response<AdminReportReceipt>
}
