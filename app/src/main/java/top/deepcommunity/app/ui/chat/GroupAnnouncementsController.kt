package top.deepcommunity.app.ui.chat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.ChatMutationReceipt
import top.deepcommunity.app.data.model.GroupAnnouncement

internal data class GroupAnnouncementState(
    val items: List<GroupAnnouncement> = emptyList(),
    val loaded: Boolean = false,
    val loading: Boolean = false,
    val pending: String? = null,
    val error: String? = null,
    val publishDraft: String = ""
) {
    val pinned: GroupAnnouncement? get() = pinnedGroupAnnouncement(items)
}

internal interface GroupAnnouncementsGateway {
    val events: Flow<String>
    fun list(roomId: String): Flow<Resource<List<GroupAnnouncement>>>
    suspend fun markRead(roomId: String, id: String): Boolean
    fun publish(roomId: String, text: String): Flow<Resource<GroupAnnouncement>>
    fun delete(roomId: String, id: String): Flow<Resource<ChatMutationReceipt>>
}

/** A view-scoped observer over the existing socket; not another connection
 * and not a polling job. The authoritative GET also covers reconnect/resume. */
internal class GroupAnnouncementsController(
    private val roomId: String,
    private val gateway: GroupAnnouncementsGateway,
    private val scope: CoroutineScope
) {
    private val mutable = MutableStateFlow(GroupAnnouncementState())
    val state = mutable.asStateFlow()
    private var revision = 0L
    private var needsRefresh = false

    suspend fun watch() {
        refresh()
        gateway.events.collect { raw ->
            if (announcementRoomFromFrame(raw) == roomId) {
                revision++
                refresh()
            }
        }
    }

    fun refresh() {
        if (mutable.value.loading) {
            needsRefresh = true
            return
        }
        val started = revision
        mutable.update { it.copy(loading = true, error = null) }
        scope.launch {
            try {
                when (val result = gateway.list(roomId).last()) {
                    is Resource.Success -> {
                        if (revision == started) mutable.update {
                            it.copy(items = result.data.filter { item -> item.roomId == null || item.roomId == roomId }
                                .distinctBy { item -> item.id }, loaded = true)
                        }
                    }
                    is Resource.Error -> {
                        if (revision == started) mutable.update { it.copy(error = result.message) }
                    }
                    is Resource.Loading -> Unit
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.update { it.copy(error = "群公告暂时无法加载") } }
            finally {
                mutable.update { it.copy(loading = false) }
                val again = needsRefresh
                needsRefresh = false
                if (again) refresh()
            }
        }
    }

    fun markRead(id: String) {
        if (mutable.value.items.none { it.id == id && !it.isRead }) return
        mutate(id) {
            if (!gateway.markRead(roomId, id)) return@mutate "未能标为已读，请重试"
            settle { it.copy(items = updateAnnouncementRead(it.items, id)) }
            null
        }
    }

    fun editDraft(text: String) {
        if (mutable.value.pending != "publish") mutable.update {
            it.copy(publishDraft = text.take(ANNOUNCEMENT_LIMIT), error = null)
        }
    }

    fun publish(allowed: Boolean, onPublished: () -> Unit) {
        if (!allowed) return
        val body = normalizeAnnouncementDraft(mutable.value.publishDraft) ?: return
        mutate("publish") {
            when (val result = gateway.publish(roomId, body).last()) {
                is Resource.Success -> {
                    val row = result.data
                    if (row.roomId != null && row.roomId != roomId) "公告响应不匹配，请刷新核对"
                    else {
                        settle { it.copy(items = prependAnnouncement(it.items, row), publishDraft = "") }
                        onPublished()
                        null
                    }
                }
                is Resource.Error -> result.message
                is Resource.Loading -> "公告发布失败，请重试"
            }
        }
    }

    fun delete(id: String, allowed: Boolean) {
        if (!allowed || mutable.value.items.none { it.id == id }) return
        mutate(id) {
            when (val result = gateway.delete(roomId, id).last()) {
                is Resource.Success -> {
                    if (!result.data.ok) "未删除，请刷新核对"
                    else {
                        settle { it.copy(items = it.items.filterNot { row -> row.id == id }) }
                        null
                    }
                }
                is Resource.Error -> result.message
                is Resource.Loading -> "公告删除失败，请重试"
            }
        }
    }

    private fun settle(transform: (GroupAnnouncementState) -> GroupAnnouncementState) {
        revision++
        mutable.update(transform)
        // If a GET overlaps the mutation, don't let its old snapshot restore an
        // unread/deleted row. Its successor will reconcile any other changes.
        if (mutable.value.loading) needsRefresh = true
    }

    private fun mutate(key: String, action: suspend () -> String?) {
        if (mutable.value.pending != null) return
        mutable.update { it.copy(pending = key, error = null) }
        scope.launch {
            try {
                action()?.let { message -> mutable.update { it.copy(error = message) } }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.update { it.copy(error = "操作失败，请重试") } }
            finally { mutable.update { it.copy(pending = null) } }
        }
    }
}
