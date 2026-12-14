package top.deepcommunity.app.ui.update

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import top.deepcommunity.app.core.update.RELEASES_PAGE
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.withResumed
import top.deepcommunity.app.core.designsystem.component.GlassProgress

internal val LocalCheckUpdates = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
internal fun UpdateDialog(activity: ComponentActivity, vm: UpdateViewModel) {
    DisposableEffect(activity.lifecycle, vm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.checkForUpdates(manual = false)
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        vm.permissionResult(activity.packageManager.canRequestPackageInstalls())
    }
    val state by vm.state.collectAsState()
    val current = state
    if (current == UpdateState.Idle) return
    if (current is UpdateState.Verified && !current.needsPermission) {
        LaunchedEffect(current) {
            activity.lifecycle.withResumed {
                if (vm.state.value != current) return@withResumed
                try {
                    if (!activity.packageManager.canRequestPackageInstalls()) {
                        vm.requestPermission()
                    } else {
                        val uri = FileProvider.getUriForFile(activity, activity.packageName + ".updates", current.apk)
                        activity.startActivity(Intent(Intent.ACTION_VIEW)
                            .setDataAndType(uri, "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                        vm.dismiss()
                    }
                } catch (_: Exception) {
                    vm.installFailed()
                }
            }
        }
        return
    }

    val title = when (current) {
        is UpdateState.Available -> "发现新版本 v" + current.release.version
        is UpdateState.Downloading -> if (current.progress == 100) "正在验证安装包" else "正在下载更新"
        is UpdateState.Verified -> "允许安装更新"
        is UpdateState.Failed -> "更新未完成"
        else -> "检查更新"
    }
    AlertDialog(
        onDismissRequest = vm::dismiss,
        title = { Text(title) },
        text = {
            Column {
                when (current) {
                    is UpdateState.Available -> {
                        val size = "%.1f".format(current.release.bytes / 1048576.0)
                        Text("从 GitHub 官方发布页下载（$size MB）。验证通过后由 Android 确认安装。")
                    }
                    is UpdateState.Downloading -> {
                        Text(if (current.progress == 100) "核对文件摘要和应用签名…" else "已下载 " + current.progress + "%")
                        GlassProgress(Modifier.padding(top = 12.dp), current.progress / 100f)
                    }
                    is UpdateState.Verified -> Text("安装包已验证。请在系统设置中允许深度社区安装应用，返回后由你确认安装。")
                    is UpdateState.Failed -> Text(current.message)
                    UpdateState.Checking -> GlassProgress()
                    UpdateState.Current -> Text("你已是最新稳定版。也会在打开 APP 时定期自动检查。")
                    UpdateState.Unofficial -> Text("当前不是官方正式版，无法通过此入口覆盖安装。")
                    UpdateState.Idle -> Unit
                }
                if (current is UpdateState.Failed || current == UpdateState.Unofficial) {
                    TextButton(onClick = {
                        try {
                            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_PAGE)))
                        } catch (_: Exception) {
                            Toast.makeText(activity, "未找到可打开链接的浏览器", Toast.LENGTH_SHORT).show()
                        }
                    }) { Text("去 GitHub 发布页") }
                }
            }
        },
        confirmButton = {
            when (current) {
                is UpdateState.Available -> TextButton(onClick = { vm.download(current.release) }) { Text("下载更新") }
                is UpdateState.Failed -> TextButton(onClick = {
                    current.retry?.let(vm::download) ?: vm.checkForUpdates()
                }) { Text("重试") }
                is UpdateState.Verified -> TextButton(onClick = {
                    try {
                        permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + activity.packageName)))
                    } catch (_: Exception) {
                        vm.installFailed()
                    }
                }) { Text("前往设置") }
                else -> TextButton(onClick = vm::dismiss) {
                    Text(if (current is UpdateState.Downloading || current == UpdateState.Checking) "取消" else "知道了")
                }
            }
        },
        dismissButton = {
            if (current is UpdateState.Available || current is UpdateState.Verified || current is UpdateState.Failed) {
                TextButton(onClick = vm::dismiss) { Text("稍后") }
            }
        }
    )
}
