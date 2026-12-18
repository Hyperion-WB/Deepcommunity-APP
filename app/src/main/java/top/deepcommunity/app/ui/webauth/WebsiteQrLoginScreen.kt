package top.deepcommunity.app.ui.webauth

import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Checkbox
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.theme.DeepCorners

@Composable
fun WebsiteQrLoginScreen(onBack: () -> Unit, viewModel: WebsiteQrLoginViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val stage by viewModel.state.collectAsState()
    val colors = MaterialTheme.colorScheme
    val hasCamera = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.startCamera() else viewModel.permissionDenied()
    }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::acceptPhoto)
    }
    fun close() {
        viewModel.cancel()
        onBack()
    }
    BackHandler { close() }
    val openCamera: () -> Unit = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
            viewModel.startCamera()
        else permission.launch(Manifest.permission.CAMERA)
    }
    val openPhoto: () -> Unit = {
        runCatching { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            .onFailure { viewModel.photoUnavailable() }
    }

    Box(Modifier.fillMaxSize().communityCanvas().statusBarsPadding().navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 580.dp).fillMaxWidth().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                GlassBackButton(onClick = ::close)
                Text("扫一扫登录网站", modifier = Modifier.padding(start = 6.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Column(
                Modifier.fillMaxWidth().featheredVerticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (val current = stage) {
                    WebsiteQrUiState.Start -> {
                        WebsiteQrCard("登录电脑版", "在电脑打开 $WEBSITE_QR_HOST 登录页，选择「扫码登录」，再识别屏幕上的二维码。")
                        if (hasCamera) DeepButton("打开相机", openCamera)
                        else Text("未检测到相机，可以从相册选择截图。", style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant)
                        DeepButton("从相册选截图", openPhoto, isPrimary = !hasCamera)
                        Text("只识别本站登录二维码，不打开其他链接。图片在手机上识别，不会上传。",
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    WebsiteQrUiState.Scanning -> {
                        Box(Modifier.fillMaxWidth().height(284.dp).clip(DeepCorners.Panel).background(Color(0xFF141414))) {
                            WebsiteQrCamera(viewModel::acceptCamera, viewModel::cameraUnavailable, Modifier.fillMaxSize())
                            QrGuide(Modifier.fillMaxSize())
                        }
                        Text("对准自己电脑屏幕上的登录二维码", color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium)
                        DeepButton("从相册选截图", openPhoto, isPrimary = false)
                        DeepButton("停止扫描", viewModel::cancel, isPrimary = false)
                    }
                    WebsiteQrUiState.Checking -> WebsiteQrProgress("正在读取网站的登录请求…")
                    WebsiteQrUiState.Confirming -> WebsiteQrProgress("正在确认登录…")
                    is WebsiteQrUiState.Review -> {
                        var verifiedOnMyComputer by remember(current) { mutableStateOf(false) }
                        GlassBox(modifier = Modifier.fillMaxWidth(), shape = DeepCorners.Panel) {
                            Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Text("确认登录请求", style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                                Text("网站：$WEBSITE_QR_HOST", style = MaterialTheme.typography.bodyMedium)
                                val account = if (current.nickname.isNotBlank() && current.nickname != current.username)
                                    "${current.nickname} (@${current.username})" else "@${current.username}"
                                Text("使用账号：$account", style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold)
                                Text("网站未提供电脑或浏览器信息。确认后，显示该码的网页会以此账号登录。不要确认别人发给你的二维码。",
                                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = verifiedOnMyComputer, onCheckedChange = { verifiedOnMyComputer = it })
                            Text("这是我正在操作的电脑上的二维码", style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurface)
                        }
                        DeepButton("确认登录", onClick = viewModel::confirm, enabled = verifiedOnMyComputer)
                        DeepButton("不登录", onClick = ::close, isPrimary = false)
                    }
                    WebsiteQrUiState.Confirmed -> {
                        WebsiteQrCard("已确认请求", "请回到电脑查看登录结果。", confirmed = true)
                        DeepButton("完成", ::close)
                    }
                    is WebsiteQrUiState.Failure -> {
                        val reason = current.reason
                        WebsiteQrCard(if (reason == WebsiteQrFailure.UnknownConfirmation) "确认结果未收到" else "未完成登录",
                            failureText(reason))
                        if (reason != WebsiteQrFailure.SignedOut && reason != WebsiteQrFailure.UnknownConfirmation) {
                            if (hasCamera && reason !in setOf(WebsiteQrFailure.CameraUnavailable, WebsiteQrFailure.PermissionDenied))
                                DeepButton("重新扫码", openCamera)
                            DeepButton("从相册选截图", openPhoto, isPrimary = false)
                            DeepButton("返回扫码首页", viewModel::cancel, isPrimary = false)
                        } else DeepButton("返回", ::close)
                    }
                }
            }
        }
    }
}

@Composable
private fun WebsiteQrCard(title: String, body: String, confirmed: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    GlassBox(modifier = Modifier.fillMaxWidth(), shape = DeepCorners.Panel) {
        Column(Modifier.fillMaxWidth().padding(17.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(if (confirmed) Icons.Outlined.CheckCircle else Icons.Outlined.QrCodeScanner,
                contentDescription = null, tint = colors.primary, modifier = Modifier.size(28.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() })
            Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun WebsiteQrProgress(message: String) {
    GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Panel) {
        Row(Modifier.fillMaxWidth().padding(19.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassWaitingMark(Modifier.size(19.dp), strokeWidth = 2.dp)
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun QrGuide(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val side = size.minDimension * .64f
        val corner = side * .13f
        val left = center.x - side / 2f
        val top = center.y - side / 2f
        for (horizontal in listOf(-1, 1)) for (vertical in listOf(-1, 1)) {
            val p = Offset(if (horizontal == 1) left else left + side, if (vertical == 1) top else top + side)
            drawLine(Color.White.copy(alpha = .88f), p, p + Offset(horizontal * corner, 0f),
                3.dp.toPx(), StrokeCap.Round)
            drawLine(Color.White.copy(alpha = .88f), p, p + Offset(0f, vertical * corner),
                3.dp.toPx(), StrokeCap.Round)
        }
    }
}

private fun failureText(reason: WebsiteQrFailure) = when (reason) {
    WebsiteQrFailure.Invalid -> "这不是本站的登录二维码。请在 $WEBSITE_QR_HOST 的电脑登录页重新打开扫码登录。"
    WebsiteQrFailure.Multiple -> "画面中有多个登录二维码，请只对准一个。"
    WebsiteQrFailure.Expired -> "二维码已过期、取消或使用。请在电脑刷新二维码后重试。"
    WebsiteQrFailure.Denied -> "这个请求不属于当前账号，或当前账号无权扫码登录。"
    WebsiteQrFailure.Conflict -> "该请求状态已变化或已被其他账号扫描。请在电脑刷新二维码。"
    WebsiteQrFailure.SignedOut -> "请先在手机 App 重新登录，再扫码。"
    WebsiteQrFailure.Unavailable -> "暂时无法验证网站登录请求，请检查连接并重试。"
    WebsiteQrFailure.UnknownConfirmation -> "没有收到确认回执，请先在电脑查看是否已登录。"
    WebsiteQrFailure.NoCode -> "没有识别到二维码。请选包含完整清晰二维码的截图。"
    WebsiteQrFailure.UnreadablePhoto -> "暂时无法打开这张图片，请换一张截图。"
    WebsiteQrFailure.CameraUnavailable -> "相机暂不可用，可以从相册选二维码截图。"
    WebsiteQrFailure.PermissionDenied -> "没有相机权限。可以从相册选截图，或在系统设置中允许相机权限。"
}
