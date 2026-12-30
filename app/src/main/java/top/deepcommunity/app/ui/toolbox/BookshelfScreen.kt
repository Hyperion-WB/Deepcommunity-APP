package top.deepcommunity.app.ui.toolbox

import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.IconAccent
import top.deepcommunity.app.core.designsystem.component.LocalGlyphSignal
import top.deepcommunity.app.core.designsystem.component.MicroIcon
import androidx.compose.material3.LocalContentColor
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import android.widget.Toast
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.graphics.graphicsLayer
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlyphFilledTonalButton as FilledTonalButton
import androidx.compose.material3.Surface
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import top.deepcommunity.app.data.model.BookChapterDto
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.GlassSearchField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import top.deepcommunity.app.core.media.rememberSessionArtwork
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.communityRow
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.BookDetailDto
import top.deepcommunity.app.data.model.BookItemDto

/**
 * 原生社区书架页面：作品目录与独立阅读页，保留返回原帖的互动入口。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookshelfScreen(
    onBackClick: () -> Unit,
    onPostClick: (String) -> Unit,
    onWriteWork: (String?) -> Unit = {},
    active: Boolean = true,
    viewModel: ToolboxViewModel = hiltViewModel(),
    reader: NovelReaderViewModel = hiltViewModel(),
    management: BookManagementViewModel = hiltViewModel(),
    initialBookId: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val repo = viewModel.communityRepo
    val accountGeneration by reader.accountGeneration.collectAsState()
    val readingAccount = remember(accountGeneration) { reader.session() }
    var readingBookId by rememberSaveable(accountGeneration) { mutableStateOf<String?>(null) }
    var readingChapterId by rememberSaveable(accountGeneration) { mutableStateOf<String?>(null) }
    var readingCloud by rememberSaveable(accountGeneration) { mutableStateOf(false) }
    var readingOwner by rememberSaveable(accountGeneration) { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()
    val chapterList = rememberLazyListState()

    val kinds = remember { listOf("all" to "全部", "short" to "短篇", "long" to "连载", "completed" to "完结", "following" to "追更") }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var draft by rememberSaveable { mutableStateOf("") }
    var applied by rememberSaveable { mutableStateOf("") }
    var books by remember { mutableStateOf<List<BookItemDto>>(emptyList()) }
    var bookPage by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(false) }
    var listError by remember { mutableStateOf<String?>(null) }
    var retryBookPage by remember { mutableIntStateOf(1) }
    var isLoading by remember { mutableStateOf(true) }
    var listJob by remember { mutableStateOf<Job?>(null) }

    var selectedBookId by rememberSaveable(initialBookId) {
        mutableStateOf(initialBookId?.takeIf { raw ->
            runCatching { java.util.UUID.fromString(raw).toString().equals(raw, ignoreCase = true) }.getOrDefault(false)
        })
    }
    // Only keep navigation coordinates, never chapter text, in saved state.
    var returnPage by rememberSaveable { mutableIntStateOf(1) }
    var returnQuery by rememberSaveable { mutableStateOf("") }
    var returnIndex by rememberSaveable { mutableIntStateOf(0) }
    var returnOffset by rememberSaveable { mutableIntStateOf(0) }
    var bookDetail by remember(accountGeneration) { mutableStateOf<BookDetailDto?>(null) }
    var detailJob by remember { mutableStateOf<Job?>(null) }
    var chapterJob by remember { mutableStateOf<Job?>(null) }
    var detailError by remember { mutableStateOf<String?>(null) }
    var followBusy by remember { mutableStateOf(false) }
    var followChanged by remember { mutableStateOf(false) }
    var bookmarkBusy by remember { mutableStateOf(false) }
    var authoringReturn by rememberSaveable { mutableStateOf(false) }
    var completionBusy by remember { mutableStateOf(false) }
    var confirmCompleted by remember { mutableStateOf<Boolean?>(null) }
    var isDetailLoading by remember { mutableStateOf(false) }
    var isCatalogLoading by remember { mutableStateOf(false) }
    var chapterError by remember { mutableStateOf<String?>(null) }
    var chapters by remember { mutableStateOf<List<BookChapterDto>>(emptyList()) }
    var chapterMarks by remember { mutableStateOf<Set<String>>(emptySet()) }
    var chapterTotal by remember { mutableIntStateOf(0) }
    var chapterPage by remember { mutableIntStateOf(1) }
    var chapterDraft by rememberSaveable { mutableStateOf("") }
    var chapterQuery by remember { mutableStateOf("") }
    var retryChapterRequest by remember { mutableStateOf<BookshelfCatalogRequest?>(null) }

    fun loadBooks(page: Int = 1, reset: Boolean = false) {
        listJob?.cancel()
        val kind = kinds[selectedTab].first
        val query = applied
        if (reset) { books = emptyList(); bookPage = 1; hasMore = false }
        isLoading = true
        listError = null
        retryBookPage = page
        listJob = scope.launch {
            repo.getBooks(kind, page, query).collect { result ->
                if (kinds[selectedTab].first != kind || applied != query) return@collect
                when (result) {
                    is Resource.Success -> {
                        books = if (page == 1) result.data.items else (books + result.data.items).distinctBy { it.id }
                        hasMore = result.data.hasMore
                        bookPage = page
                        isLoading = false
                    }
                    is Resource.Error -> { listError = result.message; isLoading = false }
                    is Resource.Loading -> Unit
                }
            }
        }
    }

    fun searchBooks() {
        focus.clearFocus()
        val next = draft.trim()
        if (next != applied) {
            applied = next
            scope.launch { list.scrollToItem(0) }
        } else loadBooks()
    }

    fun requestChapters(request: BookshelfCatalogRequest) {
        chapterJob?.cancel()
        isCatalogLoading = true
        retryChapterRequest = request
        chapterError = null
        chapterJob = scope.launch {
            repo.getBookChapters(request.bookId, request.page, request.query).collect { result ->
                currentCoroutineContext().ensureActive()
                if (selectedBookId != request.bookId || retryChapterRequest != request) return@collect
                when (result) {
                    is Resource.Success -> {
                        chapters = result.data.chapters
                        chapterMarks = result.data.bookmarkIds.toSet()
                        chapterPage = result.data.page
                        chapterQuery = request.query
                        returnQuery = request.query
                        returnPage = chapterPage
                        chapterTotal = result.data.total
                        isCatalogLoading = false
                        val anchor = request.scrollAnchor(chapters.size)
                        chapterList.scrollToItem(anchor.first, anchor.second)
                    }
                    is Resource.Error -> { chapterError = result.message; isCatalogLoading = false }
                    is Resource.Loading -> Unit
                }
            }
        }
    }

    fun loadChapters(id: String, page: Int, query: String, restoring: Boolean = false) {
        requestChapters(BookshelfCatalogRequest(id, page, query,
            if (restoring) returnIndex to returnOffset else null))
    }

    fun loadDetail(id: String, restoring: Boolean = false) {
        detailJob?.cancel()
        chapterJob?.cancel()
        selectedBookId = id
        bookDetail = null
        followBusy = false
        followChanged = false
        bookmarkBusy = false
        detailError = null
        chapterError = null
        if (!restoring) {
            chapterDraft = ""
            returnQuery = ""
            returnPage = 1
            returnIndex = 0
            returnOffset = 0
        }
        chapterQuery = ""
        retryChapterRequest = null
        chapterPage = 1
        isCatalogLoading = false
        isDetailLoading = true
        detailJob = scope.launch {
            repo.getBookDetail(id).collect { result ->
                if (selectedBookId != id || readingAccount != reader.session()) return@collect
                when (result) {
                    is Resource.Success -> {
                        val detail = result.data
                        bookDetail = detail
                        chapters = detail.chapters
                        chapterMarks = detail.bookmarkIds.toSet()
                        chapterTotal = maxOf(detail.chapterCount, detail.chapters.size)
                        isDetailLoading = false
                        if (restoring && (returnPage > 1 || returnQuery.isNotBlank())) {
                            chapters = emptyList()
                            loadChapters(id, returnPage, returnQuery, restoring = true)
                        } else {
                            chapterList.scrollToItem(returnIndex.coerceAtMost(chapters.lastIndex.coerceAtLeast(0)), returnOffset)
                        }
                    }
                    is Resource.Error -> { detailError = result.message; isDetailLoading = false }
                    is Resource.Loading -> Unit
                }
            }
        }
    }

    fun closeDetail() {
        if (followChanged && bookDetail?.following == false && kinds[selectedTab].first == "following") loadBooks()
        selectedBookId = null
        detailJob?.cancel()
        chapterJob?.cancel()
        bookDetail = null
    }

    fun openReader(bookId: String, chapterId: String, fromCloud: Boolean = false) {
        focus.clearFocus()
        readingOwner = readingAccount.accountId
        readingCloud = fromCloud
        readingBookId = bookId
        readingChapterId = chapterId
    }

    fun closeReader() {
        readingBookId = null
        readingChapterId = null
        readingOwner = null
        readingCloud = false
    }

    fun readChapter(postId: String, fromCloud: Boolean = false) {
        val bookId = selectedBookId ?: return
        returnIndex = chapterList.firstVisibleItemIndex
        returnOffset = chapterList.firstVisibleItemScrollOffset
        openReader(bookId, postId, fromCloud)
    }

    fun openAuthoring(bookId: String?) {
        if (!active || authoringReturn) return
        focus.clearFocus()
        if (selectedBookId != null) {
            returnIndex = chapterList.firstVisibleItemIndex
            returnOffset = chapterList.firstVisibleItemScrollOffset
        }
        authoringReturn = true
        onWriteWork(bookId)
    }

    fun applyCompletion(completed: Boolean) {
        val detail = bookDetail ?: return
        val id = selectedBookId ?: return
        if (completionBusy || readingAccount.accountId == null || readingAccount.accountId != detail.authorId ||
            detail.kind != "long" || detail.completed == completed) return
        completionBusy = true
        scope.launch {
            try {
                when (val result = management.changeCompletion(id, completed)) {
                    is Resource.Success -> {
                        books = books.map { if (it.id == id) it.copy(completed = result.data) else it }
                        if (selectedBookId == id) bookDetail = bookDetail?.copy(completed = result.data)
                        // The server owns category membership (e.g. the 完结 tab).
                        if (kinds[selectedTab].first == "completed") loadBooks()
                    }
                    is Resource.Error -> Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                    Resource.Loading -> Unit
                }
            } finally {
                completionBusy = false
            }
        }
    }

    // Shelf and catalog state stay mounted at this navigation entry while the
    // reader replaces only the visible content. Account changes close that view.
    LaunchedEffect(accountGeneration) { selectedBookId?.let { loadDetail(it, restoring = true) } }
    LaunchedEffect(selectedTab, applied) { loadBooks(reset = true) }
    LaunchedEffect(active) {
        if (active && authoringReturn) {
            authoringReturn = false
            loadBooks()
            selectedBookId?.let { loadDetail(it, restoring = true) }
        }
    }
    val activeBookId = readingBookId
    val activeChapterId = readingChapterId
    if (activeBookId != null && activeChapterId != null && readingOwner == readingAccount.accountId) {
        NovelReaderScreen(
            viewModel = reader,
            account = readingAccount,
            bookId = activeBookId,
            chapterId = activeChapterId,
            resumeCloud = readingCloud,
            onCatalog = ::closeReader,
            onChapter = { readingCloud = false; readingChapterId = it },
            onPost = { postId -> closeReader(); onPostClick(postId) },
        )
        return
    }

    ToolboxPageScaffold(
        title = "社区书架", subtitle = "收藏留给以后，追更只收新章", onBackClick = onBackClick,
        onRefreshClick = { loadBooks() },
        trailingAction = {
            TextButton(enabled = active && !authoringReturn, onClick = { openAuthoring(null) }) { Text("写作品") }
        },
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSearchField(
                    draft, { draft = it.take(60) }, hint = "搜索作品或作者", modifier = Modifier.weight(1f),
                    onSearch = { searchBooks() }, showClear = draft.isNotEmpty() || applied.isNotEmpty(),
                    onClear = {
                        draft = ""
                        if (applied.isNotEmpty()) searchBooks()
                    }
                )
                TextButton(enabled = !isLoading, onClick = { searchBooks() }) { Text("搜索") }
            }
            GlassTabs(
                tabs = kinds.map { it.second },
                selectedIndex = selectedTab,
                onSelect = { index ->
                    if (selectedTab != index) {
                        focus.clearFocus()
                        selectedTab = index
                        scope.launch { list.scrollToItem(0) }
                    }
                },
                modifier = Modifier.padding(vertical = 10.dp)
            )
            if (isLoading && books.isNotEmpty()) GlassProgress(Modifier.fillMaxWidth())
            if (listError != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(listError.orEmpty(), Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                TextButton(enabled = !isLoading, onClick = { loadBooks(retryBookPage) }) { Text("重试") }
            }
            if (isLoading && books.isEmpty()) ToolboxLoadingBox()
            else if (books.isEmpty() && listError == null) ToolboxEmptyBox(if (selectedTab == kinds.lastIndex) "还没有正在追更的作品" else "没有找到作品")
            else FeatheredLazyColumn(state = list, modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(books, key = { it.id }, contentType = { "book" }) { book ->
                    BookItemCard(book = book, onClick = {
                        ThemeManager.hapticIfEnabled(haptic)
                        focus.clearFocus()
                        val id = book.latestPostId
                        if (book.kind == "short" && !id.isNullOrBlank()) openReader(book.id, id) else loadDetail(book.id)
                    })
                }
                if (hasMore) item(key = "more-books") {
                    TextButton(enabled = !isLoading, onClick = { loadBooks(bookPage + 1) }) { Text(if (isLoading) "加载中…" else "加载更多作品") }
                }
            }
        }
    }

    if (active) confirmCompleted?.let { markCompleted ->
        GlassAlertDialog(
            onDismissRequest = { confirmCompleted = null },
            title = { Text(if (markCompleted) "标为已完结？" else "恢复连载？") },
            text = { Text(if (markCompleted) "现有章节仍可阅读。再次续写前，需要先恢复连载。"
                else "作品会重新显示为连载中，可继续发布新章节。") },
            dismissButton = { TextButton(onClick = { confirmCompleted = null }) { Text("取消") } },
            confirmButton = { TextButton(onClick = { confirmCompleted = null; applyCompletion(markCompleted) }) { Text("确认") } },
        )
    }
    selectedBookId?.takeIf { active }?.let { id ->
        GlassBottomSheet(onDismissRequest = { closeDetail() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().heightIn(min = 220.dp, max = 630.dp).padding(horizontal = 20.dp)) {
                val detail = bookDetail
                val reveal by animateFloatAsState(if (detail == null) 0f else 1f, tween(170), label = "bookDetail")
                if (isDetailLoading) GlassWaitingMark(Modifier.align(Alignment.CenterHorizontally))
                else if (detail == null) {
                    Text(detailError ?: "作品暂不可用", color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { loadDetail(id, restoring = true) }) { Text("重试") }
                } else Column(Modifier.fillMaxWidth().graphicsLayer {
                    alpha = reveal
                    translationY = 8.dp.toPx() * (1f - reveal)
                }) {
                    val localResume = reader.checkpoint(readingAccount, id)
                    val owned = readingAccount.accountId != null && readingAccount.accountId == detail.authorId
                    Text(detail.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("作者：${detail.authorNickname ?: detail.authorUsername} · 共 ${maxOf(detail.chapterCount, detail.chapters.size)} 章",
                        style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (detail.kind == "long" && !owned) FilledTonalButton(enabled = !followBusy, onClick = {
                            followBusy = true
                            scope.launch {
                                repo.setBookFollowing(id, !detail.following).collect { result ->
                                    if (selectedBookId != id) return@collect
                                    when (result) {
                                        is Resource.Success -> { bookDetail = bookDetail?.copy(following = result.data); followChanged = true; followBusy = false }
                                        is Resource.Error -> { Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show(); followBusy = false }
                                        is Resource.Loading -> Unit
                                    }
                                }
                            }
                        }) { Text(if (detail.following) "已追更" else "追更连载") }
                        if (owned && detail.kind == "long") {
                            if (!detail.completed) FilledTonalButton(
                                enabled = !completionBusy && !authoringReturn,
                                onClick = { openAuthoring(id) },
                            ) { Text("写下一章") }
                            TextButton(
                                enabled = !completionBusy && !authoringReturn,
                                onClick = { confirmCompleted = !detail.completed },
                            ) { Text(if (completionBusy) "更新中…" else if (detail.completed) "恢复连载" else "标为已完结") }
                        }
                        localResume?.let { saved ->
                            TextButton(onClick = { readChapter(saved.chapterId) }) { Text("继续本机阅读") }
                        }
                        if (readingAccount.accountId != null && detail.kind == "long" && detail.positionRevision != null) {
                            val saved = detail.position?.takeIf { it.postId.isNotBlank() }
                            if (saved != null) TextButton(onClick = { readChapter(saved.postId, fromCloud = true) }) {
                                Text(saved.number?.let { "继续云端阅读 · 第 $it 章" } ?: "继续云端阅读")
                            } else TextButton(onClick = { loadDetail(id, restoring = true) }) { Text("刷新云端进度") }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassSearchField(
                            chapterDraft, { chapterDraft = it.take(60) }, hint = "章节名或章号", modifier = Modifier.weight(1f),
                            showClear = chapterDraft.isNotEmpty() || chapterQuery.isNotEmpty(),
                            onSearch = { focus.clearFocus(); loadChapters(id, 1, chapterDraft.trim()) },
                            onClear = { chapterDraft = ""; focus.clearFocus(); loadChapters(id, 1, "") }
                        )
                        TextButton(enabled = !isCatalogLoading, onClick = { focus.clearFocus(); loadChapters(id, 1, chapterDraft.trim()) }) { Text("查找") }
                    }
                    if (isCatalogLoading) GlassProgress(Modifier.fillMaxWidth())
                    chapterError?.let { problem ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(problem, Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                            TextButton(enabled = !isCatalogLoading, onClick = {
                                retryChapterRequest?.takeIf { it.bookId == id }?.let { requestChapters(it.copy()) }
                            }) { Text("重试") }
                        }
                    }
                    if (chapterQuery.isNotEmpty() && !isCatalogLoading && chapterError == null) {
                        Text("「$chapterQuery」 · $chapterTotal 章", style = MaterialTheme.typography.bodySmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                    }
                    if (chapters.isEmpty() && !isCatalogLoading && chapterError == null) Text("没有找到匹配章节", Modifier.padding(vertical = 14.dp))
                    FeatheredLazyColumn(state = chapterList, modifier = Modifier.weight(1f, fill = false),
                        contentPadding = PaddingValues(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(chapters, key = { it.id }, contentType = { "chapter" }) { chapter ->
                            val marked = chapter.id in chapterMarks
                            val lastRead = chapter.id == (localResume?.chapterId ?: detail.position?.postId)
                            Surface(onClick = { readChapter(chapter.id) }, enabled = !isCatalogLoading, shape = RoundedCornerShape(14.dp),
                                color = if (lastRead) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                                Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                                        if (lastRead) Text("上次读到", style = MaterialTheme.typography.labelSmall)
                                        Text("第 ${chapter.number} 章  ${chapter.title}", maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    GlassIconButton(enabled = !bookmarkBusy && !isCatalogLoading, onClick = {
                                        bookmarkBusy = true
                                        scope.launch {
                                            repo.toggleBookmark(id, chapter.id, marked).collect { result ->
                                                if (selectedBookId != id) return@collect
                                                when (result) {
                                                    is Resource.Success -> {
                                                        chapterMarks = if (result.data) chapterMarks + chapter.id else chapterMarks - chapter.id
                                                        bookmarkBusy = false
                                                    }
                                                    is Resource.Error -> { Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show(); bookmarkBusy = false }
                                                    is Resource.Loading -> Unit
                                                }
                                            }
                                        }
                                    }) {
                                        MicroIcon(Icons.Outlined.BookmarkBorder, if (marked) "移除书签" else "加入书签",
                                            tint = LocalContentColor.current, pressure = LocalGlyphSignal.current,
                                            filled = Icons.Filled.Bookmark, selected = marked, accent = IconAccent.Bookmark)
                                    }
                                }
                            }
                        }
                        if (chapterPage > 1 || chapterPage * 40 < chapterTotal) item(key = "chapter-pages") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                TextButton(enabled = !isCatalogLoading && chapterPage > 1, onClick = { loadChapters(id, chapterPage - 1, chapterQuery) }) { Text("上一页") }
                                Text("$chapterPage / " + ((chapterTotal + 39) / 40).coerceAtLeast(chapterPage))
                                TextButton(enabled = !isCatalogLoading && chapterPage * 40 < chapterTotal, onClick = { loadChapters(id, chapterPage + 1, chapterQuery) }) { Text("下一页") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookItemCard(
    book: BookItemDto,
    onClick: () -> Unit
) {
    Box(Modifier.fillMaxWidth().communityRow().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val cover = book.coverImage?.takeIf { it.isNotBlank() }?.let {
                if (it.startsWith("http")) it else Constants.BASE_URL.trimEnd('/') + "/" + it.trimStart('/')
            }
            if (cover != null) {
                AsyncImage(
                    model = rememberSessionArtwork(cover),
                    contentDescription = book.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 58.dp, height = 78.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(DeepTheme.extended.surfaceElevated)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 58.dp, height = 78.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(DeepTheme.extended.surfaceElevated)
                        .border(0.6.dp, DeepTheme.extended.border, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoStories,
                        contentDescription = null,
                        tint = DeepTheme.extended.textTertiary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = book.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(DeepTheme.extended.surfaceElevated)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = when {
                                book.kind == "short" -> "短篇"
                                book.completed -> "已完结"
                                else -> "连载"
                            },
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (book.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = book.description,
                        fontSize = 12.sp,
                        color = DeepTheme.extended.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${book.authorNickname ?: book.authorUsername} · ${book.chapterCount} 章",
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontSize = 11.sp,
                    color = DeepTheme.extended.textTertiary
                )
                book.latestTitle?.takeIf { book.kind == "long" && it.isNotBlank() }?.let {
                    Text("最新 · $it", style = MaterialTheme.typography.labelMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
