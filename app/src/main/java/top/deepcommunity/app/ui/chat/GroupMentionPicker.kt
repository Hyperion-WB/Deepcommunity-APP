package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
import top.deepcommunity.app.core.designsystem.component.MicroIcon
import androidx.compose.foundation.interaction.MutableInteractionSource
import top.deepcommunity.app.core.designsystem.component.glyphClickable
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.MENTION_ALL_NAME
import top.deepcommunity.app.core.common.MENTION_ALL_TOKEN
import top.deepcommunity.app.core.common.MentionAllStatus
import top.deepcommunity.app.core.common.matchesMentionAllQuery
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.theme.DeepCorners

internal data class MentionSuggestion(
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val mentionName: String = username,
    val subtitle: String? = null
)

private data class MentionPickerContent(
    val query: String,
    val suggestions: List<MentionSuggestion>,
    val loading: Boolean,
    val error: String?,
    val mentionAll: MentionAllStatus
)

/** A bounded list immediately above the input, in the same window as the
 * keyboard. No Popup, separate focus request, or captured message pixels. */
@Composable
internal fun GroupMentionPicker(
    expanded: Boolean,
    query: String,
    suggestions: List<MentionSuggestion>,
    loading: Boolean,
    error: String?,
    onSelect: (MentionSuggestion) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    mentionAll: MentionAllStatus = MentionAllStatus.Hidden,
    onSelectAll: (() -> Unit)? = null,
    onRetryAll: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val mentionHeight = if (LocalConfiguration.current.screenHeightDp < 500) 92.dp else 148.dp
    val incoming = MentionPickerContent(query, suggestions.filterNot { it.username == MENTION_ALL_NAME }, loading, error,
        if (matchesMentionAllQuery(query)) mentionAll else MentionAllStatus.Hidden)
    var previous by remember { mutableStateOf(incoming) }
    if (expanded) SideEffect { previous = incoming }
    // Keep the visible rows throughout the exit animation instead of
    // collapsing to a different "no matches" card on the way out.
    val content = if (expanded) incoming else previous
    AnimatedVisibility(
        visible = expanded,
        modifier = modifier,
        enter = fadeIn(tween(120)) + expandVertically(
            animationSpec = tween(185, easing = LinearOutSlowInEasing),
            expandFrom = Alignment.Bottom
        ),
        exit = fadeOut(tween(90)) + shrinkVertically(
            animationSpec = tween(140),
            shrinkTowards = Alignment.Bottom
        )
    ) {
        Box(
            Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, top = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassBox(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                shape = DeepCorners.Card,
                elevation = 4.dp
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 5.dp)) {
                    Text(
                        text = "提及群成员",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 5.dp, bottom = 3.dp)
                            .semantics { heading() }
                    )
                    val hasAllRow = content.mentionAll !is MentionAllStatus.Hidden
                    val state = rememberLazyListState()
                    LaunchedEffect(content.query) {
                        // A fresh query shows its best match only when the old
                        // position was actually scrolled. No no-op viewport work per key.
                        if (state.firstVisibleItemIndex != 0 || state.firstVisibleItemScrollOffset != 0) {
                            state.scrollToItem(0)
                        }
                    }
                    // Result count, loading and retry stay in the same measured
                    // shelf. Do not move the chat timeline on every typed character.
                    FeatheredLazyColumn(state = state, modifier = Modifier.fillMaxWidth().height(mentionHeight)) {
                        if (hasAllRow) item(key = "mention:all") {
                            MentionAllPickerRow(content.mentionAll, expanded, onSelectAll, onRetryAll)
                        }
                        items(content.suggestions, key = { "mention:user:" + it.userId }) { member ->
                            MentionPickerRow(member, expanded) { onSelect(member) }
                        }
                        if (content.suggestions.isEmpty()) item(key = "mention:status") {
                            when {
                                content.loading -> Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 8.dp)
                                        .semantics { liveRegion = LiveRegionMode.Polite },
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GlassWaitingMark(Modifier.size(15.dp).clearAndSetSemantics {}, strokeWidth = 2.dp)
                                    Text("正在读取群成员…", color = colors.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall)
                                }
                                content.error != null -> Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 9.dp)
                                        .semantics { liveRegion = LiveRegionMode.Polite },
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("暂时无法读取群成员", modifier = Modifier.weight(1f),
                                        color = colors.error, style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = onRetry, enabled = expanded) { Text("重试") }
                                }
                                !hasAllRow -> Text(
                                    if (content.query.isBlank()) "没有可选成员" else "没有匹配的群成员",
                                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        .semantics { liveRegion = LiveRegionMode.Polite }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MentionPickerRow(member: MentionSuggestion, enabled: Boolean, onSelect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val name = member.displayName.ifBlank { member.username }
    Row(
        Modifier.fillMaxWidth().clip(DeepCorners.Control).heightIn(min = 50.dp)
            .glyphClickable(enabled = enabled, onClickLabel = "提及$name") {
                haptics.givePulse(Pulse.Selection)
                onSelect()
            }
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        UserAvatar(
            avatarUrl = member.avatarUrl, displayName = name, size = 32.dp,
            modifier = Modifier.clearAndSetSemantics { }
        )
        Column(Modifier.weight(1f)) {
            Text(
                name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                member.subtitle ?: ("@\u2068" + member.mentionName + "\u2069"), style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}


@Composable
private fun MentionAllPickerRow(
    status: MentionAllStatus,
    enabled: Boolean,
    onSelect: (() -> Unit)?,
    onRetry: (() -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val detail = when (status) {
        MentionAllStatus.Hidden -> return
        MentionAllStatus.Loading -> "查询今日额度…"
        is MentionAllStatus.Available -> "今日剩余 ${status.remaining}/${status.limit} 次 · 通知全群"
        is MentionAllStatus.Exhausted -> "今日剩余 0/${status.limit} 次 · 北京时间零点恢复"
        is MentionAllStatus.Unavailable -> status.message
    }
    val available = status is MentionAllStatus.Available && onSelect != null
    val source = remember { MutableInteractionSource() }
    val ink = rememberMicroIconPress(source, available && enabled)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 2.dp).clip(DeepCorners.Control)
            .background(colors.primary.copy(alpha = if (available) .08f else .035f))
            .heightIn(min = 53.dp)
            .then(if (available) Modifier.clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button,
                onClickLabel = "将 @全体成员 插入草稿") {
                haptics.givePulse(Pulse.Selection)
                onSelect?.invoke()
            } else Modifier)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            MicroIcon(Icons.Outlined.Groups, null, Modifier.size(21.dp),
                if (available) colors.primary else colors.onSurfaceVariant, ink)
        }
        Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(MENTION_ALL_TOKEN, color = if (available) colors.primary else colors.onSurface,
                fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Text(detail, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
        if (status is MentionAllStatus.Unavailable && status.retryable && onRetry != null) {
            TextButton(onClick = onRetry, enabled = enabled) { Text("重试") }
        }
    }
}
