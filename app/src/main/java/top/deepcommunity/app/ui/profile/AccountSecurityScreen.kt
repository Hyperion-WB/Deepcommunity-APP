package top.deepcommunity.app.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.delay
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.component.communityCanvas

private enum class SecurityAction { Password, Email, Deactivate }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountSecurityScreen(
    onBack: () -> Unit,
    onSignedOut: (String) -> Unit,
    viewModel: AccountSecurityViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val session by viewModel.generation.collectAsState()
    var action by remember(session) { mutableStateOf<SecurityAction?>(null) }
    var old by remember(action, session) { mutableStateOf("") }
    var password by remember(action, session) { mutableStateOf("") }
    var repeated by remember(action, session) { mutableStateOf("") }
    var newEmail by remember(action, session) { mutableStateOf("") }
    var code by remember(action, session) { mutableStateOf("") }
    var deleteConfirmed by remember(action, session) { mutableStateOf(false) }
    var seconds by remember(state.cooldownUntil) { mutableLongStateOf(0L) }
    LaunchedEffect(session) { if (!viewModel.state.value.signedOut) viewModel.reload() }
    LaunchedEffect(state.signedOut) {
        if (state.signedOut) onSignedOut(state.message.orEmpty())
    }
    LaunchedEffect(state.cooldownUntil) {
        do {
            seconds = ((state.cooldownUntil - android.os.SystemClock.elapsedRealtime() + 999L)
                .coerceAtLeast(0L)) / 1000L
            if (seconds > 0) delay(500L)
        } while (seconds > 0)
    }

    BackHandler(enabled = state.working) { }
    Column(Modifier.fillMaxSize().communityCanvas().statusBarsPadding().featheredVerticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassBackButton(onClick = onBack, enabled = !state.working)
            Text("账号安全", style = MaterialTheme.typography.headlineSmall)
        }
        if (state.working && action == null) GlassProgress()
        val identity = state.identity
        if (identity == null && !state.working) {
            Text(state.message ?: "账号信息未加载", color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = viewModel::reload) { Text("重试") }
        } else if (identity != null) {
            Text("@${identity.username}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("邮箱：${identity.email ?: "未绑定"}", Modifier.padding(vertical = 5.dp))
            TextButton(onClick = { action = SecurityAction.Password },
                enabled = !state.working && !identity.externalAccount) { Text("修改登录密码") }
            if (identity.externalAccount) Text("第三方登录账号请在 GitHub 或 Gitee 管理登录密码。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { action = SecurityAction.Email }, enabled = !state.working) { Text("绑定或更换邮箱") }
            if (canSelfDeactivate(identity.role)) {
                TextButton(onClick = { action = SecurityAction.Deactivate }, enabled = !state.working) {
                    Text("注销账号", color = MaterialTheme.colorScheme.error)
                }
            } else {
                Text("管理账号不支持自助注销。", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    val current = action
    if (current != null) {
        GlassBottomSheet(onDismissRequest = { if (!state.working) action = null }, dragHandle = null) {
            Column(
                Modifier.fillMaxWidth().featheredVerticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(when (current) {
                    SecurityAction.Password -> "修改登录密码"
                    SecurityAction.Email -> "绑定或更换邮箱"
                    SecurityAction.Deactivate -> "注销账号"
                }, style = MaterialTheme.typography.titleLarge)
                if (state.working) GlassProgress()
                when (current) {
                    SecurityAction.Password -> {
                        SecuritySecretField("原密码", old, { old = it }, !state.working)
                        SecuritySecretField("新密码", password, { password = it }, !state.working)
                        SecuritySecretField("再输入一次新密码", repeated, { repeated = it }, !state.working)
                        Text("改密成功后需重新登录。", style = MaterialTheme.typography.bodySmall)
                        TextButton(enabled = !state.working,
                            onClick = { viewModel.changePassword(old, password, repeated) }) { Text("保存并重新登录") }
                    }
                    SecurityAction.Email -> {
                        OutlinedTextField(newEmail, {
                            if (it != newEmail) code = ""
                            newEmail = it.take(254)
                        }, modifier = Modifier.fillMaxWidth(), enabled = !state.working,
                            label = { Text("新邮箱") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                        TextButton(enabled = !state.working && seconds == 0L && validSecurityEmail(newEmail.trim()),
                            onClick = { viewModel.sendEmailCode(newEmail) }) {
                            Text(if (seconds == 0L) "发送验证码" else "${seconds} 秒后可重发")
                        }
                        OutlinedTextField(code, { code = it.filter { c -> c in '0'..'9' }.take(6) },
                            modifier = Modifier.fillMaxWidth(), enabled = !state.working,
                            label = { Text("邮箱验证码") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                        TextButton(enabled = !state.working && mayBindSecurityEmail(newEmail.trim(), code, state.sentTo),
                            onClick = { viewModel.bindEmail(newEmail, code) }) { Text("验证并更新邮箱") }
                    }
                    SecurityAction.Deactivate -> {
                        Text("发起注销会退出所有设备并隐藏已发内容。有 10 天可联系超级管理员恢复，到期会永久删除，不能找回。",
                            style = MaterialTheme.typography.bodyMedium)
                        val external = state.identity?.externalAccount == true
                        if (external) OutlinedTextField(old, { old = it.take(64); deleteConfirmed = false },
                            modifier = Modifier.fillMaxWidth(), label = { Text("输入自己的用户名") },
                            singleLine = true, enabled = !state.working)
                        else SecuritySecretField("输入登录密码", old, { old = it; deleteConfirmed = false }, !state.working)
                        if (deleteConfirmed) Text("确认后将立即发起注销，请核对这是你要注销的账号。",
                            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        TextButton(
                            enabled = !state.working && mayDeactivateSecurityAccount(old, state.identity?.username.orEmpty(), external),
                            onClick = { if (deleteConfirmed) viewModel.deactivate(old) else deleteConfirmed = true }
                        ) { Text(if (deleteConfirmed) "确认注销账号" else "继续确认", color = MaterialTheme.colorScheme.error) }
                    }
                }
                state.message?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = if (state.error)
                        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { action = null }, enabled = !state.working) { Text("关闭") }
            }
        }
    }
}

@Composable
private fun SecuritySecretField(label: String, text: String, onChange: (String) -> Unit, enabled: Boolean) {
    OutlinedTextField(text, { onChange(it.take(128)) }, modifier = Modifier.fillMaxWidth(), enabled = enabled,
        label = { Text(label) }, visualTransformation = PasswordVisualTransformation(), singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
}
