package top.deepcommunity.app.ui.toolbox

import top.deepcommunity.app.core.designsystem.component.ChromeBacking
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton

import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import androidx.compose.material.icons.outlined.Refresh
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.repository.CommunityRepository
import javax.inject.Inject

/**
 * 为原生百宝箱各功能页面提供共享 Repository 的轻量 ViewModel
 */
@HiltViewModel
class ToolboxViewModel @Inject constructor(
    val communityRepo: CommunityRepository
) : ViewModel()

/**
 * 原生百宝箱统一液态玻璃顶部栏与页面脚手架
 */
@Composable
fun ToolboxPageScaffold(
    title: String,
    subtitle: String? = null,
    onBackClick: () -> Unit,
    onRefreshClick: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .communityCanvas()
    ) {
        GlassBox(
            shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp),
            elevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            ChromeBacking(radius = 18.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassBackButton(onClick = onBackClick)

                Spacer(modifier = Modifier.width(4.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontSize = 11.sp,
                            color = DeepTheme.extended.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                trailingAction?.invoke()

                if (onRefreshClick != null) {
                    GlassIconButton(onClick = {
                        ThemeManager.hapticIfEnabled(haptic)
                        onRefreshClick()
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "刷新",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        content()
    }
}

/**
 * 原生百宝箱通用分段切换胶囊
 */
@Composable
fun ToolboxSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    GlassTabs(tabs, selectedIndex, onSelect, modifier)
}

@Composable
fun ToolboxLoadingBox(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassProgress(Modifier.width(88.dp))
    }
}

@Composable
fun ToolboxEmptyBox(message: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            fontSize = 13.sp,
            color = DeepTheme.extended.textTertiary
        )
    }
}

@Composable
internal fun ToolboxLoadError(message: String, retry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = retry) { Text("重试") }
    }
}
