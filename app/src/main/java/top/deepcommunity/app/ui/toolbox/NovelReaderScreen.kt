package top.deepcommunity.app.ui.toolbox

import top.deepcommunity.app.core.designsystem.component.ChromeBacking
import top.deepcommunity.app.core.designsystem.component.dockSource
import top.deepcommunity.app.core.designsystem.component.rememberDockBackdrop
import top.deepcommunity.app.core.designsystem.component.QuietActivityDots
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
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
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.platform.LocalHapticFeedback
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
import kotlinx.coroutines.flow.onEach
import top.deepcommunity.app.core.designsystem.component.ArticleBlock
import top.deepcommunity.app.core.designsystem.component.ArticleBlockView
import top.deepcommunity.app.core.designsystem.component.ArticleContent
import top.deepcommunity.app.core.designsystem.component.ArticleParser
import top.deepcommunity.app.core.designsystem.component.ArticleReadingTypography
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.ImageViewerDialog
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse

@Composable
internal fun NovelReaderScreen(
    viewModel: NovelReaderViewModel,
    account: NovelSession,
    bookId: String,
    chapterId: String,
    resumeCloud: Boolean = false,
    onCatalog: () -> Unit,
    onChapter: (String) -> Unit,
    onPost: (String) -> Unit,
) {
    var ready by remember(account, bookId) { mutableStateOf<NovelReadingLoad.Ready?>(null) }
    var readyProse by remember(account, bookId) { mutableStateOf(emptyList<ArticleBlock>()) }
    var readerFocused by rememberSaveable(account, bookId) { mutableStateOf(false) }
    var loadError by remember(account, bookId) { mutableStateOf<String?>(null) }
    var fetching by remember(account, bookId) { mutableStateOf(true) }
    var attempt by remember(account, bookId, chapterId) { mutableIntStateOf(0) }
    var preferences by remember(account) { mutableStateOf(viewModel.preferences(account)) }
    var openCatalog by remember(account, bookId) { mutableStateOf(false) }
    var sync by remember(account, bookId) { mutableStateOf<NovelPositionSync?>(null) }
    var syncInitialized by remember(account, bookId) { mutableStateOf(false) }
    var advancedChapter by remember(account, bookId) { mutableStateOf<String?>(null) }
    val closingSync by rememberUpdatedState(sync)
    DisposableEffect(account, bookId) {
        onDispose { viewModel.flushAfterReaderExit(closingSync) }
    }
    BackHandler(onBack = onCatalog)

    LaunchedEffect(account, bookId, chapterId, resumeCloud, attempt) {
        fetching = true
        loadError = null
        when (val result = viewModel.load(account, bookId, chapterId, resumeCloud)) {
            is NovelReadingLoad.Ready -> {
                val post = result.post
                val prose = withContext(Dispatchers.Default) { ArticleParser.parse(post.contentMd, post.contentHtml, post.contentType) }
                val previous = ready
                advancedChapter = result.chapter.id.takeIf { !resumeCloud && previous != null && previous.chapter.id != it }
                if (!syncInitialized) {
                    sync = viewModel.beginPositionSync(account, result.book)
                    syncInitialized = true
                }
                readyProse = prose
                ready = result
            }
            is NovelReadingLoad.Failed -> loadError = result.message
            NovelReadingLoad.Loading -> Unit
        }
        fetching = false
    }
    val theme = novelColors(MaterialTheme.colorScheme, preferences.paper)
    MaterialTheme(colorScheme = theme) {
        Surface(Modifier.fillMaxSize(), color = theme.background, contentColor = theme.onBackground) {
            val current = ready
            if (current == null) {
                NovelReaderStatus(if (fetching) null else loadError, onCatalog, onRetry = { attempt++ })
            } else Box(Modifier.fillMaxSize()) {
                val visibleId = current.chapter.id
                // Keep the old chapter readable while the next request runs;
                // anchor writes always belong to the chapter currently rendered.
                androidx.compose.runtime.key(visibleId) {
                    val cloud = current.book.position.takeIf { resumeCloud && it?.postId == visibleId }
                    val cloudPoint = CloudNovelAnchor.from(cloud)
                    val fallbackResume = remember(account, bookId, visibleId) {
                        viewModel.checkpoint(account, bookId)?.takeIf { it.chapterId == visibleId }?.anchor
                    }
                    val status = sync?.status?.collectAsState()?.value ?: NovelPositionStatus.Idle
                    NovelReaderChapter(
                        current, preferences, parsed = readyProse,
                        focused = readerFocused, onFocusChanged = { readerFocused = it },
                        resume = fallbackResume,
                        cloudResume = cloudPoint,
                        cloudRequested = resumeCloud,
                        deliberateChapterChange = advancedChapter == visibleId,
                        positionStatus = status,
                        onPreferences = {
                            preferences = it.normalized()
                            viewModel.setPreferences(account, preferences)
                        },
                        onCheckpoint = { local, remote ->
                            viewModel.saveCheckpoint(account, bookId, NovelCheckpoint(visibleId, local))
                            if (remote != null) sync?.offer(CloudNovelPosition(visibleId, remote))
                        },
                        onFlush = { sync?.flush() },
                        onCatalog = if (current.book.kind == "long") ({ openCatalog = true }) else onCatalog,
                        onChapter = onChapter, onPost = { onPost(visibleId) },
                    )
                }
                if (fetching && visibleId != chapterId) QuietActivityDots(active = true,
                    modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 52.dp))
                if (!fetching && visibleId != chapterId && loadError != null) {
                    Row(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 12.dp, vertical = 44.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = top.deepcommunity.app.core.designsystem.theme.DeepCorners.Control,
                            color = theme.surfaceVariant) {
                            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("目标章未加载，仍显示原章节", color = theme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium)
                                TextButton(onClick = { attempt++ }) { Text("重试") }
                            }
                        }
                    }
                }
                if (openCatalog) {
                    NovelCatalogSheet(
                        current = current.chapter, bookTitle = current.book.title,
                        canUseBookmarks = account.accountId != null,
                        load = { request ->
                            viewModel.loadCatalog(account, bookId, request.page, request.query, request.bookmarksOnly,
                                around = visibleId.takeIf { request.around })
                        },
                        onDismiss = { openCatalog = false },
                        onChapter = { selected ->
                            openCatalog = false
                            if (selected != visibleId) onChapter(selected)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NovelReaderStatus(error: String? = null, onCatalog: () -> Unit, onRetry: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        TextButton(onClick = onCatalog, modifier = Modifier.padding(start = 6.dp)) { Text("返回书架") }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (error == null) GlassWaitingMark()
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

private data class NovelChapterAnchors(val local: List<String>, val cloud: NovelCloudProjection?)

private fun novelWebSignature(block: ArticleBlock): String = webNovelFingerprint(when (val body = block.content) {
    is ArticleContent.Paragraph -> body.runs.joinToString("") { it.text }
    is ArticleContent.Code -> body.code
    is ArticleContent.TableRow -> body.cells.joinToString("") { cell -> cell.joinToString("") { it.text } }
    is ArticleContent.Picture, ArticleContent.Divider -> ""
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
internal fun NovelReaderChapter(
    page: NovelReadingLoad.Ready,
    preferences: NovelReaderPreferences,
    parsed: List<ArticleBlock>,
    focused: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    resume: NovelAnchor?,
    cloudResume: CloudNovelAnchor?,
    cloudRequested: Boolean,
    deliberateChapterChange: Boolean,
    positionStatus: NovelPositionStatus,
    onPreferences: (NovelReaderPreferences) -> Unit,
    onCheckpoint: (NovelAnchor, CloudNovelAnchor?) -> Unit,
    onFlush: () -> Unit,
    onCatalog: () -> Unit,
    onChapter: (String) -> Unit,
    onPost: () -> Unit,
) {
    val chapterId = page.chapter.id
    val feedback = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val list = rememberLazyListState()
    var showSettings by remember { mutableStateOf(false) }
    var preview by remember(chapterId) { mutableStateOf<String?>(null) }
    val blocks = remember(parsed, page.post.imageUrls) {
        val present = parsed.mapNotNull { (it.content as? ArticleContent.Picture)?.url }.toSet()
        parsed + page.post.imageUrls.orEmpty().mapNotNull(ArticleParser::webUrl).distinct()
            .filterNot { it in present }.map { url -> ArticleBlock(ArticleContent.Picture(url, "章节配图", null)) }
    }
    val title = page.chapter.title.ifBlank { page.post.title }
    val anchorData by produceState<NovelChapterAnchors?>(null, blocks, title, page.post.contentType) {
        val prose = blocks
        value = withContext(Dispatchers.Default) {
            val local = listOf(NovelReaderPolicy.signature("heading:$title")) + prose.map(::novelSignature)
            val plain = page.post.contentMd?.takeIf { it.isNotBlank() } ?: page.post.contentHtml.orEmpty()
            val projection = if (page.post.contentType == "plain") {
                NovelCloudProjection.plain(local, plain, parsed.map { block ->
                    (block.content as? ArticleContent.Paragraph)?.runs?.sumOf { it.text.length } ?: 0
                })
            } else NovelCloudProjection.rich(local, prose.map(::novelWebSignature))
            NovelChapterAnchors(local, projection)
        }
    }
    val signatures = anchorData?.local.orEmpty()
    var cloudHint by remember(chapterId, cloudRequested) {
        mutableStateOf(if (cloudRequested && cloudResume == null) "云端进度不可用，已保留本机位置" else null)
    }
    var initialResolved by remember(chapterId) { mutableStateOf(false) }
    var pendingAnchor by remember(chapterId) { mutableStateOf(resume) }
    var restorePass by remember(chapterId) { mutableIntStateOf(0) }
    var isRestoring by remember(chapterId) { mutableStateOf(resume != null || cloudResume != null) }
    var dirtyScroll by remember(chapterId) { mutableStateOf(false) }

    fun checkpoint() {
        if (isRestoring || !dirtyScroll) return
        val anchor = visibleNovelAnchor(list, signatures) ?: return
        dirtyScroll = false
        onCheckpoint(anchor, anchorData?.cloud?.capture(anchor))
    }

    fun updatePreferences(value: NovelReaderPreferences) {
        if (value.size != preferences.size || value.spacing != preferences.spacing || value.paper != preferences.paper) {
            checkpoint()
            val anchor = pendingAnchor ?: visibleNovelAnchor(list, signatures)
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
        var saved = pendingAnchor
        if (!initialResolved) {
            initialResolved = true
            if (cloudResume != null) {
                val mapped = anchorData?.cloud?.restore(cloudResume)
                cloudHint = when {
                    mapped == null -> "云端段落无法定位，已保留本机位置"
                    !mapped.exactText -> "两端排版或章节内容不同，已定位到相近段落"
                    else -> null
                }
                if (mapped != null) saved = mapped.local
            }
            if (deliberateChapterChange && saved == null && signatures.size > 1) {
                val firstProse = NovelAnchor(1, 0, signatures[1])
                onCheckpoint(firstProse, anchorData?.cloud?.capture(firstProse))
            }
        }
        if (saved != null) {
            val index = NovelReaderPolicy.restoreIndex(saved, signatures)
            list.scrollToItem(index)
            // Keep the existing precise device-local paragraph offset.
            withFrameNanos { }
            val height = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size ?: 0
            if (height > 0 && signatures[index] == saved.signature) {
                list.scrollToItem(index, NovelReaderPolicy.offset(saved.fraction, height))
            }
            pendingAnchor = null
        }
        isRestoring = false
    }
    LaunchedEffect(chapterId, signatures) {
        if (signatures.isEmpty()) return@LaunchedEffect
        snapshotFlow { Triple(list.isScrollInProgress, isRestoring, visibleNovelAnchor(list, signatures)) }
            .onEach { (scrolling, restoring, anchor) ->
                if (!restoring && scrolling && anchor != null) dirtyScroll = true
            }
            .debounce(500)
            .collect { checkpoint() }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val finishPosition by rememberUpdatedState<() -> Unit>({ checkpoint(); onFlush() })
    DisposableEffect(chapterId, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) finishPosition()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            finishPosition()
        }
    }
    val positionNote = when (positionStatus) {
        NovelPositionStatus.Conflict -> "云端进度已变化，本机位置已保留。回书架重新打开后再同步。"
        NovelPositionStatus.Unavailable -> "本章云端位置不可用，本机位置已保留。"
        NovelPositionStatus.LocalOnly -> "未确认云端同步，本机位置已保留。"
        NovelPositionStatus.Saved -> cloudHint ?: "阅读进度已同步"
        else -> cloudHint
    }

    val motion = rememberThemeMotionAllowed()
    val reveal = remember(chapterId) { Animatable(if (motion && deliberateChapterChange) 0f else 1f) }
    LaunchedEffect(chapterId, motion) {
        if (motion) reveal.animateTo(1f, tween(165, easing = DeepMotion.glide)) else reveal.snapTo(1f)
    }
    val reading = remember(preferences.size, preferences.spacing) {
        ArticleReadingTypography(preferences.size, preferences.lineMultiplier)
    }
    var autoHidden by remember(chapterId) { mutableStateOf(false) }
    val chromeVisible = !focused && !autoHidden
    val travel = remember(chapterId) { NovelReaderChromeTravel() }
    val density = LocalDensity.current.density
    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    val blockedScroll by rememberUpdatedState(isRestoring || showSettings || preview != null ||
        focused || autoHidden || accessibility?.isTouchExplorationEnabled == true)
    val scrollChrome = remember(chapterId, density) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (travel.shouldHide(consumed.x / density, consumed.y / density,
                    source == NestedScrollSource.UserInput, blockedScroll)) autoHidden = true
                return Offset.Zero
            }
        }
    }
    val toggleChrome by rememberUpdatedState<() -> Unit>({
        if (focused) { autoHidden = false; onFocusChanged(false) }
        else autoHidden = chromeVisible
        travel.reset()
    })
    val tapEnabled by rememberUpdatedState(!isRestoring && !showSettings && preview == null)
    // Protect interactive rows even if child link or image input changes.
    val protectedRows = remember(blocks) {
        blocks.map { block -> when (val body = block.content) {
            is ArticleContent.Paragraph -> body.runs.any { it.style.link != null }
            ArticleContent.Divider -> false
            else -> true
        } }
    }
    val protectAt by rememberUpdatedState<(Offset) -> Boolean>({ point ->
        val info = list.layoutInfo
        val row = info.visibleItemsInfo.firstOrNull {
            val top = it.offset + info.beforeContentPadding
            point.y >= top && point.y < top + it.size
        }
        row?.let { protectedRows.getOrNull(it.index - 1) } == true
    })
    NovelScreenAwakeLease(optedIn = preferences.keepAwake, chapterReady = blocks.isNotEmpty())
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).clipToBounds()) {
        val stacked = maxWidth < 345.dp || LocalDensity.current.fontScale >= 1.30f
        // Stable content padding belongs to the chapter, not to animated chrome.
        val (topSpace, bottomSpace) = with(LocalDensity.current) {
            val buttonRow = maxOf(48.dp, 18.sp.toDp() + 20.dp)
            val titleRow = if (stacked) 22.sp.toDp() + 8.dp else 0.dp
            val statusRow = 28.sp.toDp() + 8.dp
            (buttonRow + titleRow + statusRow + 8.dp) to (maxOf(buttonRow, if (stacked) 40.sp.toDp() + 12.dp else buttonRow) + 12.dp)
        }
        val proseScene = if (focused) null else rememberDockBackdrop()
        FeatheredLazyColumn(state = list,
            modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 690.dp).fillMaxSize()
                .testTag("novel-reader-prose").dockSource(proseScene).nestedScroll(scrollChrome)
                .observeNovelChromeTap(
                    enabled = { tapEnabled && !list.isScrollInProgress },
                    protectedAt = { protectAt(it) },
                    onDown = travel::reset, onTap = { toggleChrome() },
                ).semantics {
                    customActions = listOf(CustomAccessibilityAction(
                        if (chromeVisible) "收起阅读工具" else "显示阅读工具"
                    ) { toggleChrome(); true })
                }.graphicsLayer {
                val amount = if (motion) reveal.value else 1f
                alpha = .87f + .13f * amount
                translationY = 7.dp.toPx() * (1f - amount)
            }, contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = topSpace, bottom = bottomSpace)) {
            item(key = "chapter-heading") {
                Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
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
        val topEnter = if (motion) slideInVertically(tween(275, easing = DeepMotion.glide)) { -it } +
            fadeIn(tween(225, easing = DeepMotion.glide)) else androidx.compose.animation.EnterTransition.None
        val topExit = if (motion) slideOutVertically(tween(235, easing = DeepMotion.glide)) { -it } +
            fadeOut(tween(200, easing = DeepMotion.glide)) else androidx.compose.animation.ExitTransition.None
        val bottomEnter = if (motion) slideInVertically(tween(275, easing = DeepMotion.glide)) { it } +
            fadeIn(tween(225, easing = DeepMotion.glide)) else androidx.compose.animation.EnterTransition.None
        val bottomExit = if (motion) slideOutVertically(tween(235, easing = DeepMotion.glide)) { it } +
            fadeOut(tween(200, easing = DeepMotion.glide)) else androidx.compose.animation.ExitTransition.None
        val controlPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
        val chromeShape = RoundedCornerShape(9.dp)
        val chromeBorder = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = .65f))
        AnimatedVisibility(chromeVisible, modifier = Modifier.align(Alignment.TopCenter),
            enter = topEnter, exit = topExit) {
            Surface(Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp)
                .testTag("novel-reader-top-tools"),
                shape = chromeShape, color = colors.surface, border = chromeBorder) {
                Box {
                    ChromeBacking(proseScene, colors.surface, 9.dp, reading = true)
                    Column {
                        if (stacked) {
                            Text(page.book.title, Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp),
                                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (stacked) Arrangement.SpaceBetween else Arrangement.Start) {
                            TextButton(enabled = chromeVisible, contentPadding = controlPadding,
                                onClick = { feedback.givePulse(Pulse.Selection); checkpoint(); onCatalog() }) {
                                Text(if (page.book.kind == "long") "目录" else "书架", maxLines = 1)
                            }
                            if (!stacked) Text(page.book.title, Modifier.weight(1f).padding(horizontal = 2.dp),
                                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            TextButton(enabled = chromeVisible, contentPadding = controlPadding, onClick = { showSettings = true }) {
                                Text("排版", maxLines = 1)
                            }
                            TextButton(enabled = chromeVisible, contentPadding = controlPadding,
                                onClick = { feedback.givePulse(Pulse.ToggleOn); onFocusChanged(true) }) { Text("专注", maxLines = 1) }
                        }
                        Text(positionNote ?: "轻触正文中央，显示或收起阅读工具", color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 5.dp),
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        AnimatedVisibility(chromeVisible, modifier = Modifier.align(Alignment.BottomCenter),
            enter = bottomEnter, exit = bottomExit) {
            Surface(Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp)
                .testTag("novel-reader-bottom-tools"),
                shape = chromeShape, color = colors.surface, border = chromeBorder) {
                Box {
                    ChromeBacking(proseScene, colors.surface, 9.dp, reading = true)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(enabled = chromeVisible && page.previous != null, modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp), onClick = {
                            page.previous?.let { feedback.givePulse(Pulse.Selection); checkpoint(); onChapter(it.id) }
                        }) { Text("上一章", maxLines = if (stacked) 2 else 1) }
                        TextButton(enabled = chromeVisible, modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                            onClick = { checkpoint(); onPost() }) { Text("查看原帖", maxLines = if (stacked) 2 else 1) }
                        TextButton(enabled = chromeVisible && page.next != null, modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp), onClick = {
                            page.next?.let { feedback.givePulse(Pulse.Selection); checkpoint(); onChapter(it.id) }
                        }) { Text("下一章", maxLines = if (stacked) 2 else 1) }
                    }
                }
            }
        }
        AnimatedVisibility(focused, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 6.dp),
            enter = if (motion) fadeIn(tween(155)) else androidx.compose.animation.EnterTransition.None,
            exit = if (motion) fadeOut(tween(110)) else androidx.compose.animation.ExitTransition.None) {
            Surface(shape = chromeShape, color = colors.surface, border = chromeBorder) {
                TextButton(onClick = { feedback.givePulse(Pulse.ToggleOff); autoHidden = false; onFocusChanged(false) },
                    contentPadding = controlPadding) { Text("显示阅读工具", style = MaterialTheme.typography.labelMedium) }
            }
        }
    }
    if (showSettings) NovelReaderSettings(preferences, ::updatePreferences) { showSettings = false }
    preview?.let { url -> ImageViewerDialog(imageUrl = url, cacheSessionMedia = true, onDismissRequest = { preview = null }) }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun NovelReaderSettings(preferences: NovelReaderPreferences, onChange: (NovelReaderPreferences) -> Unit, onDismiss: () -> Unit) {
    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 530.dp).featheredVerticalScroll(rememberScrollState())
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
