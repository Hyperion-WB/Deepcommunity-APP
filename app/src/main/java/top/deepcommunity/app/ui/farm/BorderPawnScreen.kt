package top.deepcommunity.app.ui.farm

import android.annotation.SuppressLint
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlyphButton
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.ui.toolbox.ToolboxPageScaffold

@Composable
internal fun BorderPawnFarmEntry(onOpen: () -> Unit) {
    GlassBox(modifier = Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("边境当铺", style = MaterialTheme.typography.titleMedium)
                Text("像素经营 · 可离线或手动同步", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            GlyphButton(onClick = onOpen) { Text("进入") }
        }
    }
}

private const val csp = "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; connect-src 'none'; media-src 'self'; object-src 'none'; form-action 'none'; base-uri 'none'; frame-src 'none'; frame-ancestors 'none'; worker-src 'none'"

private fun denied() = WebResourceResponse(
    "text/plain", "UTF-8", 403, "Forbidden",
    mapOf("Cache-Control" to "no-store"), byteArrayOf().inputStream(),
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun BorderPawnScreen(
    active: Boolean,
    onBack: () -> Unit,
    cloud: BorderPawnCloudViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val routeActive by rememberUpdatedState(active)
    val routeBack by rememberUpdatedState(onBack)
    var checkpointAndLeave by remember { mutableStateOf<(() -> Unit)?>(null) }
    var leaving by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf<String?>(null) }
    var readyIdentity by remember { mutableStateOf<PawnCloudIdentity?>(null) }
    var bootstrapped by remember { mutableStateOf(false) }
    var syncOpen by remember { mutableStateOf(false) }
    val loggedIn by cloud.loggedIn.collectAsState()
    val generation by cloud.generation.collectAsState()
    val cloudIdentity = remember(loggedIn,generation) { cloud.identity() }
    val pageCanSync = page == BorderPawnAssetPolicy.entry
    val web = remember(context) {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.rgb(15, 20, 26))
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                blockNetworkLoads = true
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val url = request.url.toString()
                    if (BorderPawnAssetPolicy.isNativeExit(
                            url, request.method, request.isForMainFrame, request.hasGesture(), view.url,
                        )
                    ) {
                        if (routeActive) checkpointAndLeave?.invoke() ?: routeBack()
                        return true
                    }
                    return !request.isForMainFrame || BorderPawnAssetPolicy.resolve(
                        url, request.method, document = true,
                    ) == null
                }

                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                    val asset = BorderPawnAssetPolicy.resolve(
                        request.url.toString(), request.method, request.isForMainFrame,
                    ) ?: return denied()
                    val stream = try { context.assets.open(asset.path) } catch (_: java.io.IOException) { return denied() }
                    return WebResourceResponse(
                        asset.mime, if (asset.mime.startsWith("image/") || asset.mime.startsWith("audio/") ||
                            asset.mime.startsWith("font/")) null else "UTF-8",
                        200, "OK", mapOf(
                            "Content-Security-Policy" to csp,
                            "X-Content-Type-Options" to "nosniff",
                            "Cache-Control" to "no-store",
                        ), stream,
                    )
                }

                override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                    page=null
                    bootstrapped=false
                    syncOpen=false
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    page=url
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) failed = true
                }

                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, errorResponse: WebResourceResponse) {
                    if (request.isForMainFrame) failed = true
                }
            }
            loadUrl(BorderPawnAssetPolicy.entry)
        }
    }

    val syncChannel = remember(web) { PawnJsChannel(web) }
    LaunchedEffect(page,cloudIdentity,active) {
        syncOpen=false
        if(pageCanSync && active){
            val bound=syncChannel.bind(cloudIdentity)
            if(bound){
                // An existing local snapshot wins. Only recover a missing account slot after
                // WebView storage was cleared; never upload during recovery.
                if(cloudIdentity!=null) {
                    for(slot in 1..3) try {
                        if(cloud.identity()!=cloudIdentity)break
                        val recovered=cloud.readBackup(cloudIdentity,slot,"device") ?: continue
                        val local=syncChannel.snapshot(cloudIdentity,slot,false)
                        if(!local.hasProgress && recovered.hasProgress && cloud.identity()==cloudIdentity)
                            syncChannel.apply(cloudIdentity,slot,local,recovered,false)
                    }catch(e:CancellationException){throw e}
                    catch(_:Exception){/* Cloud and prior device copy remain untouched. */}
                }
                readyIdentity=cloudIdentity
                bootstrapped=true
            }else if(!bootstrapped){
                failed=true
            }
        }
    }

    DisposableEffect(web) {
        onDispose {
            web.stopLoading()
            (web.parent as? android.view.ViewGroup)?.removeView(web)
            web.destroy()
        }
    }
    DisposableEffect(web, lifecycle, active) {
        fun update() {
            if (active && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) web.onResume() else web.onPause()
        }
        val observer = LifecycleEventObserver { _, _ -> update() }
        lifecycle.addObserver(observer)
        update()
        onDispose { lifecycle.removeObserver(observer) }
    }

    fun leaveRoute() {
        if(leaving)return
        if(!pageCanSync || cloudIdentity==null || readyIdentity!=cloudIdentity || !bootstrapped){
            routeBack()
            return
        }
        leaving=true
        scope.launch {
            try {
                withTimeoutOrNull(2800) {
                    for(slot in 1..3) {
                        if(cloud.identity()!=cloudIdentity)break
                        val local=syncChannel.snapshot(cloudIdentity,slot,false)
                        if(local.hasProgress)cloud.keepBackup(cloudIdentity,slot,"device",local)
                    }
                }
            }catch(e:CancellationException){throw e}
            catch(_:Exception){/* Gameplay still persisted the local WebView copy. */}
            finally { leaving=false; if(routeActive)routeBack() }
        }
    }
    SideEffect { checkpointAndLeave=::leaveRoute }

    fun leave() {
        if (web.canGoBack()) {
            failed = false
            web.goBack()
        } else {
            leaveRoute()
        }
    }

    BackHandler(enabled = active) { leave() }
    ToolboxPageScaffold(title = "边境当铺", onBackClick = { leave() }) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                if(pageCanSync && bootstrapped && cloudIdentity!=null && readyIdentity==cloudIdentity) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=4.dp),
                        horizontalArrangement=Arrangement.SpaceBetween,
                        verticalAlignment=Alignment.CenterVertically,
                    ){
                        Text("本机进度 · 手动同步",style=MaterialTheme.typography.bodySmall)
                        GlyphButton(onClick={syncOpen=true}){Text("账号存档")}
                    }
                }
                Box(Modifier.weight(1f)) {
                    AndroidView(factory = { web }, modifier = Modifier.fillMaxSize())
                    if(!failed && (page==null || pageCanSync && (!bootstrapped || readyIdentity!=cloudIdentity))) {
                        Box(
                            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                            contentAlignment=Alignment.Center,
                        ){Text("正在打开本机账簿…")}
                    }
                }
            }
            if (syncOpen && active && bootstrapped && pageCanSync && cloudIdentity!=null && readyIdentity==cloudIdentity) {
                BorderPawnCloudPanel(cloudIdentity,syncChannel,cloud,onClose={syncOpen=false})
            }
            if (failed) {
                Column(
                    Modifier.align(Alignment.Center).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("离线游戏未能加载")
                    GlyphButton(onClick = { failed = false; web.loadUrl(BorderPawnAssetPolicy.entry) }) {
                        Text("重试")
                    }
                }
            }
        }
    }
}
