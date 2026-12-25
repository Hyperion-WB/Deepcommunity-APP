package top.deepcommunity.app.ui.profile

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.Response
import retrofit2.Retrofit
import top.deepcommunity.app.core.common.retainedReadFresh
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.api.CollectionFolderDto
import top.deepcommunity.app.data.api.CollectionGroup
import top.deepcommunity.app.data.api.FolderMerge
import top.deepcommunity.app.data.api.FolderName
import top.deepcommunity.app.data.api.OwnChapterDto
import top.deepcommunity.app.data.api.OwnSeriesDto
import top.deepcommunity.app.data.api.OwnShelfApi
import top.deepcommunity.app.data.api.SeriesChapterId
import top.deepcommunity.app.data.api.SeriesName
import top.deepcommunity.app.data.api.SeriesOrder
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.data.repository.PostCollectionRepository

private const val SERIES_PAGE_SIZE = 20

internal data class OwnShelfState(
    val posts: List<PostItemDto>? = null,
    val folders: List<CollectionFolderDto>? = null,
    val loadingCollections: Boolean = false,
    val collectionError: String? = null,
    val series: List<OwnSeriesDto>? = null,
    val hasMoreSeries: Boolean = false,
    val loadingSeries: Boolean = false,
    val seriesError: String? = null,
    val published: List<PostItemDto>? = null,
    val loadingPublished: Boolean = false,
    val publishedError: String? = null,
    val saving: Boolean = false,
    val actionError: String? = null,
)

