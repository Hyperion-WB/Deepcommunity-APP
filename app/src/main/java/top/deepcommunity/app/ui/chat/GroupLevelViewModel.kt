package top.deepcommunity.app.ui.chat

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import top.deepcommunity.app.core.network.TokenManager

internal interface GroupLevelApi {
    @GET("api/chat/groups/{room}/levels")
    suspend fun levels(@Path("room") room: String): Response<GroupLevels>

    @GET("api/chat/groups/{room}/checkin-status")
    suspend fun settings(@Path("room") room: String): Response<GroupCheckinSettings>

    @PUT("api/chat/groups/{room}/checkin-config")
    suspend fun save(@Path("room") room: String, @Body body: SaveGroupCheckin): Response<GroupCheckinSettings>
}

@HiltViewModel
internal class GroupLevelViewModel @Inject constructor(
    retrofit: Retrofit,
    private val tokenManager: TokenManager,
    private val json: Json,
) : ViewModel() {
    private val api = retrofit.create(GroupLevelApi::class.java)
    val session = tokenManager.chatSessionGeneration

    suspend fun levels(room: String, generation: Long) = request(generation) { api.levels(room) }
    suspend fun settings(room: String, generation: Long) = request(generation) { api.settings(room) }
    suspend fun save(room: String, generation: Long, value: SaveGroupCheckin) = request(generation) { api.save(room, value) }

    private fun checkSession(generation: Long) {
        if (generation != session.value || !tokenManager.isLoggedIn.value) throw CancellationException()
    }

    private suspend fun <T : Any> request(generation: Long, call: suspend () -> Response<T>): T {
        checkSession(generation)
        val response = try {
            call()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw IllegalStateException("请求失败，请检查网络后重试。")
        }
        checkSession(generation)
        if (response.isSuccessful) return response.body() ?: error("未收到有效的服务器回复。")
        val detail = response.errorBody()?.use { body -> runCatching {
            val obj = json.parseToJsonElement(body.string()) as? JsonObject
            (obj?.get("detail") as? JsonPrimitive)?.content?.take(300)
        }.getOrNull() }
        error(detail ?: when (response.code()) {
            401 -> "请重新登录后重试。"
            403 -> "当前账号没有此群的操作权限。"
            404 -> "群聊不存在或已解散。"
            else -> "操作未完成，请稍后重试。"
        })
    }
}
