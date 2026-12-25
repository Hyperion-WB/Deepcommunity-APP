package top.deepcommunity.app.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import top.deepcommunity.app.core.common.adaptiveInlineFits
import top.deepcommunity.app.core.common.adaptiveDialogScrollAll
import top.deepcommunity.app.core.common.adaptiveDialogSpacing
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import top.deepcommunity.app.core.designsystem.theme.DeepCorners

@Composable
internal fun RegistrationDialog(
    onDismiss: () -> Unit,
    onOpenRules: () -> Unit,
    onRegistered: (username: String, password: String) -> Unit,
    viewModel: RegistrationViewModel = hiltViewModel()
) {
    val ui by viewModel.state.collectAsState()
    LaunchedEffect(viewModel) { viewModel.open() }
    LaunchedEffect(ui.accountCreated) {
        viewModel.consumeAccount()?.let { (username, password) -> onRegistered(username, password) }
    }
    val blocking = ui.busy == RegistrationBusy.Sending || ui.busy == RegistrationBusy.Submitting
    val dismiss = {
        if (!blocking) {
            viewModel.close()
            onDismiss()
        }
    }
    val config = ui.emailConfig
    var showTerms by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Dialog(onDismissRequest = dismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false, dismissOnClickOutside = false, dismissOnBackPress = !blocking
    )) {
        Surface(
            shape = DeepCorners.Panel,
            tonalElevation = 5.dp,
            color = colors.surface,
            modifier = Modifier.imePadding().padding(12.dp).widthIn(max = 480.dp).fillMaxWidth().fillMaxHeight(.92f)
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth().fillMaxHeight()) {
            val font = LocalDensity.current.fontScale
            val availableWidth = maxWidth.value
            val spacing = adaptiveDialogSpacing(availableWidth, font)
            val allScroll = adaptiveDialogScrollAll(maxHeight.value, font)
            val scroll = rememberScrollState()
            Column(Modifier.fillMaxWidth().fillMaxHeight()
                .then(if (allScroll) Modifier.verticalScroll(scroll) else Modifier)
                .padding(spacing.panelDp.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val header: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier) {
                        Text("注册通行证", style = MaterialTheme.typography.headlineSmall)
                        Text("创建你的深度社区账号", color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (adaptiveInlineFits(availableWidth - 2f * spacing.panelDp, font, labelDp = 150f, fixedDp = 96f)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        header(Modifier.weight(1f))
                        TextButton(onClick = dismiss, enabled = !blocking) { Text("返回登录") }
                    }
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        header(Modifier.fillMaxWidth())
                        TextButton(onClick = dismiss, enabled = !blocking, modifier = Modifier.align(Alignment.End)) { Text("返回登录") }
                    }
                }
                Column(
                    if (allScroll) Modifier.fillMaxWidth() else Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RegistrationField("用户名", ui.username, viewModel::username, ui.mutable,
                        KeyboardType.Text)
                    RegistrationField("邮箱", ui.email, viewModel::email, ui.mutable,
                        KeyboardType.Email)
                    RegistrationField("密码", ui.password, viewModel::password, ui.mutable,
                        KeyboardType.Password, password = true)
                    RegistrationField("再次输入密码", ui.confirmation, viewModel::confirmation, ui.mutable,
                        KeyboardType.Password, password = true)
                    Text("密码须为 8～64 位且包含字母和数字，可以包含英文符号，不能包含空格、中文或账号资料。",
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    RegistrationField("邀请码（选填）", ui.inviteCode, viewModel::invite, ui.mutable,
                        KeyboardType.Text)

                    if (config == null) {
                        if (ui.busy == RegistrationBusy.Loading) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text("正在获取本站验证设置…")
                            }
                        } else {
                            TextButton(onClick = viewModel::loadConfig, enabled = ui.mutable) {
                                Text("重新获取验证设置")
                            }
                        }
                    } else {
                        Surface(shape = DeepCorners.Control, color = colors.surfaceVariant.copy(alpha = .42f)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Text("站内图形验证", style = MaterialTheme.typography.titleSmall)
                                if (ui.hasProof) {
                                    Text("已验证。邮箱验证码剩余 ${ui.proofSeconds / 60} 分 ${ui.proofSeconds % 60} 秒。",
                                        color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                } else {
                                    val bitmap = ui.image
                                    Box(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) {
                                        when {
                                            bitmap != null -> Image(
                                                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                                                contentDescription = "图形验证码图片",
                                                modifier = Modifier.fillMaxWidth(),
                                                contentScale = ContentScale.Fit
                                            )
                                            ui.busy == RegistrationBusy.Challenge || ui.busy == RegistrationBusy.Loading ->
                                                CircularProgressIndicator(Modifier.size(25.dp))
                                            else -> Text("点击换一张获取验证码", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(if (ui.challengeSeconds > 0) "剩余 ${ui.challengeSeconds} 秒" else "需要新的图形验证码",
                                            modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant)
                                        TextButton(onClick = viewModel::refreshCaptcha, enabled = ui.mutable) { Text("换一张") }
                                    }
                                    RegistrationField("输入图中 5 位字符", ui.answer, viewModel::answer,
                                        ui.mutable && ui.image != null, KeyboardType.Ascii)
                                }
                                if (config.configured) {
                                    Text(if (config.required) "需要验证邮箱：完成图形验证码后获取邮件。" else "邮箱验证可选，也可直接完成图形验证后注册。",
                                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                                        val field: @Composable (Modifier) -> Unit = { modifier ->
                                            Box(modifier) { RegistrationField("6 位邮箱验证码", ui.emailCode, viewModel::code,
                                                ui.mutable && ui.hasProof, KeyboardType.Number) }
                                        }
                                        val send: @Composable (Modifier) -> Unit = { modifier ->
                                            TextButton(
                                                enabled = ui.mutable && ui.cooldownSeconds == 0 &&
                                                    (ui.hasProof || (ui.image != null && ui.answer.length == 5)),
                                                onClick = if (ui.hasProof) viewModel::prepareResend else viewModel::sendCode,
                                                modifier = modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text(when {
                                                    ui.cooldownSeconds > 0 -> "${ui.cooldownSeconds}s"
                                                    ui.hasProof -> "重新获取"
                                                    else -> "发送验证码"
                                                })
                                            }
                                        }
                                        if (adaptiveInlineFits(maxWidth.value, LocalDensity.current.fontScale, labelDp = 166f, fixedDp = 60f)) {
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                field(Modifier.weight(1f)); send(Modifier)
                                            }
                                        } else {
                                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                field(Modifier.fillMaxWidth()); send(Modifier.align(Alignment.End))
                                            }
                                        }
                                    }
                                } else {
                                    Text("本站暂未配置邮件服务，图形验证通过后即可注册。",
                                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = ui.agreed, onCheckedChange = viewModel::agreed, enabled = ui.mutable)
                        Column(Modifier.weight(1f)) {
                            Text("我已阅读并同意社区公约、服务协议及隐私政策",
                                style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { showTerms = !showTerms }, enabled = ui.mutable) {
                                Text(if (showTerms) "收起社区公约与隐私说明" else "展开社区公约与隐私说明")
                            }
                        }
                    }
                    if (showTerms) {
                        Surface(shape = DeepCorners.Control, color = colors.surfaceVariant.copy(alpha = .35f)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("社区公约与平台服务协议 · v4.2", style = MaterialTheme.typography.titleSmall)
                                Text("理性分享技术，尊重其他成员，禁止辱骂、歧视、广告、刷帖和作弊。作者保留原创内容署名权与版权，可依社区规则管理自己的作品。",
                                    style = MaterialTheme.typography.bodySmall)
                                Text("内容须遵守法律法规，不得泄露他人隐私、商业秘密或侵犯知识产权。社区的注册公约说明密码以不可逆加盐算法储存，并承诺不向第三方商业机构转售个人资料及交流动态。",
                                    style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = onOpenRules, enabled = ui.mutable) { Text("打开网站查看完整社区规范") }
                            }
                        }
                    }
                    ui.notice?.let { Text(it, color = colors.primary, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                }
                ui.error?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                Button(
                    onClick = viewModel::register,
                    enabled = config != null && ui.mutable && ui.agreed,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = DeepCorners.Control
                ) {
                    if (ui.busy == RegistrationBusy.Submitting) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp,
                            color = colors.onPrimary)
                        Text("  正在注册…")
                    } else Text("注册并登录")
                }
            }
            }
        }
    }
}

@Composable
private fun RegistrationField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    keyboard: KeyboardType,
    password: Boolean = false
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        modifier = Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        shape = DeepCorners.Control,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Next),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None
    )
}
