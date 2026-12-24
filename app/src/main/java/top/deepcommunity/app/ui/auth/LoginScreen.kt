package top.deepcommunity.app.ui.auth

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.delay
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.R
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.designsystem.component.DockBackdrop
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassChassis
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.component.dockSource
import top.deepcommunity.app.core.designsystem.component.rememberDockBackdrop
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    var showQrLogin by rememberSaveable { mutableStateOf(false) }
    var showRegistration by rememberSaveable { mutableStateOf(false) }
    fun openSystemBrowser(url: String): Boolean {
        return try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
            true
        } catch (_: ActivityNotFoundException) { false }
        catch (_: SecurityException) { false }
    }

    LaunchedEffect(key1 = true) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is LoginEvent.LoginSuccess -> onLoginSuccess()
                is LoginEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    LaunchedEffect(uiState.browserLaunch) {
        val url = uiState.browserLaunch ?: return@LaunchedEffect
        if (viewModel.consumeBrowserLaunch(url)) {
            keyboardController?.hide()
            if (!openSystemBrowser(url)) viewModel.onBrowserUnavailable()
        }
    }

    if (showQrLogin) {
        AppQrLoginDialog(
            onDismiss = { showQrLogin = false },
            onLoggedIn = { response ->
                showQrLogin = false
                viewModel.completeExternalLogin(response)
            }
        )
    }

    if (showRegistration) {
        RegistrationDialog(
            onDismiss = { showRegistration = false },
            onOpenRules = {
                if (!openSystemBrowser(Constants.BASE_URL + "?tab=rules")) viewModel.onBrowserUnavailable()
            },
            onRegistered = { username, password ->
                showRegistration = false
                viewModel.onUsernameOrEmailChange(username)
                viewModel.onPasswordChange(password)
                viewModel.login()
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().communityCanvas()
                .padding(paddingValues).consumeWindowInsets(paddingValues).imePadding(),
            contentAlignment = Alignment.Center
        ) {
            val density = LocalDensity.current
            val metrics = loginLayout(maxWidth.value, maxHeight.value, density.fontScale)
            val scroll = rememberScrollState()
            // A single hardware/battery capability check, shared with the small emblem.
            val emblemScene = if (Build.VERSION.SDK_INT >= 33) rememberDockBackdrop() else null
            val stationary = WindowInsets.ime.getBottom(density) == 0 && !scroll.isScrollInProgress
            var parked by remember { mutableStateOf(false) }
            LaunchedEffect(stationary) {
                parked = false
                if (stationary) {
                    delay(LoginOpticsSettleMs)
                    parked = true
                }
            }
            val optics = loginOpticsBudget(Build.VERSION.SDK_INT, emblemScene != null, stationary && parked,
                uiState.providers.isNotEmpty(), uiState.appQrAvailable,
                !uiState.isLoading && uiState.awaitingBrowser == null)
            Column(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth()
                    .featheredVerticalScroll(scroll)
                    .padding(horizontal = metrics.edgeDp.dp, vertical = metrics.gapDp.dp),
                verticalArrangement = Arrangement.spacedBy(metrics.gapDp.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LoginBrand(metrics, emblemScene.takeIf { optics.emblem })
                LoginPasswordCard(
                    state = uiState,
                    compact = metrics.compact,
                    panePadding = metrics.paneDp,
                    sampled = optics.primary,
                    onUsername = viewModel::onUsernameOrEmailChange,
                    onPassword = viewModel::onPasswordChange,
                    onToggle = viewModel::togglePasswordVisibility,
                    onSubmit = { keyboardController?.hide(); viewModel.login() }
                )
                if (uiState.providers.isNotEmpty() || uiState.appQrAvailable || uiState.awaitingBrowser != null) {
                    LoginAlternatives(
                        state = uiState,
                        sameRow = metrics.providerRow,
                        panePadding = metrics.paneDp,
                        optics = optics,
                        onProvider = { viewModel.startOAuth(it, context.packageName) },
                        onQr = { keyboardController?.hide(); showQrLogin = true },
                        onCancel = viewModel::cancelBrowserLogin
                    )
                }
                TextButton(
                    onClick = { keyboardController?.hide(); showRegistration = true },
                    enabled = !uiState.isLoading && uiState.awaitingBrowser == null && !showQrLogin,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("没有账号？注册通行证", textAlign = TextAlign.Center) }
                TextButton(
                    onClick = {
                        if (!openSystemBrowser(Constants.BASE_URL)) viewModel.onBrowserUnavailable()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("打开社区网站 · 找回密码", textAlign = TextAlign.Center) }
            }
        }
    }
}

@Composable
private fun LoginBrand(metrics: LoginLayout, scene: DockBackdrop?) {
    val colors = MaterialTheme.colorScheme
    val brandText: @Composable (Boolean) -> Unit = { centered ->
        val alignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
        val paragraph = if (centered) TextAlign.Center else TextAlign.Start
        Column(horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("深度社区", style = MaterialTheme.typography.headlineMedium, color = colors.onBackground,
                modifier = Modifier.semantics { heading() }, textAlign = paragraph)
            Text("登录后继续浏览与交流", style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant, textAlign = paragraph)
        }
    }
    if (metrics.stackBrand) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            LoginBrandGlass(compact = true, scene = scene)
            brandText(true)
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LoginBrandGlass(metrics.compact, scene)
            Box(Modifier.weight(1f)) { brandText(false) }
        }
    }
}

