package top.deepcommunity.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Header
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.model.UserDto
import top.deepcommunity.app.data.repository.AuthRepository
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.ui.graphics.vector.ImageVector

private interface AdminIdentityApi {
    @GET("api/auth/me") suspend fun me(@Header("Authorization") bearer: String): Response<UserDto>
}

internal enum class AdminGateStatus { Loading, Ready, Denied, Retry }

internal data class AdminGate(
    val generation: Long? = null,
    val status: AdminGateStatus = AdminGateStatus.Loading,
    val scope: MobileAdminScope? = null,
)

@HiltViewModel
class AdminAccessViewModel @Inject constructor(
    private val tokens: TokenManager,
    private val auth: AuthRepository,
    retrofit: Retrofit,
    client: OkHttpClient,
) : ViewModel() {
    internal val generation = tokens.chatSessionGeneration
    private val api = retrofit.newBuilder().client(client.newBuilder()
        .apply { interceptors().clear() }
        .cookieJar(CookieJar.NO_COOKIES).authenticator(Authenticator.NONE)
        .followRedirects(false).followSslRedirects(false).build())
        .build().create(AdminIdentityApi::class.java)
    private val _access = MutableStateFlow(AdminGate())
    internal val access = _access.asStateFlow()
    private var request: Job? = null

    internal fun verify() {
        request?.cancel()
        val gen = generation.value
        val id = auth.getSavedUser()?.id
        val accessToken = tokens.getAccessToken()?.takeIf { it.isNotBlank() }
        fun sameSession() = generation.value == gen && tokens.isLoggedIn.value && id == auth.getSavedUser()?.id
        _access.value = AdminGate(gen)
        if (id == null || accessToken == null || !sameSession()) {
            _access.value = AdminGate(gen, AdminGateStatus.Denied)
            return
        }
        request = viewModelScope.launch {
            try {
                val response = api.me("Bearer $accessToken")
                if (!sameSession()) { response.errorBody()?.close(); return@launch }
                val user = response.body()?.takeIf { response.isSuccessful && it.id == id }
                val scope = mobileAdminScope(user?.role)
                _access.value = when {
                    scope != null -> AdminGate(gen, AdminGateStatus.Ready, scope)
                    user != null || response.code() in setOf(401, 403) -> AdminGate(gen, AdminGateStatus.Denied)
                    else -> AdminGate(gen, AdminGateStatus.Retry)
                }
                response.errorBody()?.close()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (sameSession()) _access.value = AdminGate(gen, AdminGateStatus.Retry)
            }
        }
    }
}

/** Deny before composing any administrative content, even on direct navigation. */
@Composable
internal fun AdminAccessGate(
    onBack: () -> Unit,
    superOnly: Boolean = false,
    viewModel: AdminAccessViewModel = hiltViewModel(),
    content: @Composable (MobileAdminScope) -> Unit,
) {
    val generation by viewModel.generation.collectAsState()
    val snapshot by viewModel.access.collectAsState()
    LaunchedEffect(generation, viewModel) { viewModel.verify() }
    val state = snapshot.takeIf { it.generation == generation } ?: AdminGate(generation)
    if (state.status == AdminGateStatus.Ready && mobileAdminAllows(state.scope, superOnly)) {
        state.scope?.let { content(it) }
        return
    }
    Column(
        Modifier.fillMaxSize().communityCanvas().statusBarsPadding().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AdminToolbar("管理工作台", onBack)
        when (state.status) {
            AdminGateStatus.Loading -> { GlassProgress(); Text("正在验证管理权限…") }
            AdminGateStatus.Retry -> {
                Text("暂时无法验证管理权限。")
                AdminGlassAction(onClick = viewModel::verify) { Text("重试") }
            }
            AdminGateStatus.Denied, AdminGateStatus.Ready -> Text(
                if (superOnly) "此功能仅向超级管理员开放。" else "当前账号没有管理工作台权限。",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
internal fun AdminWorkspace(
    onBack: () -> Unit,
    onReports: () -> Unit,
    onModeration: () -> Unit,
    onMembers: () -> Unit,
    onFullWebsite: () -> Unit,
) {
    AdminAccessGate(onBack) { scope ->
        Column(
            Modifier.fillMaxSize().communityCanvas().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            AdminToolbar("管理工作台", onBack)
            Text(if (scope == MobileAdminScope.Super) "超级管理员" else "管理员",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("常用管理", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            AdminToolCard("举报处置", "看待办与历史，确认后处置", icon = Icons.Outlined.Flag, onClick = onReports)
            AdminToolCard("公告与内容管理",
                if (scope == MobileAdminScope.Super) "公告、操作记录与恢复工具" else "查看、发布或下线全站公告",
                icon = Icons.Outlined.Campaign, onClick = onModeration)
            if (scope == MobileAdminScope.Super) {
                Text("站点管理", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                AdminToolCard("成员管理", "查询成员与审核状态", icon = Icons.Outlined.Group, onClick = onMembers)
            }
            Text("其他工具", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            AdminToolCard("完整网页后台", "站点设置等低频操作由网页版提供", icon = Icons.Outlined.OpenInNew,
                onClick = onFullWebsite)
        }
    }
}

@Composable
private fun AdminToolbar(label: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GlassBackButton(onClick = onBack)
        Text(label, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun AdminToolCard(label: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    AdminGlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
