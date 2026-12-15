package top.deepcommunity.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import top.deepcommunity.app.data.model.PostItemDto

/** The same first-party collection and series endpoints as the web profile. */
internal interface OwnShelfApi {
    @GET("api/users/me/collections")
    suspend fun collections(): Response<List<PostItemDto>>

    @GET("api/users/me/collection-folders")
    suspend fun folders(): Response<List<CollectionFolderDto>>

    @POST("api/users/me/collection-folders")
    suspend fun createFolder(@Body value: FolderName): Response<CollectionFolderDto>

    @PUT("api/users/me/collection-folders/{name}")
    suspend fun renameFolder(@Path("name") name: String, @Body value: FolderName): Response<ShelfReply>

    @DELETE("api/users/me/collection-folders/{name}")
    suspend fun deleteFolder(@Path("name") name: String): Response<ShelfReply>

    @POST("api/users/me/collection-folders/merge")
    suspend fun mergeFolders(@Body value: FolderMerge): Response<ShelfReply>

    @PUT("api/users/me/collections/{postId}/group")
    suspend fun moveCollection(@Path("postId") postId: String, @Body value: CollectionGroup): Response<ShelfReply>

    @GET("api/posts/series/mine")
    suspend fun mySeries(@Query("page") page: Int, @Query("size") size: Int): Response<List<OwnSeriesDto>>

    @GET("api/users/me/posts")
    suspend fun publishedPosts(@Query("status") status: String = "published"): Response<List<PostItemDto>>

    @POST("api/posts/series")
    suspend fun createSeries(@Body value: SeriesName): Response<SeriesCreated>

    @PUT("api/posts/series/{id}")
    suspend fun editSeries(@Path("id") id: String, @Body value: SeriesName): Response<ShelfReply>

    @DELETE("api/posts/series/{id}")
    suspend fun deleteSeries(@Path("id") id: String): Response<ShelfReply>

    @POST("api/posts/series/{id}/items")
    suspend fun addChapter(@Path("id") id: String, @Body value: SeriesChapterId): Response<ShelfReply>

    @DELETE("api/posts/series/{id}/items/{postId}")
    suspend fun removeChapter(@Path("id") id: String, @Path("postId") postId: String): Response<ShelfReply>

    @PUT("api/posts/series/{id}/items/order")
    suspend fun reorderChapters(@Path("id") id: String, @Body value: SeriesOrder): Response<ShelfReply>
}

@Serializable internal data class CollectionFolderDto(val name: String, val count: Int, val existed: Boolean = false)
@Serializable internal data class FolderName(val name: String)
@Serializable internal data class FolderMerge(val source: String, val target: String)
@Serializable internal data class CollectionGroup(@SerialName("group_name") val name: String)
@Serializable internal data class ShelfReply(
    val ok: Boolean = false,
    @SerialName("group_name") val groupName: String? = null,
    val name: String? = null,
)
@Serializable internal data class SeriesCreated(val id: String)
@Serializable internal data class SeriesName(val title: String, val description: String)
@Serializable internal data class SeriesChapterId(@SerialName("post_id") val postId: String)
@Serializable internal data class SeriesOrder(
    @SerialName("post_ids") val postIds: List<String>,
    @SerialName("expected_post_ids") val expected: List<String>,
)
@Serializable internal data class OwnSeriesDto(
    val id: String,
    val title: String,
    val description: String = "",
    val items: List<OwnChapterDto> = emptyList(),
)
@Serializable internal data class OwnChapterDto(
    @SerialName("post_id") val postId: String,
    @SerialName("post_title") val title: String,
)
