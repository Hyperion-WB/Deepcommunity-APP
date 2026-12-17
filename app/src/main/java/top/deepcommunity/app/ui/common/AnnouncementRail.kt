package top.deepcommunity.app.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Campaign
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.surfacePress
import top.deepcommunity.app.core.designsystem.theme.DeepCorners

@Composable
internal fun AnnouncementRail(label: String, summary: String, onOpen: () -> Unit, onHide: () -> Unit) {
    GlassBox(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 4.dp), shape = DeepCorners.Control) {
        val source = remember { MutableInteractionSource() }
        val haptic = LocalHapticFeedback.current
        val color = MaterialTheme.colorScheme.primary
        Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).heightIn(min = 48.dp)
                .clickable(source, indication = null, role = Role.Button, onClickLabel = "展开$label") {
                    haptic.givePulse(Pulse.Click)
                    onOpen()
                }.surfacePress(source).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Outlined.Campaign, null, Modifier.size(18.dp), tint = color)
                Text(label, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text(summary, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall)
            }
            GlassIconButton(onHide) { Icon(Icons.Default.Close, "不再显示此$label", Modifier.size(17.dp)) }
        }
    }
}
