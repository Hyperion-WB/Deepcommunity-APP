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
import javax.inject.Inject

// Unknown fields stay unavailable. Neither stale defaults nor an unchanged
// toggle can overwrite a preference the user set from another client.
internal data class ProfileOptions(val hideFavorites: Boolean?, val dndEnabled: Boolean?) {
    fun changesFrom(saved: ProfileOptions): Map<String, Boolean> = buildMap {
        if (saved.hideFavorites != null && hideFavorites != null && hideFavorites != saved.hideFavorites)
            put("hide_favorites", hideFavorites)
        if (saved.dndEnabled != null && dndEnabled != null && dndEnabled != saved.dndEnabled)
            put("dnd_enabled", dndEnabled)
    }
}

@HiltViewModel
class ProfileOptionsViewModel @Inject constructor(private val auth: AuthApi, private val users: UserApi) : ViewModel() {
    internal suspend fun load(): ProfileOptions {
        val reply = auth.getCurrentUser()
        val me = reply.body()?.takeIf { reply.isSuccessful } ?: error("Profile unavailable")
        check(me.hideFavorites != null || me.dndEnabled != null)
        return ProfileOptions(me.hideFavorites, me.dndEnabled)
    }

    internal suspend fun save(changes: Map<String, Boolean>) {
        check(changes.isNotEmpty())
        val reply = users.saveProfileOptions(changes)
        reply.body()?.close()
        reply.errorBody()?.close()
        check(reply.isSuccessful)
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
    LaunchedEffect(attempt) {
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
                options.dndEnabled?.let { quiet ->
                    ProfileSwitch("免打扰", "定时静音时段可在「通知偏好」中单独设置。", quiet, !saving) {
                        draft = options.copy(dndEnabled = it)
                    }
                }
                val changes = options.changesFrom(original)
                DeepButton(
                    text = if (saving) "保存中…" else "保存设置",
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
