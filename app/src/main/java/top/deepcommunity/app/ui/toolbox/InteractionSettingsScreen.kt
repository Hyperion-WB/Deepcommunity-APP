package top.deepcommunity.app.ui.toolbox

import top.deepcommunity.app.core.designsystem.component.glyphClickable
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassSwitch
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.ui.navigation.BackMotionPreference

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
                GlassBox(
                    Modifier.fillMaxWidth().clip(DeepCorners.Card).glyphClickable(onClick = onDesktopIcons),
                    shape = DeepCorners.Card,
                ) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text("桌面图标", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("手动换样式、每周轮换或随节日切换", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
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
    val colors = MaterialTheme.colorScheme
    GlassBox(modifier = Modifier.fillMaxWidth(), shape = DeepCorners.Card, borderWidth = .8.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassBox(
                    Modifier.size(34.dp),
                    shape = DeepCorners.Media,
                    backgroundColor = colors.primaryContainer.copy(alpha = .88f)
                ) {
                    Icon(icon, null, Modifier.align(Alignment.Center).size(18.dp), tint = colors.onPrimaryContainer)
                }
                Text(title, Modifier.weight(1f).clearAndSetSemantics { }, style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface)
                GlassSwitch(checked, onCheckedChange, enabled = enabled,
                    modifier = Modifier.semantics { contentDescription = title })
            }
            Text(explanation, Modifier.padding(start = 4.dp, top = 2.dp, end = 4.dp, bottom = 6.dp),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}
