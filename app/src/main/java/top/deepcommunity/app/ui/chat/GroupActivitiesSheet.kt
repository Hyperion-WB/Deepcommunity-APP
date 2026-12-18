package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.MicroIcon
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress

internal enum class GroupActivity(val title: String, val detail: String, val icon: ImageVector) {
    Fortune("每日求签", "看看今天的签文", Icons.Outlined.AutoAwesome),
    Idioms("成语接龙", "接上群友的最后一个字", Icons.Outlined.Translate),
    Feihua("飞花令", "围绕同一个字接诗句", Icons.Outlined.HistoryEdu),
    DrawGuess("你画我猜", "画一道题，或加入当前画局", Icons.Outlined.Brush),
    Undercover("谁是卧底", "匹配、加入房间或查看战局", Icons.Outlined.Visibility),
    Lunch("午餐转盘", "和群友一起决定吃什么", Icons.Outlined.Restaurant),
    Poll("群投票", "查看投票或发起新投票", Icons.Filled.Poll),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupActivitiesSheet(
    hints: List<GroupGameHint>, onDismiss: () -> Unit, onOpen: (GroupActivity) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var opening by remember { mutableStateOf(false) }
    GlassBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, emphasis = ModalGlassEmphasis.Reading) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                Text("群互动", style = MaterialTheme.typography.headlineSmall)
                Text("找个玩法，随时回到聊天", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .featheredVerticalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                val byActivity = hints.associateBy { it.activity }
                for (activity in GroupActivity.entries) {
                    GroupActivityRow(activity, byActivity[activity]?.detail, enabled = !opening) {
                        if (!opening) {
                            opening = true
                            scope.launch {
                                try {
                                    sheetState.hide()
                                    if (!sheetState.isVisible) onOpen(activity)
                                } finally {
                                    opening = false
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupActivityRow(activity: GroupActivity, hint: String?, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressure = rememberMicroIconPress(source)
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 55.dp).clip(RoundedCornerShape(17.dp))
            .background(colors.surfaceContainerHighest.copy(alpha = .52f))
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button) {
                haptics.givePulse(Pulse.Selection)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))
            .background(colors.primary.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
            MicroIcon(activity.icon, null, Modifier.size(21.dp), colors.primary, pressure)
        }
        Column(Modifier.weight(1f)) {
            Text(activity.title, style = MaterialTheme.typography.titleSmall)
            Text(hint ?: activity.detail, color = if (hint == null) colors.onSurfaceVariant else colors.primary,
                style = MaterialTheme.typography.bodySmall)
        }
        MicroIcon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(17.dp), colors.onSurfaceVariant, pressure)
    }
}