@Composable
private fun LoginBrandGlass(compact: Boolean, scene: DockBackdrop?) {
    val palette = DeepTheme.extended
    val colors = MaterialTheme.colorScheme
    // The mark records only its own small graphic, like each chosen action.
    val diameter = if (compact) 50.dp else 58.dp
    Box(Modifier.size(width = diameter + 12.dp, height = diameter + 4.dp)) {
        Box(Modifier.matchParentSize().dockSource(scene).drawWithCache {
            if (size.width <= 0f || size.height <= 0f) return@drawWithCache onDrawBehind { }
            val dark = palette.dark
            val tint = if (palette.canvasGlow != Color.Unspecified) palette.canvasGlow else
                lerp(colors.surface, colors.primary, if (dark) .25f else .18f)
            val side = if (palette.canvasAmbient != Color.Unspecified) palette.canvasAmbient else colors.surfaceVariant
            val warm = Brush.radialGradient(
                listOf(tint.copy(alpha = .92f), tint.copy(alpha = .08f), Color.Transparent),
                center = Offset(size.width * .29f, size.height * .42f), radius = size.width * .64f
            )
            val cool = Brush.radialGradient(
                listOf(side.copy(alpha = .78f), Color.Transparent),
                center = Offset(size.width * .76f, size.height * .70f), radius = size.width * .59f
            )
            onDrawBehind {
                drawRect(cool)
                drawRect(warm)
            }
        })
        Box(Modifier.size(diameter).align(Alignment.BottomCenter), contentAlignment = Alignment.Center) {
            GlassChassis(Modifier.matchParentSize(), GlassPlane.Search, backdrop = scene)
            Icon(painterResource(R.drawable.ic_launcher_foreground), null,
                modifier = Modifier.size(diameter + 4.dp), tint = colors.onSurface)
        }
    }
}

