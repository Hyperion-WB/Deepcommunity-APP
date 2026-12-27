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
import top.deepcommunity.app.core.common.adaptiveInlineFits
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import top.deepcommunity.app.ui.navigation.LocalTabletWindow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.LocalAutofillHighlightColor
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
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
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
    var showRecovery by rememberSaveable { mutableStateOf(false) }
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

    if (showRecovery) {
        PasswordRecoveryDialog(
            onClose = { showRecovery = false },
            openSite = { if (!openSystemBrowser(Constants.BASE_URL)) viewModel.onBrowserUnavailable() },
            onSuccess = { email ->
                viewModel.onUsernameOrEmailChange(email)
                viewModel.onPasswordChange("")
                showRecovery = false
                android.widget.Toast.makeText(context, "密码已重置，请使用新密码登录", android.widget.Toast.LENGTH_LONG).show()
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
            val availableHeight = maxHeight
            val landscape = LocalTabletWindow.current.compactLandscape && maxWidth >= 520.dp
            val formWidth = if (landscape) minOf(maxWidth.value * .62f, 460f) else minOf(maxWidth.value, 460f)
            val metrics = loginLayout(if (landscape) formWidth else maxWidth.value, maxHeight.value, density.fontScale)
            val panelWidth = formWidth - 2f * (metrics.edgeDp + metrics.paneDp)
            val inlineActions = adaptiveInlineFits(panelWidth, density.fontScale, labelDp = 244f, fixedDp = 24f)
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
            val optics = loginOpticsBudget(Build.VERSION.SDK_INT, emblemScene != null, stationary && parked && !landscape,
                uiState.providers.isNotEmpty(), uiState.appQrAvailable,
                !uiState.isLoading && uiState.awaitingBrowser == null)
            val loginForm: @Composable () -> Unit = {
                GlassBox(shape = DeepCorners.Panel, modifier = Modifier.fillMaxWidth(), elevation = 2.dp) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = metrics.paneDp.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LoginPasswordCard(
                            state = uiState,
                            compact = metrics.compact,
                            sampled = optics.primary,
                            onUsername = viewModel::onUsernameOrEmailChange,
                            onPassword = viewModel::onPasswordChange,
                            onToggle = viewModel::togglePasswordVisibility,
                            onSubmit = { keyboardController?.hide(); viewModel.login() }
                        )
                        if (uiState.providers.isNotEmpty() || uiState.appQrAvailable || uiState.awaitingBrowser != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .44f))
                            LoginAlternatives(
                                state = uiState,
                                sameRow = inlineActions,
                                optics = optics,
                                onProvider = { viewModel.startOAuth(it, context.packageName) },
                                onQr = { keyboardController?.hide(); showQrLogin = true },
                                onCancel = viewModel::cancelBrowserLogin
                            )
                        }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .44f))
                    val registrationAction: @Composable () -> Unit = {
                        TextButton(
                            onClick = { keyboardController?.hide(); showRegistration = true },
                            enabled = !uiState.isLoading && uiState.awaitingBrowser == null && !showQrLogin,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("注册通行证", textAlign = TextAlign.Center) }
                    }
                    val recoveryAction: @Composable () -> Unit = {
                        TextButton(
                            onClick = {
                                keyboardController?.hide()
                                showRecovery = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("找回密码", textAlign = TextAlign.Center) }
                    }
                    if (inlineActions) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            registrationAction()
                            recoveryAction()
                        }
                    } else {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            registrationAction()
                            recoveryAction()
                        }
                    }
                    }
                }
            }
            if (landscape) {
                Row(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(.78f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            LoginBrandGlass(compact = true, scene = null)
                            Text("深度社区", style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() },
                                textAlign = TextAlign.Center)
                            if (availableHeight >= 200.dp) Text("欢迎回来", style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                    }
                    Box(Modifier.weight(1.32f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Column(Modifier.widthIn(max = 460.dp).fillMaxWidth().featheredVerticalScroll(scroll)
                            .padding(horizontal = metrics.edgeDp.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) { loginForm() }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth()
                        .featheredVerticalScroll(scroll)
                        .padding(horizontal = metrics.edgeDp.dp, vertical = metrics.gapDp.dp),
                    verticalArrangement = Arrangement.spacedBy(metrics.gapDp.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LoginBrand(metrics, emblemScene.takeIf { optics.emblem })
                    loginForm()
                }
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
            Text("深度社区", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground,
                modifier = Modifier.semantics { heading() }, textAlign = paragraph)
            Text("欢迎回来，继续你的社区生活", style = MaterialTheme.typography.bodyMedium,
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
    state: LoginUiState, compact: Boolean, sampled: Boolean,
    onUsername: (String) -> Unit, onPassword: (String) -> Unit,
    onToggle: () -> Unit, onSubmit: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val fieldColors = TextFieldDefaults.colors(
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        focusedTextColor = colors.onSurface,
        focusedContainerColor = lerp(colors.surface, colors.primary, if (DeepTheme.extended.dark) .16f else .08f),
        unfocusedContainerColor = colors.surfaceVariant.copy(alpha = .52f),
        unfocusedTextColor = colors.onSurface,
        unfocusedLabelColor = colors.onSurfaceVariant
    )
    // Keep autofill visible, but harmonize its tint and clip to the rounded input.
    @Suppress("DEPRECATION")
    CompositionLocalProvider(LocalAutofillHighlightColor provides colors.primary.copy(alpha = .20f)) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 12.dp)
        ) {
            Text("账号登录", style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() })
            TextField(
                value = state.usernameOrEmail, onValueChange = onUsername,
                modifier = Modifier.fillMaxWidth().clip(DeepCorners.Control)
                    .semantics { contentType = ContentType.Username + ContentType.EmailAddress },
                label = { Text("用户名或邮箱") },
                leadingIcon = { Icon(Icons.Outlined.Person, null, tint = colors.onSurfaceVariant) },
                singleLine = true, shape = DeepCorners.Control, colors = fieldColors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
            )
            TextField(
                value = state.password, onValueChange = onPassword,
                modifier = Modifier.fillMaxWidth().clip(DeepCorners.Control)
                    .semantics { contentType = ContentType.Password },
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
    state: LoginUiState, sameRow: Boolean, optics: LoginOpticsBudget,
    onProvider: (LoginProvider) -> Unit, onQr: () -> Unit, onCancel: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val providers = LoginProvider.entries.filter { it in state.providers }
    val enabled = !state.isLoading && state.awaitingBrowser == null
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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

@Composable
private fun LoginProviderButton(
    provider: LoginProvider, enabled: Boolean, focal: Boolean, sampled: Boolean,
    modifier: Modifier, onClick: () -> Unit,
) {
    LoginGlassAction(onClick = onClick, enabled = enabled, modifier = modifier, focal = focal, sampled = sampled) {
        Text(provider.label, Modifier.weight(1f), textAlign = TextAlign.Center)
        Icon(Icons.Outlined.OpenInNew, null, Modifier.padding(start = 6.dp).size(16.dp))
    }
}
