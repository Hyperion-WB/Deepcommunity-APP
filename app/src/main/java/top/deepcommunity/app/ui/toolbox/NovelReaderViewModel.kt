package top.deepcommunity.app.ui.toolbox

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.api.PostApi
import top.deepcommunity.app.data.model.BookChapterDto
import top.deepcommunity.app.data.model.BookChapterPage
import top.deepcommunity.app.data.model.BookDetailDto
import top.deepcommunity.app.data.model.PostItemDto

internal interface NovelReaderCatalogApi {
    @GET("api/books/{book_id}/chapters")
    suspend fun chapters(
        @Path("book_id") bookId: String,
        @Query("page") page: Int,
        @Query("size") size: Int = ReaderCatalogPageSize,
        @Query("q") query: String,
        @Query("bookmarks_only") bookmarksOnly: Boolean,
        @Query("around") around: String?,
    ): Response<BookChapterPage>

    @GET("api/books/{book_id}")
    suspend fun around(
        @Path("book_id") bookId: String,
        @Query("around") chapterId: String,
        @Query("window_size") windowSize: Int = 3,
    ): Response<BookDetailDto>
}

internal sealed interface NovelReadingLoad {
    data object Loading : NovelReadingLoad
    data class Failed(val message: String) : NovelReadingLoad
    data class Ready(
        val book: BookDetailDto,
        val chapter: BookChapterDto,
        val post: PostItemDto,
        val previous: BookChapterDto?,
        val next: BookChapterDto?,
    ) : NovelReadingLoad
}

