package top.deepcommunity.app.data.repository

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.api.CollectionFolderDto
import top.deepcommunity.app.data.model.ARTICLE_DEFAULT_FOLDER
import top.deepcommunity.app.data.model.ArticleCollectionFolder
import top.deepcommunity.app.data.model.ArticleCollectionMembership
import top.deepcommunity.app.data.model.ArticleCollectionSnapshot
import top.deepcommunity.app.data.model.ArticleCollectionTarget
import top.deepcommunity.app.data.model.ArticleCollectionWrite
import top.deepcommunity.app.data.model.articleFolders
import top.deepcommunity.app.data.model.confirmedArticleCollection
import top.deepcommunity.app.data.model.validArticleFolder

@Serializable internal data class CollectionPostRef(
    val id: String,
    @SerialName("group_name") val group: String? = null,
)
@Serializable internal data class CollectToFolder(val folder: String)
@Serializable internal data class ArticleCollectionReceipt(
    @SerialName("is_collected") val collected: Boolean,
    @SerialName("group_name") val group: String? = null,
)
internal interface ArticleCollectionApi {
    @GET("api/users/me/collection-folders")
    suspend fun folders(@Header("Authorization") token: String): Response<List<CollectionFolderDto>>
    @GET("api/users/me/collections")
    suspend fun collections(@Header("Authorization") token: String): Response<List<CollectionPostRef>>
    @POST("api/posts/{id}/collect-to")
    suspend fun collect(@Header("Authorization") token: String, @Path("id") id: String,
        @Body folder: CollectToFolder): Response<ArticleCollectionReceipt>
    @DELETE("api/posts/{id}/collect")
    suspend fun remove(@Header("Authorization") token: String, @Path("id") id: String): Response<ArticleCollectionReceipt>
}

internal data class ArticleCollectionChange(val owner: String, val generation: Long, val postId: String)

/** Dedicated, account-pinned API calls. The server's collection writes are
 * idempotent; an uncertain transport result is read back, never toggled/replayed.
 * Do not let the shared authenticator retry a delayed request under a new login. */
@Singleton
class PostCollectionRepository @Inject constructor(
    retrofit: Retrofit,
    client: OkHttpClient,
    private val tokens: TokenManager,
    private val auth: AuthRepository,
) {
    private val api = retrofit.newBuilder().client(client.newBuilder()
        .apply { interceptors().clear(); networkInterceptors().clear() }
        .cookieJar(CookieJar.NO_COOKIES).authenticator(Authenticator.NONE)
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
        .build()).build().create(ArticleCollectionApi::class.java)

    private val mutableChanges = MutableSharedFlow<ArticleCollectionChange>(extraBufferCapacity = 16)
    internal val changes = mutableChanges.asSharedFlow()

    // Avoid data-class toString exposing the bearer.
    private class Session(val owner: String, val generation: Long, val bearer: String)
    private fun current(session: Session) = tokens.isLoggedIn.value &&
        tokens.chatSessionGeneration.value == session.generation && auth.getSavedUser()?.id == session.owner

    private fun session(owner: String, generation: Long): Session? {
        if (!tokens.isLoggedIn.value || tokens.chatSessionGeneration.value != generation ||
            auth.getSavedUser()?.id != owner) return null
        val token = tokens.getAccessToken()?.takeIf { it.isNotBlank() } ?: return null
        return Session(owner, generation, "Bearer $token").takeIf(::current)
    }
    private fun <T> Response<T>.verifiedBody(): T? {
        if (!isSuccessful) {
            errorBody()?.close()
            return null
        }
        return body()
    }
    private suspend fun <T> checked(block: suspend () -> T?): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
    private suspend fun folders(session: Session): List<ArticleCollectionFolder>? {
        if (!current(session)) return null
        val rows = checked { api.folders(session.bearer).verifiedBody() } ?: return null
        if (!current(session)) return null
        return articleFolders(rows.map { ArticleCollectionFolder(it.name, it.count.coerceAtLeast(0)) })
    }
    private suspend fun membership(session: Session, postId: String): ArticleCollectionMembership? {
        if (!current(session)) return null
        val rows = checked { api.collections(session.bearer).verifiedBody() } ?: return null
        if (!current(session)) return null
        val row = rows.firstOrNull { it.id == postId }
        return ArticleCollectionMembership(row?.group?.takeIf { it.isNotBlank() } ?: if (row != null) ARTICLE_DEFAULT_FOLDER else null)
    }

    internal suspend fun read(owner: String, generation: Long, postId: String): ArticleCollectionSnapshot? {
        val session = session(owner, generation) ?: return null
        return coroutineScope {
            val folderRead = async { folders(session) }
            val memberRead = async { membership(session, postId) }
            val choices = folderRead.await() ?: return@coroutineScope null
            val present = memberRead.await() ?: return@coroutineScope null
            ArticleCollectionSnapshot(choices, present.folder).takeIf { current(session) }
        }
    }

    internal fun notifyObserved(owner: String, generation: Long, postId: String) {
        if (tokens.isLoggedIn.value && tokens.chatSessionGeneration.value == generation && auth.getSavedUser()?.id == owner)
            mutableChanges.tryEmit(ArticleCollectionChange(owner, generation, postId))
    }

    internal suspend fun write(owner: String, generation: Long, postId: String, target: ArticleCollectionTarget): ArticleCollectionWrite {
        val session = session(owner, generation) ?: return ArticleCollectionWrite.SessionEnded
        val folder = target.folder
        if (folder != null) {
            if (!validArticleFolder(folder)) return ArticleCollectionWrite.Rejected("收藏夹名称无效，请重新选择。")
            if (folder != ARTICLE_DEFAULT_FOLDER) {
                // A folder might have been renamed/deleted on another device while
                // the picker was open. Never inadvertently create the old name.
                val latest = folders(session)
                if (!current(session)) return ArticleCollectionWrite.SessionEnded
                if (latest == null || latest.none { it.name == folder })
                    return ArticleCollectionWrite.Rejected("收藏夹无法确认或已变更，请刷新后重新选择。")
            }
        }
        if (!current(session)) return ArticleCollectionWrite.SessionEnded
        val receipt = checked {
            if (folder == null) api.remove(session.bearer, postId).verifiedBody()
            else api.collect(session.bearer, postId, CollectToFolder(folder)).verifiedBody()
        }
        if (!current(session)) return ArticleCollectionWrite.SessionEnded
        if (receipt != null && confirmedArticleCollection(target, receipt.collected, receipt.group)) {
            notifyObserved(owner, generation, postId)
            return ArticleCollectionWrite.Confirmed(folder)
        }

        val observed = membership(session, postId)
        if (!current(session)) return ArticleCollectionWrite.SessionEnded
        // On timeout the commit could have won. Reconcile one read, never send
        // another toggle/PUT automatically and never trust the old UI flag.
        if (observed != null) {
            notifyObserved(owner, generation, postId)
            if (observed.folder == folder) return ArticleCollectionWrite.Confirmed(folder)
        }
        return ArticleCollectionWrite.Unconfirmed(observed, "收藏结果尚未确认，请重新核对后再操作。")
    }
}
