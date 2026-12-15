package top.deepcommunity.app.ui.admin

import top.deepcommunity.app.core.designsystem.component.GlassProgress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.CancellationException
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import top.deepcommunity.app.core.designsystem.component.communityCanvas

private enum class MobileAdminPane(val title: String) {
    Announcements("全站公告"), Restore("恢复账号"), Operations("操作日志"),
}

@Composable
internal fun MobileModerationScreen(onBack: () -> Unit, controller: MobileModerationController = hiltViewModel()) {
    var generation by remember { mutableIntStateOf(0) }
    var role by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var pane by remember { mutableStateOf(MobileAdminPane.Announcements) }
    LaunchedEffect(generation) {
        checking = true
        role = null
        error = null
        try {
            val currentRole = controller.verifiedRole()
            if (canEnterMobileModeration(currentRole)) role = currentRole
            else error = "这个账号没有站点管理权限。"
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Exception) {
            error = e.mobileAdminMessage("无法核实账号权限，请重试。")
        } finally { checking = false }
    }
    val revokeAccess = {
        role = null
        error = "管理权限已变化，请重新验证。"
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier.fillMaxSize().communityCanvas().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassBackButton(onClick = onBack, label = "返回管理工作台")
                Text("站点管理", style = MaterialTheme.typography.titleLarge)
            }
            val verified = role
            if (checking) GlassProgress(Modifier.fillMaxWidth())
            else if (verified == null) {
                error?.let { MobileAdminRetry(it, "重新验证") { generation++ } }
            } else {
                val root = canUseRootModeration(verified)
                if (root) GlassTabs(
                    tabs = MobileAdminPane.entries.map { it.title },
                    selectedIndex = pane.ordinal,
                    onSelect = { selected -> MobileAdminPane.entries.getOrNull(selected)?.let { pane = it } },
                    modifier = Modifier.fillMaxWidth(),
                )
                when (if (root) pane else MobileAdminPane.Announcements) {
                    MobileAdminPane.Announcements -> MobileAnnouncementsPane(controller, canManageSiteAnnouncements(verified), revokeAccess)
                    MobileAdminPane.Restore -> MobileRecoveryPane(controller, revokeAccess)
                    MobileAdminPane.Operations -> MobileOperationPane(controller, revokeAccess)
                }
            }
        }
    }
}

@Composable
internal fun MobileAdminHint(value: String, important: Boolean = false) {
    Text(value, style = MaterialTheme.typography.bodySmall,
        color = if (important) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun MobileAdminRetry(message: String, label: String = "重试", retry: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(message, Modifier.weight(1f), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        AdminGlassAction(onClick = retry) { Text(label) }
    }
}

@Composable
internal fun MobileAdminListRow(title: String, detail: String, onClick: (() -> Unit)? = null) {
    AdminGlassCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            MobileAdminHint(detail)
        }
    }
}
