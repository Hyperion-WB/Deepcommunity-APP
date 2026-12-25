package top.deepcommunity.app.ui.post

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import top.deepcommunity.app.core.designsystem.component.GlassOperationSheet
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import top.deepcommunity.app.core.designsystem.component.stableSheetBodyDp
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.UserAvatar

/** Lazy, author-only server list. No cached identities survive dismissal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostLikesSheet(
    state: PostLikesState,
    onMore: () -> Unit,
    onDismiss: () -> Unit,
    onUser: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bodyHeight = stableSheetBodyDp(LocalConfiguration.current.screenHeightDp, .68f, 240, 620).dp
    val listState = rememberLazyListState()
    GlassOperationSheet(title = "点赞列表", onDismissRequest = onDismiss, sheetState = sheetState) { expanded, closeThen ->
        Column(Modifier.fillMaxWidth().then(if (expanded) Modifier.fillMaxHeight() else Modifier.height(bodyHeight))
            .navigationBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("点赞列表", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { closeThen {} }) { Text("关闭") }
            }
            Text("仅文章作者可查看", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            FeatheredLazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f)) {
                items(state.rows, key = { it.username }) { liker ->
                    val name = liker.nickname?.takeIf(String::isNotBlank) ?: liker.username
                    Row(Modifier.fillMaxWidth().clickable { onUser(liker.username) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(avatarUrl = liker.avatarUrl, displayName = name, size = 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            Text("@" + liker.username, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (state.loading) item { Box(Modifier.fillMaxWidth().padding(18.dp),
                    contentAlignment = Alignment.Center) { GlassWaitingMark(color = MaterialTheme.colorScheme.primary) } }
                if (!state.loading && state.error != null) item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.error, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!state.loaded || state.nextCursor != null) TextButton(onClick = onMore) { Text("重试") }
                    }
                }
                if (state.loaded && state.rows.isEmpty() && state.error == null) item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("还没有人点赞", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (state.nextCursor != null && !state.loading && state.error == null) item {
                    Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                        TextButton(onClick = onMore) { Text("加载更多") }
                    }
                }
            }
        }
    }
}
