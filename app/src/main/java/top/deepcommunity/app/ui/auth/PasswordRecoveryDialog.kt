package top.deepcommunity.app.ui.auth

import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog

@HiltViewModel
class RecoveryViewModel @Inject constructor(private val repo: RegistrationRepository) : ViewModel() {
    internal suspend fun send(email: String) = repo.forgot(email)
    internal suspend fun reset(email: String, code: String, password: String) = repo.reset(email, code, password)
}

@Composable
internal fun PasswordRecoveryDialog(
    onClose: () -> Unit,
    openSite: () -> Unit,
    onSuccess: (String) -> Unit,
    vm: RecoveryViewModel = hiltViewModel()
) {
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    // Never persist verification codes or passwords in the saved instance state.
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(seconds) {
        if (seconds > 0) {
            delay(1000)
            seconds--
        }
    }
    fun submit(send: Boolean) {
        if (busy) return
        val address = registrationEmail(email)
        if (!registrationEmailValid(address)) {
            error = "请输入有效的注册邮箱"
            return
        }
        if (!send && password != confirmation) {
            error = "两次输入的密码不一致"
            return
        }
        busy = true
        error = null
        scope.launch {
            try {
                if (send) {
                    val response = vm.send(address)
                    seconds = response.cooldown.coerceIn(1, 3600)
                    notice = "如果该邮箱已注册，请查收验证码，也请检查垃圾邮件箱。"
                } else {
                    vm.reset(address, code, password)
                    onSuccess(address)
                }
            } catch (failure: RegistrationFailure) {
                error = failure.detail
                if (send) seconds = failure.retrySeconds.coerceIn(0, 3600)
            } finally {
                busy = false
            }
        }
    }
    GlassAlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("找回密码") },
        text = {
            // The glass dialog owns the bounded vertical scroll viewport. Nesting a
            // second vertical scroll here receives infinite height and crashes Compose.
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(email, { email = it.take(254); code = ""; notice = "" },
                    Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, label = { Text("注册邮箱") })
                TextButton(onClick = { submit(true) }, enabled = !busy && seconds == 0) {
                    Text(if (seconds > 0) "$seconds 秒后可重新发送" else "发送邮箱验证码")
                }
                if (notice.isNotEmpty()) Text(notice)
                OutlinedTextField(code, { code = it.filter(Char::isDigit).take(8) },
                    Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, label = { Text("邮箱验证码") })
                OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(),
                    enabled = !busy, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    label = { Text("新密码") })
                OutlinedTextField(confirmation, { confirmation = it }, Modifier.fillMaxWidth(),
                    enabled = !busy, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    label = { Text("确认新密码") })
                Text("密码需包含字母和数字，重置后所有设备需重新登录。", style = MaterialTheme.typography.bodySmall)
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = openSite) { Text("打开社区网站") }
                }
            }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !busy) { Text("取消") } },
        confirmButton = {
            TextButton(onClick = { submit(false) },
                enabled = !busy && code.length in 4..8 && password.length in 8..64 && confirmation.isNotEmpty()) {
                Text(if (busy) "请稍候…" else "重置密码")
            }
        }
    )
}
