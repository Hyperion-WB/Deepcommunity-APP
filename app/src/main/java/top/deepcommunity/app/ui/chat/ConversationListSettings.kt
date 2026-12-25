package top.deepcommunity.app.ui.chat

import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PUT
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.AuthRepository

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ConversationSettingsEntryPoint {
    fun conversationSettings(): ConversationListSettings
}

internal data class ConversationListPreferences(
    val session: Long? = null,
    val privatePins: Set<String> = emptySet(),
    val groupPins: Set<String> = emptySet(),
    val mutes: ConversationMutes? = null,
    val muteLoading: Boolean = false
) {
    fun isPinned(key: ConversationKey) = key.id in
        (if (key.kind == ConversationKind.GROUP) groupPins else privatePins)
}

@Serializable
internal data class MuteLists(val groups: List<String>, val convs: List<String>) {
    fun asPolicy() = ConversationMutes(groups, convs)
}

@Serializable
internal data class MuteSaved(val ok: Boolean)

internal interface ConversationMuteApi {
    @GET("api/users/me/muted")
    suspend fun get(@Header("Authorization") bearer: String): Response<MuteLists>

    @PUT("api/users/me/muted")
    suspend fun put(@Header("Authorization") bearer: String, @Body body: MuteLists): Response<MuteSaved>
}

@Singleton
class ConversationListSettings @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tokens: TokenManager,
    private val auth: AuthRepository,
    retrofit: Retrofit,
    client: OkHttpClient
) {
    private val api = retrofit.newBuilder().client(
        client.newBuilder()
            .apply { interceptors().clear() }
            .cookieJar(CookieJar.NO_COOKIES)
            .authenticator(Authenticator.NONE)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    ).build().create(ConversationMuteApi::class.java)
    // Whole-list writes must stay tied to the captured account, even if the
    // app's usual authenticator would retry with a new login. This private API
    // uses an explicit bearer; a 401 is shown as a failure, not a crossed write.
    private val pins = context.getSharedPreferences("conversation_list_pins", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val writes = Mutex()
    private val _state = MutableStateFlow(ConversationListPreferences())
    internal val state = _state.asStateFlow()
    val generation get() = tokens.chatSessionGeneration
    val signedIn get() = tokens.isLoggedIn
    private var owner: Account? = null
    private var lastFetch = -1L

    private data class Account(val id: String, val generation: Long)
    // Not a data class: avoid putting auth material in a debug string.
    private class Credentials(val account: Account, val bearer: String)

    private fun credentials(): Credentials? {
        val generation = tokens.chatSessionGeneration.value
        if (!tokens.isLoggedIn.value) return null
        val id = auth.getSavedUser()?.id?.takeIf { it.isNotBlank() } ?: return null
        val token = tokens.getAccessToken()?.takeIf { it.isNotBlank() } ?: return null
        if (generation != tokens.chatSessionGeneration.value || !tokens.isLoggedIn.value) return null
        return Credentials(Account(id, generation), "Bearer " + token)
    }

    private fun isCurrent(account: Account) = tokens.isLoggedIn.value &&
        tokens.chatSessionGeneration.value == account.generation

    private fun pinKey(account: Account, kind: ConversationKind) = kind.name + ":" + account.id

    private fun activate(account: Account?) {
        if (owner == account) return
        owner = account
        lastFetch = -1L
        _state.value = if (account == null) ConversationListPreferences() else ConversationListPreferences(
            session = account.generation,
            privatePins = pins.getStringSet(pinKey(account, ConversationKind.DIRECT), null)?.toSet().orEmpty(),
            groupPins = pins.getStringSet(pinKey(account, ConversationKind.GROUP), null)?.toSet().orEmpty()
        )
    }

    fun refresh(force: Boolean = false) {
        val auth = credentials()
        activate(auth?.account)
        if (auth == null || _state.value.muteLoading) return
        if (!force && lastFetch >= 0 && SystemClock.elapsedRealtime() - lastFetch < 30_000) return
        _state.value = _state.value.copy(muteLoading = true)
        scope.launch {
            try {
                writes.withLock {
                    if (!isCurrent(auth.account)) return@withLock
                    api.get(auth.bearer).bodyIfSuccessful()?.asPolicy()?.let { updateMuteState(auth.account, it) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Pinning works offline. A later action can retry the cloud read.
            } finally {
                if (owner == auth.account) _state.value = _state.value.copy(muteLoading = false)
            }
        }
    }

    internal fun setPinned(key: ConversationKey, enabled: Boolean) {
        val auth = credentials() ?: return toast("暂时无法读取当前账号")
        activate(auth.account)
        if (!isCurrent(auth.account)) return
        val state = _state.value
        val group = key.kind == ConversationKind.GROUP
        val existing = if (group) state.groupPins else state.privatePins
        val updated = if (enabled) existing + key.id else existing - key.id
        if (updated == existing) return
        pins.edit().putStringSet(pinKey(auth.account, key.kind), updated).apply()
        _state.value = if (group) state.copy(groupPins = updated) else state.copy(privatePins = updated)
    }

    internal fun setMuted(key: ConversationKey, enabled: Boolean) {
        val auth = credentials() ?: return toast("暂时无法读取当前账号")
        activate(auth.account)
        if (_state.value.muteLoading) return
        _state.value = _state.value.copy(muteLoading = true)
        scope.launch {
            try {
                writes.withLock {
                    if (!isCurrent(auth.account)) return@withLock
                    val latest = api.get(auth.bearer).bodyIfSuccessful()?.asPolicy()
                        ?: return@withLock failed(auth.account)
                    if (!isCurrent(auth.account)) return@withLock
                    val changed = latest.change(key, enabled)
                    if (changed == null) {
                        updateMuteState(auth.account, latest)
                        toast("每类最多设置 100 个免打扰会话")
                        return@withLock
                    }
                    if (changed != latest) {
                        val current = credentials()?.takeIf { it.account == auth.account } ?: return@withLock
                        // A timeout can happen after the server accepted a write. Do not
                        // blindly repeat the whole-list PUT or keep a stale mute marker.
                        // Reconcile once against the same authenticated account.
                        val saved = try {
                            api.put(current.bearer, MuteLists(changed.groups, changed.convs))
                                .bodyIfSuccessful()?.ok == true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) { false }
                        if (!saved) {
                            val verified = credentials()?.takeIf { it.account == auth.account }?.let { check ->
                                try {
                                    api.get(check.bearer).bodyIfSuccessful()?.asPolicy()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) { null }
                            }
                            if (verified != null) {
                                updateMuteState(auth.account, verified)
                                if (verified.contains(key) != enabled) failed(auth.account)
                            } else if (isCurrent(auth.account)) {
                                lastFetch = -1L
                                toast("免打扰状态未确认，请刷新后再修改")
                            }
                            return@withLock
                        }
                    }
                    updateMuteState(auth.account, changed)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed(auth.account)
            } finally {
                if (owner == auth.account) _state.value = _state.value.copy(muteLoading = false)
            }
        }
    }

    private fun updateMuteState(account: Account, mutes: ConversationMutes) {
        if (owner != account || !isCurrent(account)) return
        lastFetch = SystemClock.elapsedRealtime()
        _state.value = _state.value.copy(mutes = mutes)
    }

    private fun failed(account: Account) {
        if (isCurrent(account)) toast("免打扰设置未保存，请重试")
    }

    private fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    private fun <T> Response<T>.bodyIfSuccessful(): T? {
        if (!isSuccessful) {
            errorBody()?.close()
            return null
        }
        return body()
    }
}
