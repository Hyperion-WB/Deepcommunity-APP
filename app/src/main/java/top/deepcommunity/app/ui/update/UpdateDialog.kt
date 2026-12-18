package top.deepcommunity.app.ui.update

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import top.deepcommunity.app.core.update.RELEASES_PAGE
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.withResumed
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.component.QuietActivityDots
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.LiquidDialog
import top.deepcommunity.app.core.designsystem.component.LiquidDialogButton
import top.deepcommunity.app.core.designsystem.component.glassFaceLighting
import top.deepcommunity.app.core.designsystem.component.glassNeutralBody
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed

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

    LiquidDialog(onDismissRequest = vm::dismiss) {
        val motion = rememberThemeMotionAllowed()
        val dark = DeepTheme.extended.dark
        Row(
            Modifier.fillMaxWidth().padding(bottom = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.size(46.dp).clip(DeepCorners.Pill)
                .background(glassNeutralBody(GlassPlane.Tool, dark))
                .glassFaceLighting(GlassPlane.Tool, dark),
                contentAlignment = Alignment.Center) {
                if (current == UpdateState.Checking) {
                    QuietActivityDots(true, color = MaterialTheme.colorScheme.primary, animate = motion)
                } else Icon(Icons.Outlined.SystemUpdate, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("深度社区", style = MaterialTheme.typography.labelMedium, color = DeepTheme.extended.textSecondary)
                Text("应用更新", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
        }

        // One modal and one button row. Progress ticks keep the same
        // content key and never restart the dialog or its phase animation.
        Box(Modifier.fillMaxWidth().weight(1f, fill = false).featheredVerticalScroll(rememberScrollState())) {
            AnimatedContent(
                targetState = current,
                contentKey = ::updateVisualPhase,
                transitionSpec = {
                    val duration = if (motion) 140 else 0
                    (fadeIn(tween(duration, easing = DeepMotion.glide)) togetherWith
                        fadeOut(tween(if (motion) 95 else 0)))
                        .using(SizeTransform(clip = false) { _, _ -> tween(if (motion) 180 else 0) })
                },
                label = "update-phase-blend"
            ) { panel ->
                UpdateMessage(panel, motion)
            }
        }

        if (current is UpdateState.Failed || current == UpdateState.Unofficial) {
            LiquidDialogButton(
                "GitHub 发布页", primary = false, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                onClick = {
                    try {
                        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_PAGE)))
                    } catch (_: Exception) {
                        Toast.makeText(activity, "未找到可打开链接的浏览器", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (current is UpdateState.Available || current is UpdateState.Failed || current is UpdateState.Verified) {
                LiquidDialogButton("稍后", primary = false, onClick = vm::dismiss, modifier = Modifier.weight(1f))
            }
            val label = when (current) {
                is UpdateState.Available -> "下载更新"
                is UpdateState.Failed -> "重试"
                is UpdateState.Verified -> "前往设置"
                is UpdateState.Downloading, UpdateState.Checking -> "取消"
                else -> "知道了"
            }
            LiquidDialogButton(label, primary = true, modifier = Modifier.weight(1f), onClick = {
                when (current) {
                    is UpdateState.Available -> vm.download(current.release)
                    is UpdateState.Failed -> current.retry?.let(vm::download) ?: vm.checkForUpdates()
                    is UpdateState.Verified -> try {
                        permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + activity.packageName)))
                    } catch (_: Exception) {
                        vm.installFailed()
                    }
                    else -> vm.dismiss()
                }
            })
        }
    }
}

@Composable
private fun UpdateMessage(panel: UpdateState, motion: Boolean) {
    val title = when (updateVisualPhase(panel)) {
        UpdateVisualPhase.Available -> "发现新版本 v" + (panel as UpdateState.Available).release.version
        UpdateVisualPhase.Downloading -> "正在下载更新"
        UpdateVisualPhase.Verifying -> "正在验证安装包"
        UpdateVisualPhase.Permission -> "允许安装更新"
        UpdateVisualPhase.Failed -> "更新未完成"
        UpdateVisualPhase.Current -> "已是最新稳定版"
        UpdateVisualPhase.Unofficial -> "当前不是官方正式版"
        else -> "正在检查更新"
    }
    val description = when (panel) {
        is UpdateState.Available -> {
            val size = "%.1f".format(panel.release.bytes / 1048576.0)
            "从 GitHub 官方发布页下载（$size MB），验证后由 Android 确认安装。"
        }
        is UpdateState.Downloading -> if (panel.progress >= 100) "正在核对文件摘要和应用签名。" else null
        is UpdateState.Verified -> "请在系统设置中允许深度社区安装应用。返回后仍由你确认安装。"
        is UpdateState.Failed -> panel.message
        UpdateState.Current -> "以后打开应用时也会定期检查。"
        UpdateState.Unofficial -> "这个版本无法通过应用内更新覆盖安装。"
        else -> null
    }
    Column(Modifier.fillMaxWidth().heightIn(min = 66.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (description != null) Text(description, style = MaterialTheme.typography.bodyMedium,
            color = DeepTheme.extended.textSecondary)
        if (panel is UpdateState.Downloading && panel.progress < 100) {
            GlassProgress(progress = panel.progress / 100f, color = DeepTheme.extended.textSecondary)
        } else if (panel is UpdateState.Downloading) {
            GlassProgress(color = DeepTheme.extended.textSecondary, animate = motion)
        }
    }
}
