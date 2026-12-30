package top.deepcommunity.app.ui.blessings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.Response
import retrofit2.Retrofit
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.AuthRepository
import java.util.UUID
import javax.inject.Inject

data class BlessingUi(
    val active: BlessingActive? = null, val events: List<BlessingEvent> = emptyList(),
    val event: BlessingEvent? = null, val wishes: List<BlessingWish> = emptyList(),
    val moreEvents: Boolean = false, val before: Long? = null, val busy: Boolean = false,
    val message: String? = null, val owner: String? = null, val eventSaved: Int = 0,
)

@HiltViewModel class BlessingViewModel @Inject constructor(
    retrofit: Retrofit, private val token: TokenManager, private val auth: AuthRepository, private val saved: SavedStateHandle
) : ViewModel() {
    private val api = retrofit.create(BlessingApi::class.java)
    private val state = MutableStateFlow(BlessingUi(owner = auth.getSavedUser()?.id))
    val ui = state.asStateFlow()
    private var generation = token.chatSessionGeneration.value
    private var polling = false
    init {
        viewModelScope.launch {
            token.chatSessionGeneration.collect { next ->
                if (generation != next) {
                    generation = next
                    state.value = BlessingUi(owner = auth.getSavedUser()?.id)
                    polling = false
                }
            }
        }
    }
    private fun current(s: EditorSession) = token.isLoggedIn.value && token.chatSessionGeneration.value == s.generation
    private fun <T> requireValue(response: Response<T>): T {
        if (response.isSuccessful) return response.body() ?: error("未返回数据")
        val text = response.errorBody()?.use { runCatching { org.json.JSONObject(it.string()).optString("detail").take(160) }.getOrNull() }
        throw IllegalStateException(text?.takeIf { it.isNotBlank() } ?: "请求失败 (${response.code()})")
    }
    fun refreshActive() {
        if (polling || !token.isLoggedIn.value) return
        polling = true
        val session = EditorSession(token.chatSessionGeneration.value)
        viewModelScope.launch {
            try {
                val data = requireValue(api.active(session))
                if (current(session)) state.value = state.value.copy(active = data.copy(wishes = visibleWishes(data.wishes)), owner = auth.getSavedUser()?.id)
            } catch (e: CancellationException) { throw e } catch (_: Exception) {
                // The optional banner must not interrupt the main app.
            } finally { if (current(session)) polling = false }
        }
    }
    fun expire(id: String) {
        val active = state.value.active ?: return
        if (active.event?.id == id) state.value = state.value.copy(active = active.copy(event = null, wishes = emptyList()))
    }
    private fun request(block: suspend (EditorSession) -> Unit) {
        if (state.value.busy || !token.isLoggedIn.value) return
        val owner = EditorSession(token.chatSessionGeneration.value)
        state.value = state.value.copy(busy = true, message = null)
        viewModelScope.launch {
            try { block(owner) } catch (e: CancellationException) { throw e }
            catch (e: Exception) { if (current(owner)) state.value = state.value.copy(message = e.message?.take(180) ?: "网络不稳定，请刷新重试") }
            finally { if (current(owner)) state.value = state.value.copy(busy = false) }
        }
    }
    fun events(admin: Boolean = false, more: Boolean = false) {
        if (more && !state.value.moreEvents) return
        val offset = if (more) state.value.events.size else 0
        request { owner ->
            val result = requireValue(if (admin) api.admin(owner, offset) else api.history(owner, offset))
            if (current(owner)) state.value = state.value.copy(events = (if (more) state.value.events + result.items else result.items).distinctBy { it.id },
                moreEvents = result.hasMore, event = null, wishes = emptyList(), before = null)
        }
    }
    fun board(id: String, more: Boolean = false, admin: Boolean = false) {
        val cursor = if (more) state.value.before ?: return else null
        request { owner ->
            val r = requireValue(if (admin) api.adminWishes(owner, id, cursor) else api.wishes(owner, id, cursor))
            if (current(owner)) {
                val event = r.event ?: state.value.events.find { it.id == id } ?: state.value.event?.takeIf { it.id == id }
                val rows = if (more) state.value.wishes + r.items else r.items
                state.value = state.value.copy(event = event, wishes = if (admin) rows.distinctBy { it.id } else visibleWishes(rows), before = r.nextBefore)
            }
        }
    }
    fun send(event: BlessingEvent, content: String? = null) {
        if (!event.active || !event.allowWishes || (content == null && event.quickWishes.isEmpty())) return
        val normalized = content?.trim()
        if (normalized != null && (normalized.isEmpty() || normalized.length > 100)) return
        val user = auth.getSavedUser()?.id ?: return
        val key = "wish:$user:${event.id}"
        val fingerprint = normalized ?: "[quick]"
        val oldId = saved.get<String>("$key-id")
        val oldText = saved.get<String>("$key-content")
        // Preserve a bounded request ID across rotation/uncertain delivery.
        // Require confirmation of the original payload before changing it.
        if (oldId != null && oldText != fingerprint) {
            state.value = state.value.copy(message = "上一条祝福尚未确认，请重试原内容")
            return
        }
        if (state.value.busy) return
        val id = oldId ?: UUID.randomUUID().toString()
        saved["$key-id"] = id; saved["$key-content"] = fingerprint
        request { owner ->
            val response = if (normalized == null) api.quick(owner, event.id, BlessingQuickWish(id))
                else api.wish(owner, event.id, BlessingCreateWish(normalized, id))
            if (!current(owner)) return@request
            if (!response.isSuccessful && response.code() in setOf(400, 401, 403, 404, 409, 422, 429)) {
                // A definite validation/rate response did not accept the write.
                saved.remove<String>("$key-id"); saved.remove<String>("$key-content")
            }
            val wish = requireValue(response)
            saved.remove<String>("$key-id"); saved.remove<String>("$key-content")
            val before = state.value
            state.value = before.copy(
                active = before.active?.let { active ->
                    if (active.event?.id == event.id && !wish.hidden) active.copy(wishes = visibleWishes(listOf(wish) + active.wishes).take(8)) else active
                },
                wishes = if (before.event?.id == event.id && !wish.hidden) visibleWishes(listOf(wish) + before.wishes) else before.wishes,
                message = if (wish.hidden) "祝福已记录" else "祝福已送达"
            )
        }
    }
    fun save(event: BlessingEvent?, input: BlessingEventInput) {
        request { owner ->
            val result = requireValue(if (event == null) api.create(owner, input) else api.update(owner, event.id, input))
            if (current(owner)) state.value = state.value.copy(events = (listOf(result) + state.value.events).distinctBy { it.id },
                eventSaved = state.value.eventSaved + 1, message = "横幅设置已保存")
        }
    }
    fun moderate(eventId: String, wish: BlessingWish) {
        request { owner ->
            val reply = requireValue(api.moderate(owner, eventId, wish.id, BlessingModeration(!wish.hidden)))
            if (current(owner)) state.value = state.value.copy(wishes = state.value.wishes.map { if (it.id == reply.id) it.copy(hidden = reply.hidden) else it },
                message = if (reply.hidden) "留言已隐藏" else "留言已恢复")
        }
    }
}