@Composable
private fun LoginPasswordCard(
    state: LoginUiState, compact: Boolean, panePadding: Int, sampled: Boolean,
    onUsername: (String) -> Unit, onPassword: (String) -> Unit,
    onToggle: () -> Unit, onSubmit: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.primary,
        unfocusedBorderColor = colors.onSurface.copy(alpha = if (DeepTheme.extended.dark) .44f else .49f),
        focusedTextColor = colors.onSurface,
        focusedContainerColor = colors.surface.copy(alpha = .72f),
        unfocusedContainerColor = colors.surface.copy(alpha = .43f),
        unfocusedTextColor = colors.onSurface,
        unfocusedLabelColor = colors.onSurfaceVariant
    )
    GlassBox(shape = DeepCorners.Panel, modifier = Modifier.fillMaxWidth(), elevation = if (compact) 2.dp else 5.dp) {
        Column(
            Modifier.fillMaxWidth().padding(panePadding.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 12.dp)
        ) {
            Text("账号密码", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() })
            OutlinedTextField(
                value = state.usernameOrEmail, onValueChange = onUsername, modifier = Modifier.fillMaxWidth(),
                label = { Text("用户名或邮箱") },
                leadingIcon = { Icon(Icons.Outlined.Person, null, tint = colors.onSurfaceVariant) },
                singleLine = true, shape = DeepCorners.Control, colors = fieldColors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
            )
            OutlinedTextField(
                value = state.password, onValueChange = onPassword, modifier = Modifier.fillMaxWidth(),
                label = { Text("密码") },
                leadingIcon = { Icon(Icons.Outlined.Lock, null, tint = colors.onSurfaceVariant) },
                trailingIcon = {
                    GlassIconButton(onClick = onToggle) {
                        Icon(
                            if (state.isPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (state.isPasswordVisible) "隐藏密码" else "显示密码",
                            modifier = Modifier.size(21.dp)
                        )
                    }
                },
                singleLine = true, shape = DeepCorners.Control, colors = fieldColors,
                visualTransformation = if (state.isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmit() })
            )
            AnimatedVisibility(state.errorMessage != null, enter = fadeIn(), exit = fadeOut()) {
                // Error colors remain semantic and do not inherit the chosen accent.
                val ink = if (DeepTheme.extended.dark) Color(0xFFFFB4AD) else Color(0xFF9C211B)
                Row(
                    Modifier.fillMaxWidth().background(ink.copy(alpha = .08f), DeepCorners.Control)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(17.dp), tint = ink)
                    Text(state.errorMessage.orEmpty(), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall, color = ink)
                }
            }
            LoginSubmitButton(busy = state.isLoading, sampled = sampled, onClick = onSubmit)
        }
    }
}

@Composable
private fun LoginAlternatives(
    state: LoginUiState, sameRow: Boolean, panePadding: Int, optics: LoginOpticsBudget,
    onProvider: (LoginProvider) -> Unit, onQr: () -> Unit, onCancel: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val providers = LoginProvider.entries.filter { it in state.providers }
    val enabled = !state.isLoading && state.awaitingBrowser == null
    GlassBox(modifier = Modifier.fillMaxWidth(), shape = DeepCorners.Panel) {
        Column(Modifier.fillMaxWidth().padding(panePadding.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("其他登录方式", style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() })
            if (sameRow && providers.size > 1) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    providers.forEachIndexed { index, provider ->
                        val focal = index == 0 && optics.alternate == LoginAlternativeLens.FirstProvider
                        LoginProviderButton(provider, enabled, focal, focal && optics.alternateSampled,
                            Modifier.weight(1f)) { onProvider(provider) }
                    }
                }
            } else {
                providers.forEachIndexed { index, provider ->
                    val focal = index == 0 && optics.alternate == LoginAlternativeLens.FirstProvider
                    LoginProviderButton(provider, enabled, focal, focal && optics.alternateSampled,
                        Modifier.fillMaxWidth()) { onProvider(provider) }
                }
            }
            if (state.appQrAvailable) {
                LoginGlassAction(
                    onClick = onQr, enabled = enabled, modifier = Modifier.fillMaxWidth(), focal = true,
                    sampled = optics.alternateSampled && optics.alternate == LoginAlternativeLens.WebsiteQr
                ) {
                    Icon(Icons.Outlined.QrCode2, null, Modifier.padding(end = 8.dp).size(18.dp))
                    Text("用已登录的网页版扫码", textAlign = TextAlign.Center)
                }
            }
            state.awaitingBrowser?.let { provider ->
                Column(
                    Modifier.fillMaxWidth().background(colors.primaryContainer, DeepCorners.Control)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    Text("正在等待 ${provider.label} 授权", style = MaterialTheme.typography.labelLarge,
                        color = colors.onPrimaryContainer)
                    Text("完成后，在浏览器点击「返回社区 App」。", style = MaterialTheme.typography.bodySmall,
                        color = colors.onPrimaryContainer)
                    TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) {
                        Text("取消授权")
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginProviderButton(
    provider: LoginProvider, enabled: Boolean, focal: Boolean, sampled: Boolean,
    modifier: Modifier, onClick: () -> Unit,
) {
    LoginGlassAction(onClick = onClick, enabled = enabled, modifier = modifier, focal = focal, sampled = sampled) {
        Text("${provider.label} 登录", Modifier.weight(1f))
        Icon(Icons.Outlined.OpenInNew, null, Modifier.padding(start = 6.dp).size(16.dp))
    }
}
