package top.deepcommunity.app.ui.stickers

import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.StickerItemDto
import top.deepcommunity.app.data.model.StickerListResponse
import top.deepcommunity.app.data.model.safeStickers
import top.deepcommunity.app.data.repository.PersonalStickerRepository
import top.deepcommunity.app.data.repository.StickerOwner
import java.util.concurrent.TimeUnit

internal data class ShelfState(
    val catalog: StickerListResponse? = null,
    val pending: String? = null,
    val error: String? = null,
    val stale: Boolean = false,
    val addedId: String? = null
) {
    val canManage get() = !stale && catalog != null && pending == null
    val full get() = catalog != null && catalog.used >= catalog.limit

    fun added(item: StickerItemDto): ShelfState {
        val current = catalog ?: return ShelfState()
        val safe = listOf(item).safeStickers().singleOrNull()
            ?: return copy(pending = null, error = "图片信息异常，请刷新表情列表", stale = true)
        val unique = current.items.filterNot { it.id == safe.id }
        val used = current.used + if (unique.size == current.items.size) 1 else 0
        return ShelfState(current.copy(items = listOf(safe) + unique, used = used), addedId = safe.id)
    }

    fun removed(id: String): ShelfState {
        val current = catalog ?: return ShelfState()
        val items = current.items.filterNot { it.id == id }
        val used = current.used - (current.items.size - items.size)
        return ShelfState(current.copy(items = items, used = used.coerceAtLeast(items.size)))
    }
}

/** Shared by private chat, group chat and the article editor. Only the screen
 * owns its snapshot; an in-flight mine request never races a write. */
internal class StickerShelf(private val repo: PersonalStickerRepository, private val scope: CoroutineScope) {
    private val owner = repo.owner()
    private val mutable = MutableStateFlow(ShelfState())
    val state = mutable.asStateFlow()
    private var revision = -1L
    private var fetchedAt = 0L

    init {
        scope.launch {
            repo.generation.collect {
                if (owner == null || it != owner.generation) accountChanged()
            }
        }
    }

    private fun accountChanged() {
        mutable.value = ShelfState(error = "账号已变化，请重新打开", stale = true)
    }

    fun load(force: Boolean = false) {
        val current = mutable.value
        if (current.pending != null) return
        if (owner == null || owner != repo.owner()) return accountChanged()
        val startRev = repo.revision
        if (!force && current.catalog != null && !current.stale &&
            startRev == revision && System.nanoTime() - fetchedAt < TimeUnit.SECONDS.toNanos(45)) return
        mutable.value = current.copy(pending = "正在同步", error = null, addedId = null)
        scope.launch {
            val response = repo.mine(owner)
            if (owner != repo.owner()) return@launch accountChanged()
            when (response) {
                is Resource.Success -> {
                    val catalog = response.data
                    revision = startRev
                    fetchedAt = System.nanoTime()
                    mutable.value = ShelfState(catalog.copy(items = catalog.items.safeStickers(),
                        used = maxOf(catalog.used, catalog.items.size)))
                }
                is Resource.Error -> mutable.value = current.copy(error = response.message, stale = true)
                Resource.Loading -> Unit
            }
        }
    }

    fun upload(uri: Uri) {
        val current = mutable.value
        if (!current.canManage || current.full) return
        write("正在添加", { repo.upload(it, uri) }, { current.added(it) })
    }

    fun remove(id: String) {
        val current = mutable.value
        if (!current.canManage || current.catalog?.items?.none { it.id == id } != false) return
        write("正在移除", { repo.remove(it, id) }, { current.removed(id) })
    }

    fun collect(url: String, report: (String) -> Unit) {
        val current = mutable.value
        if (current.pending != null) return report("上一项表情操作尚未完成")
        write("正在收藏", { repo.collect(it, url) }, { current.added(it) }, report)
    }

    fun consumed(id: String) {
        if (mutable.value.addedId == id) mutable.value = mutable.value.copy(addedId = null)
    }

    fun showError(message: String) {
        mutable.value = mutable.value.copy(error = message)
    }

    private fun <T> write(
        status: String, request: suspend (StickerOwner) -> Resource<T>,
        apply: (T) -> ShelfState, report: ((String) -> Unit)? = null
    ) {
        val previous = mutable.value
        if (previous.pending != null) return
        if (owner == null || owner != repo.owner()) return accountChanged()
        val startRev = repo.revision
        // Lock synchronously before launching, so rapid double taps are inert.
        mutable.value = previous.copy(pending = status, error = null, addedId = null)
        scope.launch {
            val result = request(owner)
            if (owner != repo.owner()) return@launch accountChanged()
            when (result) {
                is Resource.Success -> {
                    if (revision == startRev && repo.revision == startRev + 1) revision = startRev + 1
                    val next = apply(result.data)
                    mutable.value = next
                    report?.invoke(next.error ?: "已收藏到「我的表情」")
                }
                is Resource.Error -> {
                    // A lost response doesn't imply a failed upload. Require a
                    // fresh list before another attempt, never issue a second POST.
                    val uncertain = result.code == null || result.code == 404 || result.code >= 500
                    mutable.value = previous.copy(error = result.message, stale = previous.stale || uncertain)
                    report?.invoke(result.message)
                }
                Resource.Loading -> Unit
            }
        }
    }
}
