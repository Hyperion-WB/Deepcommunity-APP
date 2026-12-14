package top.deepcommunity.app.ui.toolbox

import android.content.Context
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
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
import top.deepcommunity.app.data.model.BookDetailDto
import top.deepcommunity.app.data.model.PostItemDto

internal interface NovelReaderCatalogApi {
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

    internal suspend fun load(account: NovelSession, bookId: String, chapterId: String): NovelReadingLoad {
        if (account != session()) return NovelReadingLoad.Failed("账号已切换，请从书架重新打开。")
        return try {
            val window = catalog.around(bookId, chapterId)
            if (account != session()) return NovelReadingLoad.Failed("账号已切换，请从书架重新打开。")
            val book = window.body()?.takeIf { window.isSuccessful && it.id == bookId }
                ?: return NovelReadingLoad.Failed(if (window.code() == 404) "这部作品目前不可阅读。" else "未能加载作品目录，请重试。")
            val index = book.chapters.indexOfFirst { it.id == chapterId }
            val chapter = book.chapters.getOrNull(index)
                ?: return NovelReadingLoad.Failed("本章已不在公开目录中，请返回目录选择其他章节。")
            val article = posts.getPostDetail(chapterId)
            if (account != session()) return NovelReadingLoad.Failed("账号已切换，请从书架重新打开。")
            val post = article.body()?.takeIf { article.isSuccessful && it.id == chapterId }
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
