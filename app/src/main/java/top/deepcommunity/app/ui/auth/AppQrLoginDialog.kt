package top.deepcommunity.app.ui.auth

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import top.deepcommunity.app.data.model.LoginResponse
import top.deepcommunity.app.ui.admin.AdminGlassDialog
import java.util.concurrent.TimeUnit
import kotlin.math.floor

private object AppQrGateway {
    private val client = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false).cookieJar(CookieJar.NO_COOKIES)
        .retryOnConnectionFailure(false).callTimeout(8, TimeUnit.SECONDS).build()

    suspend fun send(action: String, challenge: AppQrChallenge? = null): JSONObject = withContext(Dispatchers.IO) {
        val data = JSONObject()
        if (challenge != null) {
            data.put("scan_token", challenge.scanToken)
            data.put("exchange_token", challenge.exchangeToken)
        }
        val request = Request.Builder()
            .url("$APP_QR_ORIGIN/api/auth/app-qr/$action")
            .header("Cache-Control", "no-store")
            .post(data.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw AppQrHttpFailure(response.code)
            val body = response.peekBody(16384).string()
            JSONObject(body)
        }
    }
}

private class AppQrHttpFailure(val code: Int) : Exception()
private fun appQrFailure(error: Exception): String = when ((error as? AppQrHttpFailure)?.code) {
    404, 405, 501 -> "网站暂未开放扫码登录，请使用其他登录方式。"
    410 -> "二维码已失效，请重新生成。"
    429 -> "请求过于频繁，请稍后再试。"
    else -> "无法完成扫码登录。请检查网络后重新生成二维码。"
}

@Composable
internal fun AppQrLoginDialog(onDismiss: () -> Unit, onLoggedIn: (LoginResponse) -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    var challenge by remember { mutableStateOf<AppQrChallenge?>(null) }
    var seconds by remember { mutableIntStateOf(0) }
    var notice by remember { mutableStateOf<String?>(null) }
    var browserError by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var exchanging by remember { mutableStateOf(false) }
    val finish by rememberUpdatedState(onLoggedIn)
    val owner = LocalLifecycleOwner.current
    var foreground by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(attempt) {
        challenge = null
        notice = null
        browserError = false
        exchanging = false
        var live: AppQrChallenge? = null
        var consumed = false
        try {
            val reply = AppQrGateway.send("create")
            val request = appQrChallenge(reply.getString("scan_token"), reply.getString("exchange_token"),
                reply.getString("pair_code"), reply.getInt("expires_in")) ?: error("Invalid QR challenge")
            live = request
            val deadline = SystemClock.elapsedRealtime() + request.expiresIn * 1000L
            var nextPoll = 0L
            challenge = request
            while (true) {
                val now = SystemClock.elapsedRealtime()
                seconds = ((deadline - now + 999).coerceAtLeast(0) / 1000).toInt()
                if (now >= deadline) {
                    notice = "二维码已过期，请重新生成。"
                    break
                }
                if (foreground && now >= nextPoll) {
                    val status = try {
                        AppQrGateway.send("status", request).getString("status")
                    } catch (error: java.io.IOException) {
                        nextPoll = SystemClock.elapsedRealtime() + 4000
                        delay(250)
                        continue
                    }
                    when (appQrDecision(status)) {
                        AppQrDecision.WAIT -> nextPoll = SystemClock.elapsedRealtime() + 2000
                        AppQrDecision.EXCHANGE -> {
                            exchanging = true
                            val session = AppQrGateway.send("exchange", request)
                            val access = session.getString("access_token")
                            val refresh = session.getString("refresh_token")
                            val type = session.optString("token_type", "bearer")
                            check(access.isNotBlank() && refresh.isNotBlank() && type.equals("bearer", ignoreCase = true))
                            consumed = true
                            finish(LoginResponse(access, refresh, type))
                            break
                        }
                        AppQrDecision.END -> {
                            notice = "二维码已失效，请重新生成。"
                            break
                        }
                    }
                }
                delay(250)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            notice = appQrFailure(error)
            exchanging = false
        } finally {
            val request = live
            if (!consumed && request != null) withContext(NonCancellable) {
                runCatching { AppQrGateway.send("cancel", request) }
            }
        }
    }

    AdminGlassDialog(
        onDismissRequest = { if (!exchanging) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !exchanging, dismissOnClickOutside = !exchanging,
            securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn),
        title = { Text("用网站登录 App") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val request = challenge
                when {
                    notice != null -> Text(notice.orEmpty())
                    exchanging -> Text("网站已确认，正在完成登录…")
                    request == null -> Text("正在生成二维码…")
                    else -> {
                        Text("可在另一台设备扫码，也可用这台手机的浏览器确认。请先记住配对码，在已登录的网站输入并确认。不要把配对码发给别人。")
                        AppQrImage(request.qrUrl)
                        Text("配对码：${request.pairCode}")
                        Text("二维码剩余 ${seconds} 秒")
                        TextButton(onClick = {
                            browserError = false
                            val browser = Intent(Intent.ACTION_VIEW, Uri.parse(request.qrUrl))
                            browser.addCategory(Intent.CATEGORY_BROWSABLE)
                            val selector = Intent(Intent.ACTION_MAIN)
                            selector.addCategory(Intent.CATEGORY_APP_BROWSER)
                            browser.setSelector(selector)
                            try {
                                context.startActivity(browser)
                            } catch (_: ActivityNotFoundException) {
                                browserError = true
                            } catch (_: SecurityException) {
                                browserError = true
                            }
                        }) { Text("在这台手机上用浏览器确认") }
                        if (browserError) Text("未能打开浏览器。可以用另一台设备扫码，或用其他方式登录。")
                    }
                }
            }
        },
        confirmButton = {
            if (notice != null) TextButton(onClick = { attempt++ }) { Text("重新生成") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !exchanging) { Text("关闭") }
        },
    )
}

@Composable
private fun AppQrImage(url: String) {
    val matrix = remember(url) {
        QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 1, 1, mapOf(EncodeHintType.MARGIN to 4))
    }
    Canvas(Modifier.size(212.dp).background(Color.White).semantics { contentDescription = "网站扫码登录二维码" }) {
        val unit = floor(size.minDimension / matrix.width)
        val inset = floor((size.minDimension - unit * matrix.width) / 2)
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix[x, y]) drawRect(Color.Black, Offset(inset + x * unit, inset + y * unit), Size(unit, unit))
            }
        }
    }
}
