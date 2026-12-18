package top.deepcommunity.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.component.GlassSearchField
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.AuthRepository

@HiltViewModel
class AdminGroupDirectoryViewModel @Inject constructor(
    retrofit: Retrofit,
    client: OkHttpClient,
    private val tokens: TokenManager,
    private val auth: AuthRepository,
) : ViewModel() {
    internal val generation = tokens.chatSessionGeneration
    private val api = retrofit.newBuilder().client(client.newBuilder()
        .apply { interceptors().clear(); networkInterceptors().clear() }
        .cookieJar(CookieJar.NO_COOKIES).authenticator(Authenticator.NONE)
        .proxyAuthenticator(Authenticator.NONE).retryOnConnectionFailure(false)
        .followRedirects(false).followSslRedirects(false).build())
        .build().create(AdminGroupDirectoryApi::class.java)

    internal suspend fun load(stamp: Long): AdminGroupDirectoryLoad {
        val owner = auth.getSavedUser()?.id ?: return AdminGroupDirectoryLoad.Denied
        val token = tokens.getAccessToken()?.takeIf(String::isNotBlank) ?: return AdminGroupDirectoryLoad.Denied
        return loadAdminGroupDirectory(api, AdminMemberSession(owner, stamp, "Bearer $token")) {
            stamp == generation.value && tokens.isLoggedIn.value && auth.getSavedUser()?.id == owner
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdminGroupDirectorySheet(
    onDismiss: () -> Unit,
    onOpen: ((String) -> Unit)? = null,
    model: AdminGroupDirectoryViewModel = hiltViewModel(),
) {
    val generation by model.generation.collectAsState()
    var attempt by remember(generation) { mutableIntStateOf(0) }
    var state by remember(generation) { mutableStateOf<AdminGroupDirectoryLoad>(AdminGroupDirectoryLoad.Loading) }
    var query by remember(generation) { mutableStateOf("") }
    LaunchedEffect(generation, attempt) {
        state = AdminGroupDirectoryLoad.Loading
        state = model.load(generation)
    }
    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("全部群聊", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
            when (val current = state) {
                AdminGroupDirectoryLoad.Loading -> GlassProgress()
                AdminGroupDirectoryLoad.Denied -> Text("当前账号未通过超级管理员权限验证。")
                AdminGroupDirectoryLoad.Failed -> {
                    Text("暂时无法读取群聊目录。")
                    TextButton(onClick = { attempt++ }) { Text("重试") }
                }
                is AdminGroupDirectoryLoad.Ready -> {
                    Text("仅显示群资料。未加入的群不能从这里进入会话、查看消息或成员名单。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    GlassSearchField(query, { query = it.take(64) }, hint = "搜索群名称", modifier = Modifier.fillMaxWidth())
                    val filtered = remember(current.rooms, query) {
                        current.rooms.filter { it.name.contains(query.trim(), ignoreCase = true) }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("显示 ${filtered.size} / ${current.rooms.size} 个群", Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { attempt++ }) { Text("重新验证并刷新") }
                    }
                    if (filtered.isEmpty()) Text(if (query.isBlank()) "暂时没有群聊。" else "没有匹配的群聊。")
                    FeatheredLazyColumn(Modifier.heightIn(max = 390.dp), contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { it.id }) { row ->
                            AdminGlassCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(row.name, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.titleSmall)
                                        Text((if (row.public) "公开群" else "私密群") + " · " +
                                            (if (row.member) "已加入" else "未加入") + " · ${row.members.coerceAtLeast(0)} 人",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (row.canOpenConversation && onOpen != null) TextButton(onClick = { onOpen(row.id) }) { Text("进入") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
