package top.deepcommunity.app.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** Inline information without remote media; animate only a deliberate toggle. */
@Composable
internal fun ChatBotInfoCard(data: BotInfoCardData, listState: LazyListState, rowKey: Any) {
    var expanded by remember(rowKey, data) { mutableStateOf(false) }
    val motion = rememberThemeMotionAllowed()
    // Subscribe only for the one expanded card. SnapshotFlow emits only visibility
    // changes; timeline scrolling never reads layoutInfo in composition.
    LaunchedEffect(expanded, listState, rowKey) {
        if (expanded) {
            snapshotFlow {
                val layout = listState.layoutInfo
                layout.visibleItemsInfo.any {
                    it.key == rowKey && it.offset < layout.viewportEndOffset &&
                        it.offset + it.size > layout.viewportStartOffset
                }
            }.first { visible -> !visible }
            expanded = false
        }
    }
    val colors = MaterialTheme.colorScheme
    val ink = colors.primary
    Column(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // The real application palette follows manual/System appearance alike.
        // An opaque neutral base preserves contrast inside tinted chat bubbles.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceVariant,
            contentColor = colors.onSurfaceVariant,
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(data.kind.label, style = MaterialTheme.typography.labelMedium, color = ink)
                Text(data.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface)
                Text(
                    data.value,
                    style = when (data.kind) {
                        BotInfoKind.Weather -> MaterialTheme.typography.headlineMedium
                        BotInfoKind.Calendar -> MaterialTheme.typography.headlineSmall
                        BotInfoKind.History -> MaterialTheme.typography.titleMedium
                    },
                    color = colors.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        data.details.take(INITIAL_BOT_DETAILS).forEach { BotInfoDetail(data.kind, it) }
        val remaining = data.details.drop(INITIAL_BOT_DETAILS)
        if (remaining.isNotEmpty()) {
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(if (motion) 225 else 0)) + fadeIn(tween(if (motion) 160 else 0)),
                exit = shrinkVertically(tween(if (motion) 190 else 0)) + fadeOut(tween(if (motion) 130 else 0)),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    remaining.forEach { BotInfoDetail(data.kind, it) }
                }
            }
            GlyphTextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "收起详情" else "展开其余 ${remaining.size} 条",
                    style = MaterialTheme.typography.labelMedium)
            }
        }
        data.updatedAt?.let {
            Text("更新：$it", style = MaterialTheme.typography.labelSmall, color = DeepTheme.extended.textSecondary)
        }
    }
}

@Composable
private fun BotInfoDetail(kind: BotInfoKind, line: String) {
    val colors = MaterialTheme.colorScheme
    if (kind == BotInfoKind.History) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.padding(top = 7.dp).size(5.dp).background(colors.primary, CircleShape))
            Text(line, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant)
        }
    } else {
        Text(line, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}
