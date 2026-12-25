package top.deepcommunity.app.ui.post

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.data.model.ArticleCollectionPickerState
import top.deepcommunity.app.data.model.ArticleCollectionTarget
import top.deepcommunity.app.data.model.permits
import top.deepcommunity.app.ui.profile.ShelfHint
import top.deepcommunity.app.ui.profile.ShelfRow

/** One native picker for creation, moving and explicit removal. No network or
 * optimistic toggle is attached to the sheet's own open/close gestures. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArticleCollectionPicker(
    state: ArticleCollectionPickerState,
    initiallyCollected: Boolean,
    onChoose: (String?) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassBottomSheet(onDismissRequest = { if (!state.saving) onDismiss() }) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.68f).navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(if (state.currentFolder == null && !initiallyCollected) "收藏到…" else "管理收藏",
                    Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onDismiss, enabled = !state.saving) { Text("关闭") }
            }
            if (state.loading || state.saving) GlassProgress(Modifier.fillMaxWidth())
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item("instructions") {
                    ShelfHint(if (state.currentFolder == null) "选择已有收藏夹，文章会立即保存。"
                        else "选择其他收藏夹只会移动文章，不会取消收藏。")
                }
                if (state.loading || state.saving) item("working") {
                    Text(if (state.saving) "正在确认收藏…" else "正在读取收藏状态…",
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state.error?.let { message ->
                    item("retry") {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(message, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = onRetry, enabled = !state.loading && !state.saving) {
                                Text(if (state.uncertain != null) "重新核对" else "重试")
                            }
                        }
                    }
                }
                items(state.folders, key = { it.name }) { folder ->
                    val selected = folder.name == state.currentFolder
                    ShelfRow(folder.name, if (selected) "当前收藏夹 · ${folder.count} 篇" else "${folder.count} 篇",
                        icon = Icons.Outlined.FolderOpen,
                        enabled = state.permits(ArticleCollectionTarget(folder.name))) { onChoose(folder.name) }
                }
                if (state.currentFolder != null) item("remove") {
                    TextButton(onClick = { onChoose(null) }, modifier = Modifier.fillMaxWidth(),
                        enabled = state.permits(ArticleCollectionTarget(null))) {
                        Text("取消收藏", color = MaterialTheme.colorScheme.error)
                    }
                }
                item("footer") { ShelfHint("可在个人主页的收藏夹中继续整理文章。") }
            }
        }
    }
}
