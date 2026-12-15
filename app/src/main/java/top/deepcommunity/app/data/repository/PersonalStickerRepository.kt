package top.deepcommunity.app.data.repository

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.*
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.model.*

/** The site returns the saved item itself for BOTH upload and collect. */
internal interface PersonalStickerApi {
    @GET("api/stickers/mine")
    suspend fun mine(@Header("Authorization") auth: String): Response<StickerListResponse>

    @Multipart
    @POST("api/stickers/upload")
    suspend fun upload(@Header("Authorization") auth: String, @Part file: MultipartBody.Part): Response<StickerItemDto>

    @POST("api/stickers/collect")
    suspend fun collect(@Header("Authorization") auth: String, @Body body: CollectStickerRequest): Response<StickerItemDto>

    @DELETE("api/stickers/{id}")
    suspend fun remove(@Header("Authorization") auth: String, @Path("id") id: String): Response<MessageResponse>
}

internal data class StickerOwner(val id: String, val generation: Long)

/** Account-specific content lives only in its screen's ViewModel. The shared
 * change counter tells a returning screen when its list needs updating. */
@Singleton
class PersonalStickerRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tokens: TokenManager,
    private val auth: AuthRepository,
    private val json: Json,
    retrofit: Retrofit,
    client: OkHttpClient
) {
    private val changes = AtomicLong()
    internal val revision get() = changes.get()
    internal val generation get() = tokens.chatSessionGeneration
    internal fun owner(): StickerOwner? {
        val generation = this.generation.value
        val id = auth.getSavedUser()?.id?.takeIf { it.isNotBlank() } ?: return null
        return StickerOwner(id, generation).takeIf { tokens.isLoggedIn.value }
    }

    // Do not replay a multipart write under a refreshed or different account.
    private val api by lazy {
        retrofit.newBuilder().client(client.newBuilder()
            .apply { interceptors().clear(); networkInterceptors().clear() }
            .authenticator(Authenticator.NONE).cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .readTimeout(100, TimeUnit.SECONDS) // server re-encodes animations frame by frame
            .build()).build().create(PersonalStickerApi::class.java)
    }

    internal suspend fun mine(owner: StickerOwner) = request(owner, false) { api.mine(it) }

    internal suspend fun upload(owner: StickerOwner, uri: Uri): Resource<StickerItemDto> {
        if (uri.scheme != "content" || owner != this.owner()) return Resource.Error("请重新选择图片", 400)
        val part = try {
            withContext(Dispatchers.IO) {
                val input = context.contentResolver.openInputStream(uri) ?: throw InvalidSticker("无法读取这张图片")
                input.use { prepareStickerUpload(it) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidSticker) {
            return Resource.Error(e.message ?: "图片不符合要求", 400)
        } catch (_: Exception) {
            return Resource.Error("图片内容无法读取，请重新选择", 400)
        }
        return request(owner, true) { api.upload(it, part) }
    }

    internal suspend fun collect(owner: StickerOwner, url: String): Resource<StickerItemDto> {
        val path = url.commentImagePath() ?: return Resource.Error("只能收藏站内上传的图片", 400)
        return request(owner, true) { api.collect(it, CollectStickerRequest(path)) }
    }

    internal suspend fun remove(owner: StickerOwner, id: String) = request(owner, true) { api.remove(it, id) }

    private suspend fun <T : Any> request(
        expected: StickerOwner, write: Boolean, block: suspend (String) -> Response<T>
    ): Resource<T> {
        val token = tokens.getAccessToken()?.takeIf { it.isNotBlank() }
        if (expected != owner() || token == null) return Resource.Error("账号已变化，请重新打开", 401)
        val failure = if (write) "操作结果未确认，请先刷新表情列表" else "暂时无法读取表情"
        return try {
            val response = block("Bearer $token")
            val body = response.body()
            if (expected != owner()) {
                response.errorBody()?.close()
                Resource.Error("账号已变化，请重新打开", 401)
            } else if (response.isSuccessful && body != null) {
                Resource.Success(body)
            } else {
                val error = response.errorBody()?.use { it.string() }
                val detail = runCatching { json.decodeFromString<ErrorResponse>(error.orEmpty()).detail }.getOrNull()
                val message = when (response.code()) {
                    401 -> "登录已过期，请重新登录"
                    403 -> "此账号暂时无法使用个人表情"
                    400, 404, 429 -> detail?.take(96) ?: "暂时无法处理，请稍后再试"
                    413 -> "图片文件过大，请换一张"
                    else -> failure
                }
                Resource.Error(message, response.code())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Resource.Error(failure)
        } finally {
            // An interrupted write may still have committed; never auto-retry.
            if (write) changes.incrementAndGet()
        }
    }
}
