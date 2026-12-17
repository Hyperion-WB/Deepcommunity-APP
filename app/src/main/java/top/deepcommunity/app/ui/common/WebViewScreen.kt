package top.deepcommunity.app.ui.common

import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import android.annotation.SuppressLint
import android.content.Context
import top.deepcommunity.app.core.navigation.LocalExternalLinks
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.api.AuthApi
import javax.inject.Inject
import kotlin.coroutines.resume

@HiltViewModel
class WebViewAuthViewModel @Inject constructor(
    private val authApi: AuthApi,
    private val tokenManager: TokenManager
) : ViewModel() {
    suspend fun validatedAccessToken(): String? {
        if (!tokenManager.isLoggedIn.value) return null
        // The native authenticator already knows how to renew a stale app session.
        val verified = authApi.getCurrentUser()
        if (verified.code() == 401 || verified.code() == 403) return null
        check(verified.isSuccessful && verified.body() != null)
        return tokenManager.getAccessToken()?.takeIf(WebFallbackPolicy::isShortSession)
    }
}

private suspend fun removeLegacyWebRefreshCookie() {
    suspendCancellableCoroutine<Unit> { continuation ->
        CookieManager.getInstance().setCookie(
            Constants.BASE_URL + "api/auth/",
            "refresh_token=; Path=/api/auth; Max-Age=0; Secure; HttpOnly; SameSite=Lax"
        ) {
            if (continuation.isActive) continuation.resume(Unit)
        }
    }
}

private fun safeBrowserOpen(context: Context, raw: String): Boolean {
    val target = WebFallbackPolicy.external(raw) ?: return false
    return runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target.toString())).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        })
    }.isSuccess
}

private fun WebView.hasWebsiteBackHistory(): Boolean {
    val history = copyBackForwardList()
    if (history.currentIndex < 1) return false
    val previous = history.getItemAtIndex(history.currentIndex - 1)?.url ?: return false
    return WebFallbackPolicy.firstParty(previous) != null
}

private fun WebView.backWithinWebsite(): Boolean {
    if (!hasWebsiteBackHistory()) return false
    goBack()
    return true
}

