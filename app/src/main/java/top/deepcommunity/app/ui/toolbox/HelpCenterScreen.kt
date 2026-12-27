package top.deepcommunity.app.ui.toolbox

import top.deepcommunity.app.core.designsystem.component.GlassProgress
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.MarkdownContent
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.HelpCatalogResponse
import top.deepcommunity.app.data.model.HelpGuideDetailDto

/**
 * 原生帮助中心页面：目录浏览 + 高保真 Markdown 教程阅读
 */
@Composable
fun HelpCenterScreen(
    onBackClick: () -> Unit,
    viewModel: ToolboxViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val repo = viewModel.communityRepo

    var catalog by remember { mutableStateOf<HelpCatalogResponse?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedGuide by remember { mutableStateOf<HelpGuideDetailDto?>(null) }
    var isDetailLoading by remember { mutableStateOf(false) }
    val directory = rememberLazyListState()
    var detailJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun closeGuide() {
        detailJob?.cancel()
        isDetailLoading = false
        selectedGuide = null
    }
    BackHandler(enabled = selectedGuide != null || isDetailLoading) { closeGuide() }

    var catalogError by remember { mutableStateOf<String?>(null) }
    var catalogJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun loadCatalog() {
        catalogJob?.cancel()
        catalogJob = scope.launch {
            catalogError = null
            isLoading = true
            repo.getHelpCatalog().collect { res ->
                if (res !is Resource.Loading) isLoading = false
                if (res is Resource.Success) catalog = res.data
                if (res is Resource.Error) {
                    catalogError = res.message
                    if (catalog != null) Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun openGuide(guideId: String) {
        detailJob?.cancel()
        isDetailLoading = true
        detailJob = scope.launch {
            repo.getHelpGuideDetail(guideId).collect { res ->
                if (res !is Resource.Loading) isDetailLoading = false
                when (res) {
                    is Resource.Success -> if (res.data.published != null || res.data.latest != null) {
                        selectedGuide = res.data
                    } else Toast.makeText(context, "暂无可用的教程正文", Toast.LENGTH_SHORT).show()
                    is Resource.Error -> Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                    else -> Unit
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        loadCatalog()
    }

    val currentGuide = selectedGuide
    val version = currentGuide?.published ?: currentGuide?.latest

    ToolboxPageScaffold(
        title = version?.title ?: "帮助中心",
        subtitle = if (currentGuide != null) "社区教程正文" else "社区指南与常见问题",
        onBackClick = {
            if (currentGuide != null || isDetailLoading) {
                closeGuide()
            } else {
                onBackClick()
            }
        },
        onRefreshClick = if (currentGuide == null && !isDetailLoading && !isLoading) ({ loadCatalog() }) else null
    ) {
        Box(Modifier.fillMaxSize()) {
            // Transition once per guide change. Loading and scroll updates never
            // replace the list; Back returns to its existing position.
            AnimatedContent(
                targetState = currentGuide,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val direction = if (targetState != null) 1 else -1
                    (fadeIn(tween(165)) + slideInHorizontally(tween(190)) { direction * it / 12 })
                        .togetherWith(fadeOut(tween(110)) + slideOutHorizontally(tween(150)) { -direction * it / 18 })
                },
                label = "helpGuide"
            ) { guide ->
                val chapter = guide?.published ?: guide?.latest
                if (chapter != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .featheredVerticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        GlassBox(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            MarkdownContent(
                                markdown = chapter.body,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                } else if (isLoading && catalog == null) {
                    ToolboxLoadingBox()
                } else if (catalog == null && catalogError != null) {
                    ToolboxLoadError(catalogError.orEmpty()) { loadCatalog() }
                } else {
                    val cat = catalog
                    if (cat == null || cat.guides.isEmpty()) {
                        ToolboxEmptyBox("帮助中心暂无已发布教程")
                    } else {
                        val folderMap = cat.folders.associateBy { it.id }
                        val grouped = cat.guides.groupBy { it.folderId }

                        FeatheredLazyColumn(
                            state = directory,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            grouped.forEach { (folderId, guides) ->
                                val folderTitle = folderMap[folderId]?.title ?: "通用指南"
                                item(key = "folder_$folderId") {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Outlined.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = folderTitle,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DeepTheme.extended.textSecondary
                                        )
                                    }
                                }

                                items(guides, key = { it.id }) { guide ->
                                    GlassBox(
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.animateItem(fadeInSpec = tween(140), fadeOutSpec = null, placementSpec = tween(190))
                                            .fillMaxWidth()
                                            .clickable {
                                                ThemeManager.hapticIfEnabled(haptic)
                                                openGuide(guide.id)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(DeepTheme.extended.surfaceElevated),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Description,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = guide.title,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (!guide.author.isNullOrBlank()) {
                                                    Text(
                                                        text = "贡献者：${guide.author}",
                                                        fontSize = 11.sp,
                                                        color = DeepTheme.extended.textTertiary
                                                    )
                                                }
                                            }
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = DeepTheme.extended.textTertiary,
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
            if (isDetailLoading || (isLoading && catalog != null)) GlassProgress(Modifier.fillMaxWidth())
        }
    }
}
