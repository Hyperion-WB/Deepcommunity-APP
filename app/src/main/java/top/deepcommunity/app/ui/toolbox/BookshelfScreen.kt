package top.deepcommunity.app.ui.toolbox

import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.BookDetailDto
import top.deepcommunity.app.data.model.BookItemDto

/**
 * 原生社区书架页面：浏览社区长短篇佳作并直接跳转原帖阅读章节
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookshelfScreen(
    onBackClick: () -> Unit,
    onPostClick: (String) -> Unit,
    viewModel: ToolboxViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val repo = viewModel.communityRepo

    val kinds = listOf("all" to "全部", "short" to "短篇", "long" to "长篇连载", "completed" to "已完结")
    var selectedTab by remember { mutableIntStateOf(0) }
    var books by remember { mutableStateOf<List<BookItemDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    var selectedBookId by remember { mutableStateOf<String?>(null) }
    var bookDetail by remember { mutableStateOf<BookDetailDto?>(null) }
    var isDetailLoading by remember { mutableStateOf(false) }

    fun loadBooks() {
        scope.launch {
            isLoading = true
            repo.getBooks(kind = kinds[selectedTab].first).collect { res ->
                if (res !is Resource.Loading) isLoading = false
                if (res is Resource.Success) books = res.data.items
            }
        }
    }

    fun openBook(book: BookItemDto) {
        if (book.kind == "short" && !book.latestPostId.isNullOrBlank()) {
            onPostClick(book.latestPostId)
            return
        }
        selectedBookId = book.id
        scope.launch {
            isDetailLoading = true
            repo.getBookDetail(book.id).collect { res ->
                if (res !is Resource.Loading) isDetailLoading = false
                if (res is Resource.Success) bookDetail = res.data
                else if (res is Resource.Error) {
                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                    selectedBookId = null
                }
            }
        }
    }

    LaunchedEffect(selectedTab) {
        loadBooks()
    }

    ToolboxPageScaffold(
        title = "社区书架",
        subtitle = "精品技术连载与好文分享",
        onBackClick = onBackClick,
        onRefreshClick = { loadBooks() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            ToolboxSegmentedTabs(
                tabs = kinds.map { it.second },
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it }
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (isLoading) {
                ToolboxLoadingBox()
            } else if (books.isEmpty()) {
                ToolboxEmptyBox("该分类下暂无公开作品")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(books, key = { it.id }) { book ->
                        BookItemCard(book = book, onClick = {
                            ThemeManager.hapticIfEnabled(haptic)
                            openBook(book)
                        })
                    }
                }
            }
        }
    }

    if (selectedBookId != null) {
        ModalBottomSheet(
            onDismissRequest = {
                selectedBookId = null
                bookDetail = null
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .heightIn(max = 560.dp)
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                if (isDetailLoading || bookDetail == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    val detail = bookDetail!!
                    Text(
                        text = detail.title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "作者：${detail.authorNickname ?: detail.authorUsername} · 共 ${detail.chapters.size} 章",
                        fontSize = 12.sp,
                        color = DeepTheme.extended.textTertiary
                    )
                    if (detail.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = detail.description,
                            fontSize = 12.sp,
                            color = DeepTheme.extended.textSecondary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 20.dp)
                    ) {
                        items(detail.chapters, key = { it.id }) { ch ->
                            val isBookmarked = ch.id in detail.bookmarkIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DeepTheme.extended.surfaceElevated)
                                    .border(0.6.dp, DeepTheme.extended.border, RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedBookId = null
                                        onPostClick(ch.id)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "第 ${ch.number} 章  ${ch.title}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = {
                                        ThemeManager.hapticIfEnabled(haptic)
                                        scope.launch {
                                            repo.toggleBookmark(detail.id, ch.id, isBookmarked).collect { res ->
                                                if (res is Resource.Success) {
                                                    val nextIds = if (res.data) {
                                                        detail.bookmarkIds + ch.id
                                                    } else {
                                                        detail.bookmarkIds - ch.id
                                                    }
                                                    bookDetail = detail.copy(bookmarkIds = nextIds)
                                                    Toast.makeText(
                                                        context,
                                                        if (res.data) "已加入书签" else "已移除书签",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = "书签",
                                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary else DeepTheme.extended.textTertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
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
private fun BookItemCard(
    book: BookItemDto,
    onClick: () -> Unit
) {
    GlassBox(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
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
                    model = cover,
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
                    fontSize = 11.sp,
                    color = DeepTheme.extended.textTertiary
                )
            }
        }
    }
}
