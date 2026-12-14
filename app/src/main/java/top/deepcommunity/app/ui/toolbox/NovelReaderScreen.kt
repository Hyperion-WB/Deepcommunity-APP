package top.deepcommunity.app.ui.toolbox

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import top.deepcommunity.app.core.designsystem.component.ArticleBlock
import top.deepcommunity.app.core.designsystem.component.ArticleBlockView
import top.deepcommunity.app.core.designsystem.component.ArticleContent
import top.deepcommunity.app.core.designsystem.component.ArticleParser
import top.deepcommunity.app.core.designsystem.component.ArticleReadingTypography
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.ImageViewerDialog
import top.deepcommunity.app.core.designsystem.component.rememberArticleBlocks
import top.deepcommunity.app.core.designsystem.component.contentWave
import top.deepcommunity.app.core.designsystem.component.rememberContentWave
import top.deepcommunity.app.core.designsystem.theme.DeepMotion

@Composable
internal fun NovelReaderScreen(
    viewModel: NovelReaderViewModel,
    account: NovelSession,
    bookId: String,
    chapterId: String,
    onCatalog: () -> Unit,
    onChapter: (String) -> Unit,
    onPost: (String) -> Unit,
) {
    var content by remember(account, bookId, chapterId) { mutableStateOf<NovelReadingLoad>(NovelReadingLoad.Loading) }
    var attempt by remember(account, bookId, chapterId) { mutableIntStateOf(0) }
    var preferences by remember(account) { mutableStateOf(viewModel.preferences(account)) }
    BackHandler(onBack = onCatalog)

    LaunchedEffect(account, bookId, chapterId, attempt) {
        content = NovelReadingLoad.Loading
        content = viewModel.load(account, bookId, chapterId)
    }
    val theme = novelColors(MaterialTheme.colorScheme, preferences.paper)
    MaterialTheme(colorScheme = theme) {
        Surface(Modifier.fillMaxSize(), color = theme.background, contentColor = theme.onBackground) {
            when (val current = content) {
                NovelReadingLoad.Loading -> NovelReaderStatus(onCatalog = onCatalog)
                is NovelReadingLoad.Failed -> NovelReaderStatus(current.message, onCatalog, onRetry = { attempt++ })
                is NovelReadingLoad.Ready -> NovelReaderChapter(
                    current, preferences,
                    resume = remember(account, bookId, chapterId) {
                        viewModel.checkpoint(account, bookId)?.takeIf { it.chapterId == chapterId }?.anchor
                    },
                    onPreferences = {
                        preferences = it.normalized()
                        viewModel.setPreferences(account, preferences)
                    },
                    onCheckpoint = { viewModel.saveCheckpoint(account, bookId, NovelCheckpoint(chapterId, it)) },
                    onCatalog = onCatalog, onChapter = onChapter, onPost = { onPost(chapterId) },
                )
            }
        }
    }
}

@Composable
private fun NovelReaderStatus(error: String? = null, onCatalog: () -> Unit, onRetry: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        TextButton(onClick = onCatalog, modifier = Modifier.padding(start = 6.dp)) { Text("返回书架") }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (error == null) CircularProgressIndicator()
            else Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(error, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRetry) { Text("重新加载") }
            }
        }
    }
}

private fun novelColors(base: ColorScheme, paper: NovelPaper): ColorScheme {
    if (paper == NovelPaper.System) return base
    val page: Color
    val ink: Color
    val soft: Color
    val accent: Color
    val onAccent: Color
    when (paper) {
        NovelPaper.Paper -> {
            page = Color(0xFFFBFAF7); ink = Color(0xFF26221B); soft = Color(0xFFF0EDE6)
            accent = Color(0xFF3F567F); onAccent = Color.White
        }
        NovelPaper.Sepia -> {
            page = Color(0xFFF2E7D0); ink = Color(0xFF302618); soft = Color(0xFFEAD9B9)
            accent = Color(0xFF704316); onAccent = Color.White
        }
        NovelPaper.Night -> {
            page = Color(0xFF171A1E); ink = Color(0xFFF0E9DB); soft = Color(0xFF262A30)
            accent = Color(0xFFB8CDFB); onAccent = page
        }
        NovelPaper.System -> return base
    }
    return base.copy(
        background = page, onBackground = ink, surface = page, onSurface = ink,
        surfaceVariant = soft, onSurfaceVariant = ink,
        surfaceContainer = soft, surfaceContainerHigh = soft, surfaceContainerHighest = soft,
        outlineVariant = ink.copy(alpha = .20f), primary = accent, onPrimary = onAccent,
        secondaryContainer = soft, onSecondaryContainer = ink, primaryContainer = soft, onPrimaryContainer = ink,
    )
}

