package top.deepcommunity.app.data.repository

import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Path
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.model.AuthorSerialDto
import top.deepcommunity.app.data.model.SerialStatusReceipt
import top.deepcommunity.app.data.model.SerialStatusUpdate

internal interface WorkAuthoringApi {
    @GET("api/books/mine")
    suspend fun mySerials(): Response<List<AuthorSerialDto>>

    @PATCH("api/books/{book_id}")
    suspend fun setCompleted(@Path("book_id") bookId: String, @Body change: SerialStatusUpdate): Response<SerialStatusReceipt>
}

class WorkAuthoringRepository @Inject constructor(
    retrofit: Retrofit,
    private val tokens: TokenManager,
    private val json: Json,
) {
    private val api = retrofit.create(WorkAuthoringApi::class.java)

    private suspend fun <T> request(fallback: String, run: suspend () -> Response<T>): Resource<T> {
        val generation = tokens.chatSessionGeneration.value
        if (!tokens.isLoggedIn.value) return Resource.Error("请先登录")
        return try {
            val response = run()
            if (generation != tokens.chatSessionGeneration.value || !tokens.isLoggedIn.value) {
                return Resource.Error("账号已切换，请重试")
            }
            val body = response.body()
            if (response.isSuccessful && body != null) Resource.Success(body)
            else {
                val detail = runCatching {
                    response.errorBody()?.string()?.let { raw ->
                        json.parseToJsonElement(raw).jsonObject["detail"]?.jsonPrimitive?.contentOrNull
                    }
                }.getOrNull()?.take(200)
                Resource.Error(detail ?: fallback)
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            Resource.Error(fallback)
        }
    }

    suspend fun mySerials(): Resource<List<AuthorSerialDto>> = request("无法读取你的作品，请重试") { api.mySerials() }

    suspend fun setCompleted(bookId: String, completed: Boolean): Resource<Boolean> {
        return when (val response = request("作品状态未更新，请重试") { api.setCompleted(bookId, SerialStatusUpdate(completed)) }) {
            is Resource.Success -> if (response.data.ok) Resource.Success(completed) else Resource.Error("作品状态未更新，请重试")
            is Resource.Error -> response
            Resource.Loading -> Resource.Loading
        }
    }
}