@HiltViewModel
class OwnShelfViewModel @Inject constructor(
    retrofit: Retrofit, private val json: Json, private val tokens: TokenManager,
    private val postCollections: PostCollectionRepository
) : ViewModel() {
    private val api = retrofit.create(OwnShelfApi::class.java)
    private val _state = MutableStateFlow(OwnShelfState())
    internal val state = _state.asStateFlow()
    private var loadedSeriesPages = 0
    private var collectionsReadAt: Long? = null
    private var externalCollectionRefresh = false
    private val generation = tokens.chatSessionGeneration.value
    private fun live() = tokens.isLoggedIn.value && tokens.chatSessionGeneration.value == generation

    init {
        viewModelScope.launch {
            tokens.chatSessionGeneration.collect {
                if (!live()) {
                    loadedSeriesPages = 0
                    collectionsReadAt = null
                    externalCollectionRefresh = false
                    _state.value = OwnShelfState()
                }
            }
        }
        viewModelScope.launch {
            postCollections.changes.collect { change ->
                if (!live() || change.generation != generation) return@collect
                collectionsReadAt = null
                externalCollectionRefresh = true
                val now = _state.value
                if ((now.posts != null || now.folders != null) && !now.loadingCollections && !now.saving)
                    refreshCollections()
            }
        }
    }

    internal fun ensureCollections() {
        val state = _state.value
        if (state.posts != null && state.folders != null && state.collectionError == null &&
            retainedReadFresh(SystemClock.elapsedRealtime(), collectionsReadAt)) return
        refreshCollections()
    }

    internal fun refreshCollections(afterWrite: Boolean = false) {
        if (!live() || _state.value.loadingCollections || (_state.value.saving && !afterWrite)) return
        externalCollectionRefresh = false
        _state.update { it.copy(loadingCollections = true, collectionError = null) }
        viewModelScope.launch {
            val posts = async { capture { api.collections().bodyOrFail().distinctBy(PostItemDto::id) } }
            val folders = async { capture { api.folders().bodyOrFail() } }
            val p = posts.await()
            val f = folders.await()
            if (!live()) return@launch
            if (externalCollectionRefresh) {
                // A collection changed during this read. Keep the old cards in
                // place and run one trailing fetch; never mark stale data fresh.
                _state.update { it.copy(loadingCollections = false) }
                refreshCollections(afterWrite = true)
                return@launch
            }
            if (p.isSuccess && f.isSuccess) collectionsReadAt = SystemClock.elapsedRealtime()
            _state.update { before ->
                before.copy(
                    posts = p.getOrNull() ?: before.posts,
                    folders = f.getOrNull() ?: before.folders,
                    loadingCollections = false,
                    collectionError = when {
                        p.isFailure && f.isFailure -> "收藏未能加载。"
                        p.isFailure -> "收藏文章未能刷新。"
                        f.isFailure -> "收藏夹未能刷新。"
                        else -> null
                    },
                )
            }
        }
    }

    internal fun createFolder(raw: String, done: () -> Unit) {
        val name = normalizedNewFolderName(raw) ?: return
        change("收藏夹未能创建", done, afterSuccess = { refreshCollections(afterWrite = true) }) {
            // Existing named folders are not overwritten.
            api.createFolder(FolderName(name)).bodyOrFail()
        }
    }

    internal fun renameFolder(from: String, raw: String, done: (String) -> Unit) {
        val name = normalizedNewFolderName(raw) ?: return
        if (!folderSupportsPathActions(from) || from == DEFAULT_COLLECTION_FOLDER || from == name) return
        change("收藏夹未能重命名", afterSuccess = { refreshCollections(afterWrite = true) }) {
            val savedName = api.renameFolder(from, FolderName(name)).bodyOrFail().name ?: name
            relabelFolder(from, savedName, rename = true)
            done(savedName)
        }
    }

    internal fun mergeFolder(source: String, target: String, done: () -> Unit) {
        if (source == DEFAULT_COLLECTION_FOLDER || source == target) return
        change("收藏夹未能合并", done, afterSuccess = { refreshCollections(afterWrite = true) }) {
            api.mergeFolders(FolderMerge(source, target)).bodyOrFail()
            relabelFolder(source, target)
        }
    }

    internal fun deleteFolder(name: String, done: () -> Unit) {
        if (!folderSupportsPathActions(name) || name == DEFAULT_COLLECTION_FOLDER) return
        change("收藏夹未能删除", done, afterSuccess = { refreshCollections(afterWrite = true) }) {
            api.deleteFolder(name).bodyOrFail()
            relabelFolder(name, DEFAULT_COLLECTION_FOLDER)
        }
    }

    internal fun moveToFolder(post: PostItemDto, folder: String, done: () -> Unit) {
        if ((post.collectionGroupName ?: DEFAULT_COLLECTION_FOLDER) == folder) return
        change("文章未能移动", done, afterSuccess = { refreshCollections(afterWrite = true) }) {
            val moved = api.moveCollection(post.id, CollectionGroup(folder)).bodyOrFail().groupName ?: folder
            _state.update { current ->
                current.copy(posts = current.posts?.map { if (it.id == post.id) it.copy(collectionGroupName = moved) else it })
            }
        }
    }

    internal fun ensureSeriesLoaded() {
        if (live() && _state.value.series == null) loadSeries()
    }

    internal fun loadSeries(reset: Boolean = false, afterWrite: Boolean = false) {
        val current = _state.value
        if (!live() || current.loadingSeries || (current.saving && !afterWrite) ||
            (!reset && loadedSeriesPages > 0 && !current.hasMoreSeries)) return
        _state.update { it.copy(loadingSeries = true, seriesError = null) }
        val start = if (reset) 1 else loadedSeriesPages + 1
        val end = if (reset) maxOf(1, loadedSeriesPages) else start
        viewModelScope.launch {
            val result = capture {
                val items = ArrayList<OwnSeriesDto>()
                var lastCount = 0
                var lastPage = start
                for (page in start..end) {
                    val entries = api.mySeries(page, SERIES_PAGE_SIZE).bodyOrFail()
                    items += entries
                    lastCount = entries.size
                    lastPage = page
                    if (entries.size < SERIES_PAGE_SIZE) break
                }
                Triple(items, lastCount == SERIES_PAGE_SIZE, lastPage)
            }
            if (!live()) return@launch
            if (result.isSuccess) {
                val (newRows, hasMore, page) = result.getOrThrow()
                loadedSeriesPages = page
                _state.update {
                    val rows = if (reset) newRows else it.series.orEmpty() + newRows
                    it.copy(series = rows.distinctBy(OwnSeriesDto::id), hasMoreSeries = hasMore, loadingSeries = false)
                }
            } else {
                _state.update { it.copy(loadingSeries = false, seriesError = "专栏未能加载。") }
            }
        }
    }

    internal fun loadPublished() {
        if (!live() || _state.value.loadingPublished) return
        _state.update { it.copy(loadingPublished = true, published = null, publishedError = null) }
        viewModelScope.launch {
            val result = capture { api.publishedPosts().bodyOrFail().distinctBy(PostItemDto::id) }
            if (!live()) return@launch
            _state.update {
                it.copy(
                    published = result.getOrNull(),
                    loadingPublished = false,
                    publishedError = if (result.isFailure) "已发布文章未能加载。" else null,
                )
            }
        }
    }

    internal fun saveSeries(series: OwnSeriesDto?, rawTitle: String, rawDescription: String, done: () -> Unit) {
        val title = normalizedSeriesTitle(rawTitle) ?: return
        val description = rawDescription.trim().takeIf { it.profileCodePointLength() <= SERIES_DESCRIPTION_MAX } ?: return
        val input = SeriesName(title, description)
        change("专栏未能保存", done, afterSuccess = {
            // A new row shifts the backend's offset pages. Refresh the already loaded prefix.
            if (series == null) loadSeries(reset = true, afterWrite = true)
        }) {
            if (series == null) {
                val id = api.createSeries(input).bodyOrFail().id
                _state.update { it.copy(series = listOf(OwnSeriesDto(id, title, description)) + it.series.orEmpty()) }
            } else {
                api.editSeries(series.id, input).bodyOrFail()
                updateSeries(series.id) { it.copy(title = title, description = description) }
            }
        }
    }

    internal fun deleteSeries(series: OwnSeriesDto, done: () -> Unit) =
        change("专栏未能删除", done, afterSuccess = {
            loadSeries(reset = true, afterWrite = true)
        }) {
            api.deleteSeries(series.id).bodyOrFail()
            _state.update { it.copy(series = it.series?.filterNot { row -> row.id == series.id }) }
        }

    internal fun addChapter(series: OwnSeriesDto, post: PostItemDto, done: () -> Unit) {
        if (series.items.any { it.postId == post.id }) return
        change("文章未能添加到专栏", done) {
            api.addChapter(series.id, SeriesChapterId(post.id)).bodyOrFail()
            updateSeries(series.id) { it.copy(items = it.items + OwnChapterDto(post.id, post.title)) }
        }
    }

    internal fun removeChapter(series: OwnSeriesDto, chapter: OwnChapterDto, done: () -> Unit) =
        change("章节未能移出", done) {
            api.removeChapter(series.id, chapter.postId).bodyOrFail()
            updateSeries(series.id) { it.copy(items = it.items.filterNot { item -> item.postId == chapter.postId }) }
        }

    internal fun moveChapter(series: OwnSeriesDto, from: Int, to: Int) {
        val updated = reorderedChapter(series.items, from, to) ?: return
        change("目录未能排序", onConflict = { loadSeries(reset = true, afterWrite = true) }) {
            api.reorderChapters(
                series.id,
                SeriesOrder(postIds = updated.map(OwnChapterDto::postId), expected = series.items.map(OwnChapterDto::postId))
            ).bodyOrFail()
            updateSeries(series.id) { it.copy(items = updated) }
        }
    }

    internal fun clearActionError() = _state.update { it.copy(actionError = null) }

    private fun relabelFolder(source: String, destination: String, rename: Boolean = false) = _state.update { state ->
        val sourceCount = state.folders?.firstOrNull { it.name == source }?.count ?: 0
        state.copy(
            posts = state.posts?.map { if (it.collectionGroupName == source) it.copy(collectionGroupName = destination) else it },
            folders = if (rename) state.folders?.map { if (it.name == source) it.copy(name = destination) else it }
            else state.folders?.filterNot { it.name == source }?.map {
                if (it.name == destination) it.copy(count = it.count + sourceCount) else it
            },
        )
    }

    private fun updateSeries(id: String, transform: (OwnSeriesDto) -> OwnSeriesDto) =
        _state.update { it.copy(series = it.series?.map { row -> if (row.id == id) transform(row) else row }) }

    private fun change(
        fallback: String,
        done: () -> Unit = {},
        afterSuccess: () -> Unit = {},
        onConflict: () -> Unit = {},
        block: suspend () -> Unit,
    ) {
        val current = _state.value
        if (!live() || current.saving || current.loadingCollections || current.loadingSeries) return
        _state.update { it.copy(saving = true, actionError = null) }
        viewModelScope.launch {
            try {
                block()
                if (!live()) return@launch
                collectionsReadAt = null
                afterSuccess()
                done()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (err: Exception) {
                if (!live()) return@launch
                val failure = err as? ShelfHttpError
                _state.update { it.copy(actionError = failure?.detail ?: "${fallback}，请重试。") }
                if (failure?.code == 409) onConflict()
            } finally {
                if (live()) {
                    _state.update { it.copy(saving = false) }
                    val now = _state.value
                    if (externalCollectionRefresh && !now.loadingCollections && (now.posts != null || now.folders != null))
                        refreshCollections()
                }
            }
        }
    }

    private fun <T> Response<T>.bodyOrFail(): T {
        if (!live()) throw CancellationException("Account changed")
        if (isSuccessful) body()?.let { return it }
        val detail = errorBody()?.use { body ->
            try {
                (json.parseToJsonElement(body.string()) as? JsonObject)?.get("detail")
                    ?.let { it as? JsonPrimitive }?.takeIf { it.isString }?.contentOrNull?.take(120)
            } catch (_: Exception) {
                null
            }
        }
        throw ShelfHttpError(code(), detail)
    }

    private suspend fun <T> capture(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (e: Exception) {
        Result.failure(e)
    }

    private class ShelfHttpError(val code: Int, val detail: String?) : Exception()
}
