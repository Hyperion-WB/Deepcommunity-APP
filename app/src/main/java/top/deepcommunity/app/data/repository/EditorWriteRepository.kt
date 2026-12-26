package top.deepcommunity.app.data.repository

import kotlinx.coroutines.CancellationException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Tag
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.data.model.*
import javax.inject.Inject

internal interface EditorWriteApi {
    @GET("api/posts/action-receipt-capability")
    suspend fun capability(@Tag session: EditorSession): Response<PostReceiptCapability>
    @GET("api/posts/action-receipt/{id}")
    suspend fun receipt(@Path("id") id: String, @Tag session: EditorSession): Response<PostActionReceipt>
    @GET("api/posts/{id}")
    suspend fun detail(@Path("id") id: String, @Tag session: EditorSession): Response<PostItemDto>
    @POST("api/posts")
    suspend fun publish(@Body body: CreatePostRequest, @Tag session: EditorSession): Response<PostItemDto>
    @PUT("api/posts/{id}")
    suspend fun publishDraft(@Path("id") id: String, @Body body: CreatePostRequest, @Tag session: EditorSession): Response<PostItemDto>
    @POST("api/posts/draft/save")
    suspend fun save(@Body body: SaveDraftRequest, @Tag session: EditorSession): Response<DraftSaved>
}

class EditorWriteRepository @Inject constructor(retrofit: Retrofit, private val json: kotlinx.serialization.json.Json) {
    private val api = retrofit.create(EditorWriteApi::class.java)
    internal suspend fun supports(s: EditorSession): Boolean =
        read { api.capability(s) }?.let { it.isSuccessful && it.body()?.supported == true } == true

    internal suspend fun receipt(id: String, s: EditorSession): Pair<Int?, PostActionReceipt?> =
        read { api.receipt(id, s) }?.let { it.code() to it.body() } ?: (null to null)

    internal suspend fun knownPublished(id: String, owner: String, s: EditorSession): Boolean {
        val row = read { api.detail(id, s) }?.takeIf { it.isSuccessful }?.body() ?: return false
        return row.id == id && row.effectiveAuthorId == owner && row.status == "published"
    }

    internal suspend fun publish(request: CreatePostRequest, draftId: String?, s: EditorSession) =
        write { if (draftId != null && request.book == null) api.publishDraft(draftId, request, s) else api.publish(request, s) }

    internal suspend fun save(request: SaveDraftRequest, s: EditorSession) = write { api.save(request, s) }

    private suspend fun <T> read(call: suspend () -> Response<T>): Response<T>? =
        try { call().also { if (!it.isSuccessful) it.errorBody()?.close() } }
        catch (e: CancellationException) { throw e } catch (_: Exception) { null }

    private suspend fun <T : Any> write(call: suspend () -> Response<T>): Resource<T> {
        return try {
            val response = call()
            val body = response.body()
            if (response.isSuccessful && body != null) Resource.Success(body)
            else {
                val diagnostic = response.errorBody()?.use { err ->
                    runCatching { json.decodeFromString(ErrorResponse.serializer(), err.string()).detail }.getOrNull()
                }
                Resource.Error(diagnostic?.takeIf { it.isNotBlank() }?.take(180) ?: "服务器未确认这次提交", response.code())
            }
        } catch (e: CancellationException) { throw e }
          catch (_: Exception) { Resource.Error("网络中断，提交结果待核对") }
    }
}