private fun WebView.openWithAppSession(target: String, token: String) {
    // The bootstrap is app-owned HTML, not a page read from the network. It shares the exact
    // site's DOM storage, then replaces itself. Credentials are never in the URL/referrer.
    fun jsString(value: String) = JSONObject.quote(value).replace("<", "\\u003c")
    val html = """
        <!doctype html><meta name="referrer" content="no-referrer">
        <script>
        try {
          localStorage.removeItem("refresh_token");
          localStorage.setItem("access_token", ${jsString(token)});
        } finally {
          location.replace(${jsString(target)});
        }
        </script>
    """.trimIndent()
    loadDataWithBaseURL(WebFallbackPolicy.bootstrapUrl, html, "text/html", "UTF-8", WebFallbackPolicy.bootstrapUrl)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewScreen(
    url: String,
    title: String,
    onBackClick: () -> Unit,
    authViewModel: WebViewAuthViewModel = hiltViewModel()
) {
    val externalLink by rememberUpdatedState(LocalExternalLinks.current)
    val context = LocalContext.current
    val first = remember(url) { WebFallbackPolicy.firstParty(url)?.toString() }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canReturnWithinWebsite by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var generation by remember { mutableIntStateOf(0) }
    var rendererLost by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var currentTarget by remember(first) { mutableStateOf(first) }
    var chooser by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        chooser?.onReceiveValue(uris.takeIf { it.isNotEmpty() }?.toTypedArray())
        chooser = null
    }

    fun back() {
        if (webView?.backWithinWebsite() != true) onBackClick()
    }

    // Keep browser history first. At the website root, let NavHost
    // animate/scrub the real previous in-app destination instead.
    BackHandler(enabled = canReturnWithinWebsite && webView != null && !rendererLost) { back() }
    LaunchedEffect(webView, first, retry) {
        val view = webView ?: return@LaunchedEffect
        val target = currentTarget ?: return@LaunchedEffect
        view.stopLoading()
        loading = true
        error = null
        progress = 0
        try {
            val token = authViewModel.validatedAccessToken()
            if (token == null) {
                error = "APP 登录已失效，请返回登录后再打开网页。"
                return@LaunchedEffect
            }
            check(withTimeoutOrNull(2500) { removeLegacyWebRefreshCookie(); true } == true)
            view.openWithAppSession(target, token)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "暂时无法连接社区。请检查网络后重试。"
        } finally {
            if (error != null) loading = false
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        GlassBox(shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassBackButton(onClick = { back() }, label = "返回 APP")
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("社区网页 · deepcommunity.top", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                GlassIconButton(onClick = { retry++ }, enabled = first != null && (!loading || error != null)) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "重新连接网页会话")
                }
                GlassIconButton(onClick = {
                    if (currentTarget?.let { safeBrowserOpen(context, it) } != true) error = "未找到可以打开此网页的浏览器。"
                }, enabled = currentTarget != null) {
                    Icon(Icons.Outlined.OpenInBrowser, contentDescription = "在系统浏览器打开（可能需要登录）")
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (first != null && !rendererLost) key(generation) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                allowFileAccess = false
                                allowContentAccess = false
                                javaScriptCanOpenWindowsAutomatically = false
                                setSupportMultipleWindows(false)
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    val target = request.url.toString()
                                    if (!request.isForMainFrame) return false
                                    if (WebFallbackPolicy.firstParty(target) != null) return false
                                    if (request.hasGesture()) {
                                        externalLink(target, false)
                                    }
                                    return true
                                }
                                override fun onPageStarted(view: WebView, address: String, favicon: Bitmap?) {
                                    if (address == WebFallbackPolicy.bootstrapUrl) return
                                    val trusted = WebFallbackPolicy.firstParty(address)
                                    if (trusted == null) {
                                        view.stopLoading()
                                        loading = false
                                        error = "已停止非社区网页的自动跳转。"
                                        return
                                    }
                                    currentTarget = trusted.toString()
                                    loading = true
                                }
                                override fun doUpdateVisitedHistory(view: WebView, address: String, isReload: Boolean) {
                                    WebFallbackPolicy.firstParty(address)?.let { currentTarget = it.toString() }
                                    canReturnWithinWebsite = view.hasWebsiteBackHistory()
                                }
                                override fun onPageFinished(view: WebView, address: String) {
                                    if (WebFallbackPolicy.firstParty(address) != null) loading = false
                                    canReturnWithinWebsite = view.hasWebsiteBackHistory()
                                }
                                override fun onReceivedError(view: WebView, request: WebResourceRequest, issue: WebResourceError) {
                                    if (request.isForMainFrame) {
                                        loading = false
                                        error = "网页未能加载，请检查网络后重试。"
                                    }
                                }
                                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                                    if (request.isForMainFrame && response.statusCode >= 400) {
                                        loading = false
                                        error = "社区网页暂时不可用（${response.statusCode}）。"
                                    }
                                }
                                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                                    canReturnWithinWebsite = false
                                    loading = false
                                    rendererLost = true
                                    error = "网页进程已关闭，请重新连接。"
                                    return true
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView, value: Int) { progress = value }
                                override fun onShowFileChooser(
                                    view: WebView,
                                    callback: ValueCallback<Array<Uri>>,
                                    params: FileChooserParams
                                ): Boolean {
                                    if (view.url?.let(WebFallbackPolicy::firstParty) == null) return false
                                    chooser?.onReceiveValue(null)
                                    chooser = callback
                                    picker.launch("image/*")
                                    return true
                                }
                            }
                            canReturnWithinWebsite = false
                            webView = this
                        }
                    },
                    onRelease = { view ->
                        chooser?.onReceiveValue(null)
                        chooser = null
                        view.stopLoading()
                        view.destroy()
                        if (webView === view) {
                            canReturnWithinWebsite = false
                            webView = null
                        }
                    }
                )
            }
            if (loading && error == null) {
                GlassBox(Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                    shape = top.deepcommunity.app.core.designsystem.theme.DeepCorners.Pill) {
                    GlassProgress(Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        progress = progress.takeIf { it in 1..100 }?.let { it / 100f })
                }
            }
            val problem = error ?: if (first == null) "此链接无法在社区网页内打开。" else null
            if (problem != null) {
                Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Text(problem, style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(onClick = onBackClick) { Text("返回 APP") }
                        if (first != null) Button(onClick = { generation++; retry++; rendererLost = false; error = null; loading = true }) { Text("重新连接") }
                        else if (WebFallbackPolicy.external(url) != null) TextButton(onClick = { safeBrowserOpen(context, url) }) { Text("用浏览器打开") }
                    }
                }
            }
        }
    }
}
