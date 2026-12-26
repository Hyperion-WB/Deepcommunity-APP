package top.deepcommunity.app.ui.toolbox

import android.os.Build
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.readLocalExitReport
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.foundation.interaction.MutableInteractionSource
import top.deepcommunity.app.core.designsystem.component.GlassSettingsRow
import top.deepcommunity.app.core.designsystem.component.GlassSettingsRowContent
import top.deepcommunity.app.core.designsystem.component.GlassSettingsSurface
import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.GlassSwitch
import top.deepcommunity.app.ui.navigation.BackMotionPreference
import top.deepcommunity.app.ui.chat.CommunityChatCardModeSetting

@Composable
internal fun InteractionSettingsScreen(onBackClick: () -> Unit, onDesktopIcons: () -> Unit) {
    val context = LocalContext.current
    val haptics by ThemeManager.hapticEnabled.collectAsState()
    val glyphMotion by ThemeManager.glyphMotionEnabled.collectAsState()
    val backPreview by remember(context.applicationContext) { BackMotionPreference.observe(context) }.collectAsState()
    val back = interactionBackSwitch(Build.VERSION.SDK_INT, backPreview)

    ToolboxPageScaffold(title = "交互与体验", onBackClick = onBackClick) {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().featheredVerticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "这些设置只在此设备生效。",
                    modifier = Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                InteractionSwitchCard(
                    icon = Icons.Outlined.Vibration,
                    title = "触感反馈",
                    explanation = "选择和操作时提供轻微触感，仍遵循系统触感设置。",
                    checked = haptics,
                    onCheckedChange = { ThemeManager.setHapticEnabled(context, it) }
                )
                InteractionSwitchCard(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    title = "预测性返回",
                    explanation = if (back.available) "从屏幕边缘返回时预览上一页，不影响系统返回。"
                        else "需要 Android 14 或更新版本，普通返回仍然可用。",
                    checked = back.checked,
                    enabled = back.available,
                    onCheckedChange = { if (back.available) BackMotionPreference.set(context, it) }
                )
                InteractionSwitchCard(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "灵动图标",
                    explanation = "图标会描绘、变形或填色，按钮外框不跑线。遵循系统动画与省电设置。",
                    checked = glyphMotion,
                    onCheckedChange = { ThemeManager.setGlyphMotionEnabled(context, it) }
                )
                CommunityChatCardModeSetting()
                LocalStabilityDiagnostics()
                GlassSettingsSurface {
                    GlassSettingsRow(
                        title = "桌面图标", icon = Icons.Outlined.Apps,
                        explanation = "手动换样式、每周轮换或随节日切换", onClick = onDesktopIcons,
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractionSwitchCard(
    icon: ImageVector,
    title: String,
    explanation: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val source = remember { MutableInteractionSource() }
    val glyph = rememberMicroIconPress(source, enabled)
    GlassSettingsSurface {
        GlassSettingsRowContent(title, icon, explanation = explanation,
            enabled = enabled, selected = checked, glyph = glyph, switchOwnsLabel = true) {
            GlassSwitch(checked, onCheckedChange, enabled = enabled, interactionSource = source,
                modifier = Modifier.semantics { contentDescription = title })
        }
    }
}


/** A user-initiated, offline diagnostic. No background sampling, storage, or
 * automatic submission. Only Android's process exit categories are copied. */
@Composable
private fun LocalStabilityDiagnostics() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<String?>(null) }
    var reading by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    GlassSettingsSurface {
        Column(Modifier.fillMaxWidth()) {
            GlassSettingsRow(
                title = "本机稳定性诊断",
                icon = Icons.Outlined.HealthAndSafety,
                explanation = if (reading) "正在读取本机系统记录…" else "查看近期闪退、无响应及系统终止原因，不上传数据。",
                onClick = {
                    if (!reading) {
                        reading = true
                        copied = false
                        scope.launch {
                            try {
                                report = readLocalExitReport(context.applicationContext)
                            } finally {
                                reading = false
                            }
                        }
                    }
                }
            )
            report?.let { summary ->
                Text(summary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = {
                    copied = runCatching {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                            ?: return@runCatching false
                        clipboard.setPrimaryClip(ClipData.newPlainText("深度社区稳定性诊断", summary))
                        true
                    }.getOrDefault(false)
                }, modifier = Modifier.align(Alignment.End).padding(end = 8.dp)) {
                    Text(if (copied) "诊断摘要已复制" else "复制诊断摘要")
                }
            }
        }
    }
}
