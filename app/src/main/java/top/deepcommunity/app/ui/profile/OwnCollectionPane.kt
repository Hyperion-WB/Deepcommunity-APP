package top.deepcommunity.app.ui.profile

import androidx.compose.foundation.layout.size
import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
import top.deepcommunity.app.core.designsystem.component.MicroIcon
import androidx.compose.foundation.interaction.MutableInteractionSource
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import top.deepcommunity.app.core.designsystem.component.viewportTopFeather
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.ListSkeleton
import top.deepcommunity.app.core.designsystem.component.communityRow
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.ui.home.PostCard

private sealed interface CollectionSheet {
    data object Manager : CollectionSheet
    data class Folder(val name: String) : CollectionSheet
    data class Name(val previous: String?) : CollectionSheet
    data class Merge(val source: String) : CollectionSheet
    data class Delete(val name: String) : CollectionSheet
    data class Move(val post: PostItemDto) : CollectionSheet
}

@Composable
internal fun OwnCollectionPane(
    state: OwnShelfState,
    viewModel: OwnShelfViewModel,
    listState: LazyListState,
    onOpenPost: (String) -> Unit,
) {
    var previewUrl by rememberSaveable { mutableStateOf<String?>(null) }
    top.deepcommunity.app.core.designsystem.component.ImageViewerDialog(previewUrl, cacheSessionMedia = true) { previewUrl = null }
    var selectedFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var sheet by remember { mutableStateOf<CollectionSheet?>(null) }
    val scope = rememberCoroutineScope()
    val currentFolder = selectedFolder?.takeIf { name ->
        state.folders == null || state.folders.any { it.name == name } ||
            state.posts.orEmpty().any { (it.collectionGroupName ?: DEFAULT_COLLECTION_FOLDER) == name }
    }
    val folders = state.folders.orEmpty()
    val posts = remember(state.posts, currentFolder) {
        state.posts.orEmpty().filter { currentFolder == null || (it.collectionGroupName ?: DEFAULT_COLLECTION_FOLDER) == currentFolder }
    }
    val busy = state.saving || state.loadingCollections || state.loadingSeries
    val open: (CollectionSheet?) -> Unit = {
        viewModel.clearActionError()
        sheet = it
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("收藏夹", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { open(CollectionSheet.Manager) }) {
                Icon(Icons.Outlined.FolderOpen, null)
                Text("管理", Modifier.padding(start = 6.dp))
            }
        }
        if (folders.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item("all") {
                    FilterChip(selected = currentFolder == null, onClick = {
                        selectedFolder = null
                        scope.launch { listState.scrollToItem(0) }
                    }, label = { Text("全部收藏") })
                }
                items(folders, key = { "folder:${it.name}" }) { folder ->
                    FilterChip(selected = currentFolder == folder.name, onClick = {
                        selectedFolder = folder.name
                        scope.launch { listState.scrollToItem(0) }
                    }, label = {
                        Text("${folder.name} · ${folder.count}", Modifier.widthIn(max = 210.dp),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    })
                }
            }
        }
        state.collectionError?.let { ShelfRetry(it, onRetry = { viewModel.refreshCollections() }) }
        if (state.loadingCollections && state.posts != null) GlassProgress(Modifier.fillMaxWidth())
        if (state.posts == null && state.collectionError == null) {
            ListSkeleton(feed = true)
        } else if (posts.isEmpty() && state.posts != null && !state.loadingCollections) {
            ShelfHint(if (currentFolder == null) "还没有收藏文章。" else "这个收藏夹暂无可查看的文章。")
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().viewportTopFeather { listState.canScrollBackward },
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(posts, key = { it.id }, contentType = { "collection" }) { post ->
                    Column {
                        PostCard(post = post, onClick = { onOpenPost(post.id) }, onLikeClick = null,
                            onImageClick = { previewUrl = it }, enablePeek = true)
                        Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(post.collectionGroupName ?: DEFAULT_COLLECTION_FOLDER, Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            GlassIconButton(onClick = { open(CollectionSheet.Move(post)) }, enabled = !busy && state.folders != null) {
                                Icon(Icons.AutoMirrored.Outlined.DriveFileMove, "移动「${post.title}」到收藏夹")
                            }
                        }
                    }
                }
            }
        }
    }

    val step = sheet ?: return
    val title = when (step) {
        CollectionSheet.Manager -> "管理收藏夹"
        is CollectionSheet.Folder -> step.name
        is CollectionSheet.Name -> if (step.previous == null) "新建收藏夹" else "重命名收藏夹"
        is CollectionSheet.Merge -> "合并收藏夹"
        is CollectionSheet.Delete -> "删除收藏夹"
        is CollectionSheet.Move -> "移动到收藏夹"
    }
    var nameInput by remember(step) { mutableStateOf((step as? CollectionSheet.Name)?.previous.orEmpty()) }
    val footerBack: () -> Unit = {
        when (step) {
            CollectionSheet.Manager, is CollectionSheet.Move -> open(null)
            is CollectionSheet.Folder -> open(CollectionSheet.Manager)
            is CollectionSheet.Name -> if (step.previous == null) open(CollectionSheet.Manager) else open(CollectionSheet.Folder(step.previous))
            is CollectionSheet.Merge -> open(CollectionSheet.Folder(step.source))
            is CollectionSheet.Delete -> open(CollectionSheet.Folder(step.name))
        }
    }
    ShelfSheet(title, state, dismiss = { open(null) }, back = footerBack, resetKey = step) {
        when (step) {
            CollectionSheet.Manager -> {
                state.collectionError?.let { error -> item("failure") { ShelfRetry(error, onRetry = { viewModel.refreshCollections() }) } }
                item("new") {
                    ShelfRow("新建收藏夹", icon = Icons.Outlined.CreateNewFolder, enabled = !busy) {
                        open(CollectionSheet.Name(null))
                    }
                }
                items(folders, key = { it.name }) { folder ->
                    ShelfRow(folder.name, "${folder.count} 篇", enabled = !busy && folder.name != DEFAULT_COLLECTION_FOLDER) {
                        open(CollectionSheet.Folder(folder.name))
                    }
                }
                item("default-note") { ShelfHint("移除收藏夹不会取消收藏，里面的文章会回到默认收藏。") }
            }
            is CollectionSheet.Folder -> {
                val supportsPath = folderSupportsPathActions(step.name)
                item("rename") { ShelfRow("重命名", enabled = !busy && supportsPath) { open(CollectionSheet.Name(step.name)) } }
                item("merge") { ShelfRow("合并到其他收藏夹", enabled = !busy) { open(CollectionSheet.Merge(step.name)) } }
                item("delete") { ShelfRow("删除收藏夹", enabled = !busy && supportsPath) { open(CollectionSheet.Delete(step.name)) } }
                if (!supportsPath) item("legacy-name") { ShelfHint("这个旧名称只能通过「合并」整理。") }
            }
            is CollectionSheet.Name -> {
                val clean = normalizedNewFolderName(nameInput)
                item("name") {
                    OutlinedTextField(nameInput, {
                        if (it.profileCodePointLength() <= COLLECTION_FOLDER_NAME_MAX) nameInput = it
                    }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, label = { Text("收藏夹名称") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        supportingText = { Text("最多 32 个字，不使用斜杠或尖括号。") })
                }
                item("save") {
                    TextButton(enabled = !busy && clean != null && clean != step.previous,
                        onClick = {
                            if (step.previous == null) viewModel.createFolder(nameInput) { open(CollectionSheet.Manager) }
                            else viewModel.renameFolder(step.previous, nameInput) { newName ->
                                if (selectedFolder == step.previous) selectedFolder = newName
                                open(CollectionSheet.Manager)
                            }
                        }) { Text("保存收藏夹") }
                }
            }
            is CollectionSheet.Merge -> {
                item("hint") { ShelfHint("选择要合并到的收藏夹。「${step.source}」中的文章会移过去，原收藏夹会移除。") }
                items(folders.filterNot { it.name == step.source }, key = { it.name }) { target ->
                    ShelfRow(target.name, "${target.count} 篇", enabled = !busy) {
                        viewModel.mergeFolder(step.source, target.name) {
                            if (selectedFolder == step.source) selectedFolder = target.name
                            open(CollectionSheet.Manager)
                        }
                    }
                }
            }
            is CollectionSheet.Delete -> {
                item("warning") { ShelfHint("删除「${step.name}」？里面的文章会移至默认收藏，不会被取消收藏。") }
                item("remove") {
                    TextButton(enabled = !busy, onClick = {
                        viewModel.deleteFolder(step.name) {
                            if (selectedFolder == step.name) selectedFolder = DEFAULT_COLLECTION_FOLDER
                            open(CollectionSheet.Manager)
                        }
                    }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
                }
            }
            is CollectionSheet.Move -> {
                item("post") { ShelfHint(step.post.title) }
                items(folders, key = { it.name }) { target ->
                    val current = target.name == (step.post.collectionGroupName ?: DEFAULT_COLLECTION_FOLDER)
                    ShelfRow(target.name, if (current) "当前位置" else "${target.count} 篇", enabled = !busy && !current) {
                        viewModel.moveToFolder(step.post, target.name) { open(null) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShelfSheet(
    title: String,
    state: OwnShelfState,
    dismiss: () -> Unit,
    back: () -> Unit,
    resetKey: Any,
    content: LazyListScope.() -> Unit,
) {
    GlassBottomSheet(onDismissRequest = { if (!state.saving) dismiss() }) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.78f).navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = back, enabled = !state.saving) { Text("返回") }
            }
            if (state.saving) GlassProgress(Modifier.fillMaxWidth())
            state.actionError?.let {
                Text(it, Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.error)
            }
            key(resetKey) {
                LazyColumn(state = rememberLazyListState(), modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
            }
        }
    }
}

@Composable
internal fun ShelfRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val touch = remember { MutableInteractionSource() }
    val ink = rememberMicroIconPress(touch, enabled)
    Row(
        Modifier.fillMaxWidth().communityRow().clickable(interactionSource = touch, indication = null, enabled = enabled, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        icon?.let { MicroIcon(it, null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary, ink) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (enabled) MicroIcon(Icons.Outlined.ChevronRight, null, Modifier.size(24.dp), MaterialTheme.colorScheme.onSurfaceVariant, ink)
    }
}

@Composable
internal fun ShelfHint(text: String) {
    Text(text, Modifier.padding(horizontal = 6.dp, vertical = 9.dp), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun ShelfRetry(message: String, onRetry: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = onRetry) { Text("重试") }
    }
}