@HiltViewModel
class NovelReaderViewModel @Inject constructor(
    @ApplicationContext context: Context,
    retrofit: Retrofit,
    private val posts: PostApi,
    private val tokenManager: TokenManager,
    private val json: Json,
) : ViewModel() {
    internal val accountGeneration = tokenManager.chatSessionGeneration
    private val catalog = retrofit.create(NovelReaderCatalogApi::class.java)
    private val positions = retrofit.create(NovelPositionApi::class.java)
    private var newestSync: NovelPositionSync? = null
    private val prefs = context.getSharedPreferences("deep_novel_reader", Context.MODE_PRIVATE)

    internal fun session(): NovelSession {
        val generation = accountGeneration.value
        val owner = if (tokenManager.isLoggedIn.value) runCatching {
            val saved = tokenManager.getCurrentUserJson() ?: return@runCatching null
            json.parseToJsonElement(saved).jsonObject["id"]?.jsonPrimitive?.contentOrNull
        }.getOrNull() else null
        return NovelSession(owner, generation)
    }

    internal fun preferences(account: NovelSession): NovelReaderPreferences {
        if (account != session()) return NovelReaderPreferences()
        val key = preferencesKey(account) ?: return NovelReaderPreferences()
        val size = prefs.getInt("$key:size", 20)
        val spacing = prefs.getInt("$key:spacing", 1)
        val paper = NovelPaper.entries.find { it.name == prefs.getString("$key:paper", null) } ?: NovelPaper.System
        return NovelReaderPreferences(size, spacing, paper, prefs.getBoolean("$key:keep_awake", false)).normalized()
    }

    internal fun setPreferences(account: NovelSession, settings: NovelReaderPreferences) {
        val key = preferencesKey(account) ?: return
        if (account != session()) return
        val value = settings.normalized()
        prefs.edit().putInt("$key:size", value.size).putInt("$key:spacing", value.spacing)
            .putString("$key:paper", value.paper.name).putBoolean("$key:keep_awake", value.keepAwake).apply()
    }

    private fun preferencesKey(account: NovelSession): String? =
        NovelReaderPolicy.slotKey(account.accountId, "preferences")

    internal fun checkpoint(account: NovelSession, bookId: String): NovelCheckpoint? {
        if (account != session()) return null
        return NovelReaderPolicy.slotKey(account.accountId, bookId)?.let { NovelReaderPolicy.decode(prefs.getString(it, null)) }
    }

    internal fun saveCheckpoint(account: NovelSession, bookId: String, checkpoint: NovelCheckpoint) {
        val key = NovelReaderPolicy.slotKey(account.accountId, bookId) ?: return
        if (account != session()) return
        val value = NovelReaderPolicy.encode(checkpoint) ?: return
        if (prefs.getString(key, null) != value) prefs.edit().putString(key, value).apply()
    }

    internal fun beginPositionSync(account: NovelSession, book: BookDetailDto): NovelPositionSync? {
        val owner = account.accountId ?: return null
        val version = book.positionRevision?.takeIf { it in 0 until Int.MAX_VALUE } ?: return null
        if (book.kind != "long" || account != session()) return null
        newestSync?.supersede()
        return NovelPositionSync(
            scope = viewModelScope,
            owner = owner,
            initialRevision = version,
            isCurrent = { account == session() },
            send = { update ->
                try {
                    novelPositionResult(positions.put(book.id, update))
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    NovelPositionResult.LocalOnly
                }
            },
        ).also { newestSync = it }
    }

    internal fun flushAfterReaderExit(sync: NovelPositionSync?) {
        // Give the disappearing chapter's disposable checkpoint the last word.
        if (sync != null) viewModelScope.launch { yield(); sync.flush() }
    }

    internal suspend fun loadCatalog(
        account: NovelSession, bookId: String, page: Int, query: String, bookmarksOnly: Boolean, around: String?,
    ): BookChapterPage? {
        if (account != session() || bookmarksOnly && account.accountId == null) return null
        return try {
            val response = catalog.chapters(bookId, page.coerceAtLeast(1),
                query = query.trim().take(60), bookmarksOnly = bookmarksOnly, around = around)
            if (account != session()) null else if (response.isSuccessful) response.body()
            else { response.errorBody()?.close(); null }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            null
        }
    }

    internal suspend fun load(
        account: NovelSession, bookId: String, chapterId: String, resumeCloud: Boolean = false,
    ): NovelReadingLoad {
        if (account != session()) return NovelReadingLoad.Failed("账号已切换，请从书架重新打开。")
        return try {
            val window = catalog.around(bookId, chapterId)
            if (account != session()) return NovelReadingLoad.Failed("账号已切换，请从书架重新打开。")
            var book = window.body()?.takeIf { window.isSuccessful && it.id == bookId }
                ?: return NovelReadingLoad.Failed(if (window.code() == 404) "这部作品目前不可阅读。" else "未能加载作品目录，请重试。")
            var target = chapterId
            if (resumeCloud && account.accountId != null) {
                val remoteId = book.position?.postId?.takeIf { it.isNotBlank() }
                if (remoteId != null) {
                    target = remoteId
                    // If another device changed chapters, normally the bounded window already contains it.
                    if (book.chapters.none { it.id == remoteId }) {
                        val latest = catalog.around(bookId, remoteId)
                        if (account != session()) return NovelReadingLoad.Failed("账号已切换，请从书架重新打开。")
                        book = latest.body()?.takeIf { latest.isSuccessful && it.id == bookId }
                            ?: return NovelReadingLoad.Failed("未能加载云端进度，请重试或从书架选择章节。")
                        if (book.position?.postId != remoteId) {
                            return NovelReadingLoad.Failed("云端进度刚刚变化，请重试。")
                        }
                    }
                }
            }
            val index = book.chapters.indexOfFirst { it.id == target }
            val chapter = book.chapters.getOrNull(index)
                ?: return NovelReadingLoad.Failed("本章已不在公开目录中，请返回目录选择其他章节。")
            val article = posts.getPostDetail(target)
            if (account != session()) return NovelReadingLoad.Failed("账号已切换，请从书架重新打开。")
            val post = article.body()?.takeIf { article.isSuccessful && it.id == target }
                ?: return NovelReadingLoad.Failed(if (article.code() == 404 || article.code() == 403)
                    "本章目前不可阅读，请返回目录。" else "未能加载章节正文，请重试。")
            NovelReadingLoad.Ready(book, chapter, post, book.chapters.getOrNull(index - 1), book.chapters.getOrNull(index + 1))
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            NovelReadingLoad.Failed("未能加载章节，请检查连接后重试。")
        }
    }
}
