package top.deepcommunity.app.ui.profile

import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassSwitch
import top.deepcommunity.app.data.api.AuthApi
import top.deepcommunity.app.data.api.UserApi
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.core.network.TokenManager
import javax.inject.Inject

// Unknown fields stay unavailable. Neither stale defaults nor an unchanged
// toggle can overwrite a preference the user set from another client.
internal data class ProfileOptions(
    val hideFavorites: Boolean?, val dndEnabled: Boolean?, val hideIpLocation: Boolean? = null,
    val hideFollowing: Boolean? = null, val hideFollowers: Boolean? = null,
    val hideOnlineStatus: Boolean? = null
) {
    fun changesFrom(saved: ProfileOptions): Map<String, Boolean> = buildMap {
        if (saved.hideFavorites != null && hideFavorites != null && hideFavorites != saved.hideFavorites)
            put("hide_favorites", hideFavorites)
        if (saved.dndEnabled != null && dndEnabled != null && dndEnabled != saved.dndEnabled)
            put("dnd_enabled", dndEnabled)
        if (saved.hideIpLocation != null && hideIpLocation != null && hideIpLocation != saved.hideIpLocation)
            put("hide_ip_location", hideIpLocation)
        if (saved.hideFollowing != null && hideFollowing != null && hideFollowing != saved.hideFollowing)
            put("hide_following", hideFollowing)
        if (saved.hideFollowers != null && hideFollowers != null && hideFollowers != saved.hideFollowers)
            put("hide_followers", hideFollowers)
        if (saved.hideOnlineStatus != null && hideOnlineStatus != null && hideOnlineStatus != saved.hideOnlineStatus)
            put("hide_online_status", hideOnlineStatus)
    }
}

@HiltViewModel
class ProfileOptionsViewModel @Inject constructor(private val auth: AuthApi, private val users: UserApi,
    private val tokens: TokenManager) : ViewModel() {
    internal val generation = tokens.chatSessionGeneration
    private var loadedSession: EditorSession? = null
    private fun session() = EditorSession(generation.value).takeIf { tokens.isLoggedIn.value }

    internal suspend fun load(): ProfileOptions {
        val owner = session() ?: error("Session unavailable")
        loadedSession = null
        val reply = auth.getCurrentUser()
        val me = reply.body()?.takeIf { reply.isSuccessful } ?: error("Profile unavailable")
        check(session() == owner)
        val options = ProfileOptions(me.hideFavorites, me.dndEnabled, me.hideIpLocation,
            me.hideFollowing, me.hideFollowers, me.hideOnlineStatus)
        check(listOf(options.hideFavorites, options.dndEnabled, options.hideIpLocation,
            options.hideFollowing, options.hideFollowers, options.hideOnlineStatus).any { it != null })
        loadedSession = owner
        return options
    }

    internal suspend fun save(changes: Map<String, Boolean>) {
        val owner = loadedSession ?: error("Settings unavailable")
        check(changes.isNotEmpty() && session() == owner)
        val reply = users.saveProfileOptions(owner, changes)
        reply.body()?.close()
        reply.errorBody()?.close()
        check(reply.isSuccessful && session() == owner)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyDndBottomSheet(
    onDismissRequest: () -> Unit,
    viewModel: ProfileOptionsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf<ProfileOptions?>(null) }
    var draft by remember { mutableStateOf<ProfileOptions?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val generation by viewModel.generation.collectAsState()
    LaunchedEffect(attempt, generation) {
        saved = null
        draft = null
        error = null
        try {
            val result = viewModel.load()
            saved = result
            draft = result
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { error = "未能获取当前设置，请重试。" }
    }
    GlassBottomSheet(
        onDismissRequest = { if (!saving) onDismissRequest() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().featheredVerticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("隐私与免打扰", style = MaterialTheme.typography.titleLarge)
            val original = saved
            val options = draft
            if (original == null || options == null) {
                if (error == null) GlassProgress(Modifier.fillMaxWidth())
                else TextButton(onClick = { attempt++ }) { Text("重新加载") }
            } else {
                options.hideFavorites?.let { hidden ->
                    ProfileSwitch("隐藏个人收藏", "其他人无法查看你的收藏列表。", hidden, !saving) {
                        draft = options.copy(hideFavorites = it)
                    }
                }
                options.hideIpLocation?.let { hidden ->
                    ProfileSwitch("隐藏 IP 归属地", "其他人看不到你的 IP 归属地，也不会自动按 IP 推荐天气地区。", hidden, !saving) {
                        draft = options.copy(hideIpLocation = it)
                    }
                }
                options.hideFollowing?.let { hidden ->
                    ProfileSwitch("隐藏关注列表", "其他人无法查看你的关注列表。", hidden, !saving) {
                        draft = options.copy(hideFollowing = it)
                    }
                }
                options.hideFollowers?.let { hidden ->
                    ProfileSwitch("隐藏粉丝列表", "其他人无法查看你的粉丝列表。", hidden, !saving) {
                        draft = options.copy(hideFollowers = it)
                    }
                }
                options.hideOnlineStatus?.let { hidden ->
                    ProfileSwitch("隐藏在线状态", "其他用户不会看到你的在线状态。", hidden, !saving) {
                        draft = options.copy(hideOnlineStatus = it)
                    }
                }
                options.dndEnabled?.let { quiet ->
                    ProfileSwitch("免打扰", "定时静音时段可在「通知偏好」中单独设置。", quiet, !saving) {
                        draft = options.copy(dndEnabled = it)
                    }
                }
                val changes = options.changesFrom(original)
                DeepButton(
                    text = "保存设置",
                    isLoading = saving,
                    enabled = !saving && changes.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (saving || changes.isEmpty()) return@DeepButton
                        saving = true
                        error = null
                        scope.launch {
                            try {
                                viewModel.save(changes)
                                Toast.makeText(context, "设置已更新", Toast.LENGTH_SHORT).show()
                                onDismissRequest()
                            } catch (cancel: CancellationException) { throw cancel }
                            catch (_: Exception) { error = "保存失败，改动仍在，请重试。" }
                            finally { saving = false }
                        }
                    }
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun ProfileSwitch(title: String, hint: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GlassSwitch(checked, change, modifier = Modifier.semantics { contentDescription = title }, enabled = enabled)
    }
}
