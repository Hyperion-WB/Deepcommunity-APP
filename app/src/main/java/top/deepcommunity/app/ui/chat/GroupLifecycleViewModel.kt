package top.deepcommunity.app.ui.chat

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.PUT
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.Tag
import okhttp3.MultipartBody
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.data.model.GroupRoomDto
import top.deepcommunity.app.data.model.UploadImageResponse
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.model.GroupMemberDto
import top.deepcommunity.app.data.model.MessageResponse
import top.deepcommunity.app.data.model.UserDto

@Serializable
internal data class CreateGroup(
    val name: String,
    val description: String,
    @SerialName("is_public") val public: Boolean,
)
@Serializable
internal data class GroupApplication(val reason: String)
@Serializable
internal data class InviteGroupUser(val username: String)
@Serializable
internal data class TransferGroupOwner(@SerialName("target_user_id") val target: String)

@Serializable
internal data class GroupDetailsPatch(val name: String? = null, val description: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null)

internal interface GroupLifecycleApi {
    @PUT("api/chat/groups/{id}") suspend fun updateDetails(@Tag session: EditorSession, @Path("id") id: String,
        @Body body: GroupDetailsPatch): Response<GroupRoomDto>
    @Multipart @POST("api/posts/upload-image") suspend fun uploadGroupAvatar(@Tag session: EditorSession,
        @Part file: MultipartBody.Part): Response<UploadImageResponse>
    @GET("api/chat/groups") suspend fun rooms(): Response<List<DiscoverGroup>>
    @GET("api/chat/groups/quota") suspend fun quota(): Response<GroupQuota>
    @POST("api/chat/groups") suspend fun create(@Body body: CreateGroup): Response<DiscoverGroup>
    @POST("api/chat/groups/{id}/apply")
    suspend fun apply(@Path("id") id: String, @Body body: GroupApplication): Response<MessageResponse>
    @POST("api/chat/groups/{id}/join")
    suspend fun join(@Path("id") id: String): Response<MessageResponse>
    @GET("api/chat/groups/{id}/members")
    suspend fun members(@Path("id") id: String): Response<List<GroupMemberDto>>
    @POST("api/chat/groups/{id}/invite")
    suspend fun invite(@Path("id") id: String, @Body body: InviteGroupUser): Response<MessageResponse>
    @POST("api/chat/groups/{id}/transfer-owner")
    suspend fun transfer(@Path("id") id: String, @Body body: TransferGroupOwner): Response<MessageResponse>
    @DELETE("api/chat/groups/{id}") suspend fun dissolve(@Path("id") id: String): Response<MessageResponse>
}

internal class GroupLifecycleError(message: String) : IllegalStateException(message)

@HiltViewModel
internal class GroupLifecycleViewModel @Inject constructor(
    retrofit: Retrofit,
    private val tokenManager: TokenManager,
    private val json: Json,
) : ViewModel() {
    internal val api = retrofit.create(GroupLifecycleApi::class.java)
    internal val session = tokenManager.chatSessionGeneration
    internal fun actorId(): String? = runCatching {
        tokenManager.getCurrentUserJson()?.let { json.decodeFromString<UserDto>(it).id }
    }.getOrNull()

    internal suspend fun <T : Any> request(generation: Long, load: suspend () -> Response<T>): T {
        if (generation != session.value || !tokenManager.isLoggedIn.value) throw CancellationException()
        val response = try {
            load()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw GroupLifecycleError("请求失败，请检查网络后重试。")
        }
        if (generation != session.value || !tokenManager.isLoggedIn.value) throw CancellationException()
        if (response.isSuccessful) response.body()?.let { return it }
        val detail = response.errorBody()?.use { body -> runCatching {
            val obj = json.parseToJsonElement(body.string()) as? JsonObject
            ((obj?.get("detail") ?: obj?.get("message")) as? JsonPrimitive)?.content?.take(300)
        }.getOrNull() }
        throw GroupLifecycleError(detail?.takeIf { it.isNotBlank() } ?: when (response.code()) {
            401 -> "请重新登录后操作。"
            403 -> "当前账号没有权限。"
            404 -> "该群聊已不存在或不可访问。"
            409 -> "群聊状态已变化，请刷新后重试。"
            else -> "操作未完成，请刷新后重试。"
        })
    }
}