private fun novelSignature(block: ArticleBlock): String = NovelReaderPolicy.signature(when (val body = block.content) {
    is ArticleContent.Paragraph -> body.runs.joinToString("") { it.text }
    is ArticleContent.Picture -> "picture:" + body.url
    is ArticleContent.Code -> body.code
    is ArticleContent.TableRow -> body.cells.joinToString("|") { cell -> cell.joinToString("") { it.text } }
    ArticleContent.Divider -> "divider"
})

private fun visibleNovelAnchor(list: LazyListState, signatures: List<String>): NovelAnchor? {
    val index = list.firstVisibleItemIndex
    val hash = signatures.getOrNull(index) ?: return null
    val row = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return null
    if (row.size <= 0) return null
    return NovelAnchor(index, NovelReaderPolicy.fraction(list.firstVisibleItemScrollOffset, row.size), hash)
}

@Composable
private fun NovelScreenAwakeLease(optedIn: Boolean, chapterReady: Boolean) {
    if (!optedIn || !chapterReady) return
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // A dedicated, noninteractive View contributes its screen-on flag only
    // while attached. Never change the Activity window flag (other screens may own it).
    val lease = remember(context) {
        View(context).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
    }
    DisposableEffect(lifecycle, lease) {
        val observer = LifecycleEventObserver { _, _ ->
            lease.keepScreenOn = NovelReaderPolicy.keepScreenOn(optedIn, chapterReady,
                lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        }
        lifecycle.addObserver(observer)
        lease.keepScreenOn = NovelReaderPolicy.keepScreenOn(optedIn, chapterReady,
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        onDispose {
            lifecycle.removeObserver(observer)
            lease.keepScreenOn = false
        }
    }
    AndroidView(factory = { lease }, modifier = Modifier.size(1.dp))
}

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
private fun NovelReaderChapter(
    page: NovelReadingLoad.Ready,
    preferences: NovelReaderPreferences,
    resume: NovelAnchor?,
    onPreferences: (NovelReaderPreferences) -> Unit,
    onCheckpoint: (NovelAnchor) -> Unit,
    onCatalog: () -> Unit,
    onChapter: (String) -> Unit,
    onPost: () -> Unit,
) {
    val chapterId = page.chapter.id
    val colors = MaterialTheme.colorScheme
    val list = rememberLazyListState()
    var focused by rememberSaveable { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var preview by remember(chapterId) { mutableStateOf<String?>(null) }
    val parsed = rememberArticleBlocks(page.post.contentMd, page.post.contentHtml, page.post.contentType)
    val blocks = remember(parsed, page.post.imageUrls) {
        if (parsed == null) null else {
            val present = parsed.mapNotNull { (it.content as? ArticleContent.Picture)?.url }.toSet()
            parsed + page.post.imageUrls.orEmpty().mapNotNull(ArticleParser::webUrl).distinct()
                .filterNot { it in present }
                .map { url -> ArticleBlock(ArticleContent.Picture(url, "章节配图", null)) }
        }
    }
    val title = page.chapter.title.ifBlank { page.post.title }
    val signatures by produceState(emptyList<String>(), blocks, title) {
        value = withContext(Dispatchers.Default) {
            if (blocks == null) emptyList()
            else listOf(NovelReaderPolicy.signature("heading:$title")) + blocks.map(::novelSignature)
        }
    }
    var pendingAnchor by remember(chapterId) { mutableStateOf(resume) }
    var restorePass by remember(chapterId) { mutableIntStateOf(0) }
    var isRestoring by remember(chapterId) { mutableStateOf(resume != null) }

    fun checkpoint() {
        if (!isRestoring) visibleNovelAnchor(list, signatures)?.let(onCheckpoint)
    }

    fun updatePreferences(value: NovelReaderPreferences) {
        if (value.size != preferences.size || value.spacing != preferences.spacing) {
            val anchor = visibleNovelAnchor(list, signatures)
            if (anchor != null) {
                pendingAnchor = anchor
                isRestoring = true
                restorePass++
            }
        }
        onPreferences(value)
    }

    LaunchedEffect(chapterId, signatures, restorePass) {
        if (signatures.isEmpty()) return@LaunchedEffect
        val saved = pendingAnchor
        if (saved != null) {
            val index = NovelReaderPolicy.restoreIndex(saved, signatures)
            list.scrollToItem(index)
            // Lazy rows report their measured size on the next frame; restore a fraction,
            // not an old pixel offset, so font changes and device density do not corrupt place.
            withFrameNanos { }
            val height = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size ?: 0
            if (height > 0 && signatures[index] == saved.signature) {
                list.scrollToItem(index, NovelReaderPolicy.offset(saved.fraction, height))
            }
            pendingAnchor = null
        }
        isRestoring = false
    }
    LaunchedEffect(chapterId, signatures, isRestoring) {
        if (signatures.isEmpty() || isRestoring) return@LaunchedEffect
        snapshotFlow { visibleNovelAnchor(list, signatures) }.filterNotNull().debounce(500)
            .collect { onCheckpoint(it) }
    }
    DisposableEffect(chapterId, signatures) {
        onDispose {
            // last-minute Back or load of the next chapter should not lose a debounced position
            checkpoint()
        }
    }

    val headingWave = rememberContentWave(active = true, contentReady = blocks != null, key = chapterId)
    Box(Modifier.fillMaxSize()) {
        NovelScreenAwakeLease(optedIn = preferences.keepAwake, chapterReady = !blocks.isNullOrEmpty())
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(visible = !focused,
                enter = expandVertically(tween(205, easing = DeepMotion.glide)) + fadeIn(tween(160)),
                exit = shrinkVertically(tween(185, easing = DeepMotion.glide)) + fadeOut(tween(120))
            ) {
                Column {
                    Row(
                        Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { checkpoint(); onCatalog() }) { Text(if (page.book.kind == "long") "目录" else "书架") }
                        Text(
                            page.book.title, Modifier.weight(1f).padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        TextButton(onClick = { showSettings = true }) { Text("排版") }
                        TextButton(onClick = { focused = true }) { Text("专注") }
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }

            if (blocks == null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            } else {
                val reading = remember(preferences.size, preferences.spacing) {
                    ArticleReadingTypography(preferences.size, preferences.lineMultiplier)
                }
                LazyColumn(
                    state = list, modifier = Modifier.widthIn(max = 690.dp).fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp),
                ) {
                    item(key = "chapter-heading") {
                        Column(Modifier.fillMaxWidth().then(if (resume == null) Modifier.contentWave(headingWave, 0) else Modifier)
                            .padding(bottom = 12.dp)) {
                            if (page.book.kind == "long") {
                                Text("第 " + page.chapter.number + " 章", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                    itemsIndexed(blocks, key = { index, _ -> "prose:$index" }, contentType = { _, block -> block.content::class }) { _, block ->
                        ArticleBlockView(block, reading = reading) { preview = it }
                    }
                    if (blocks.isEmpty()) item(key = "empty-content") {
                        Text("暂无正文。", color = colors.onSurfaceVariant, modifier = Modifier.padding(vertical = 14.dp))
                    }
                }
            }
            if (focused) {
                TextButton(onClick = { focused = false }) { Text("显示阅读工具") }
            } else {
                HorizontalDivider(color = colors.outlineVariant)
                Row(
                    Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(enabled = page.previous != null, onClick = {
                        page.previous?.let { checkpoint(); onChapter(it.id) }
                    }) { Text("上一章") }
                    TextButton(onClick = { checkpoint(); onPost() }) { Text("查看原帖") }
                    TextButton(enabled = page.next != null, onClick = {
                        page.next?.let { checkpoint(); onChapter(it.id) }
                    }) { Text("下一章") }
                }
            }
        }
    }
    if (showSettings) NovelReaderSettings(preferences, ::updatePreferences) { showSettings = false }
    preview?.let { url -> ImageViewerDialog(imageUrl = url, onDismissRequest = { preview = null }) }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun NovelReaderSettings(preferences: NovelReaderPreferences, onChange: (NovelReaderPreferences) -> Unit, onDismiss: () -> Unit) {
    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 530.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("阅读排版", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("字号 " + preferences.size, Modifier.weight(1f))
                TextButton(
                    enabled = preferences.size > NovelReaderPreferences.MIN_SIZE,
                    onClick = { onChange(preferences.copy(size = preferences.size - 2)) },
                ) { Text("缩小") }
                TextButton(
                    enabled = preferences.size < NovelReaderPreferences.MAX_SIZE,
                    onClick = { onChange(preferences.copy(size = preferences.size + 2)) },
                ) { Text("放大") }
            }
            Text("行间距")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NovelReaderPreferences.LINE_LABELS.forEachIndexed { index, title ->
                    FilterChip(selected = preferences.spacing == index, onClick = { onChange(preferences.copy(spacing = index)) },
                        label = { Text(title) })
                }
            }
            Text("阅读背景")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NovelPaper.entries.forEach { paper ->
                    FilterChip(selected = preferences.paper == paper, onClick = { onChange(preferences.copy(paper = paper)) },
                        label = { Text(paper.label) })
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("阅读时保持亮屏", Modifier.weight(1f))
                Switch(
                    checked = preferences.keepAwake, onCheckedChange = { onChange(preferences.copy(keepAwake = it)) },
                    modifier = Modifier.semantics { contentDescription = "阅读时保持亮屏" },
                )
            }
            AnimatedVisibility(visible = preferences.keepAwake,
                enter = expandVertically(tween(180, easing = DeepMotion.glide)) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(160, easing = DeepMotion.glide)) + fadeOut(tween(120)),
            ) {
                Text("仅在章节正文打开且应用处于前台时保持亮屏。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { onChange(NovelReaderPreferences(keepAwake = preferences.keepAwake)) }) { Text("恢复默认排版") }
            Spacer(Modifier.height(8.dp))
        }
    }
}
