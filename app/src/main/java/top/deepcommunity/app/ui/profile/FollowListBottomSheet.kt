package top.deepcommunity.app.ui.profile

import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.theme.LocalExtendedColors
import top.deepcommunity.app.data.model.FollowUserItemDto
import top.deepcommunity.app.data.repository.UserRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowListBottomSheet(
    username: String,
    initialTab: Int = 0, // 0: 关注, 1: 粉丝
    userRepository: UserRepository,
    onDismissRequest: () -> Unit,
    onUserClick: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extColors = LocalExtendedColors.current
    val identifier = username.trim()
    var selectedTab by remember(identifier, initialTab) { mutableIntStateOf(initialTab) }
    var currentList by remember(identifier, selectedTab) { mutableStateOf(emptyList<FollowUserItemDto>()) }
    var requestedPage by remember(identifier, selectedTab) { mutableIntStateOf(1) }
    var retry by remember(identifier, selectedTab) { mutableIntStateOf(0) }
    var isLoading by remember(identifier, selectedTab) { mutableStateOf(true) }
    var error by remember(identifier, selectedTab) { mutableStateOf<String?>(null) }
    var hidden by remember(identifier, selectedTab) { mutableStateOf(false) }
    var hasMore by remember(identifier, selectedTab) { mutableStateOf(false) }

    LaunchedEffect(identifier, selectedTab, requestedPage, retry) {
        isLoading = true
        error = null
        if (identifier.isBlank()) {
            isLoading = false
            error = "用户信息尚未加载，请重试"
            return@LaunchedEffect
        }
        val result = if (selectedTab == 0) {
            userRepository.getFollowing(identifier, requestedPage)
        } else {
            userRepository.getFollowers(identifier, requestedPage)
        }
        result.collect { res ->
            when (res) {
                is Resource.Loading -> isLoading = true
                is Resource.Success -> {
                    val page = res.data
                    isLoading = false
                    if (page.hidden) {
                        hidden = true
                        currentList = emptyList()
                        hasMore = false
                    } else {
                        hidden = false
                        currentList = (if (requestedPage == 1) page.items else currentList + page.items)
                            .filter { it.id.isNotBlank() && it.username.isNotBlank() }
                            .distinctBy { it.id }
                        hasMore = page.items.isNotEmpty() && requestedPage * 20 < page.total
                    }
                }
                is Resource.Error -> {
                    isLoading = false
                    error = res.message ?: "列表加载失败"
                }
            }
        }
    }

    GlassBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(520.dp)
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(extColors.border)
                )
            }

            // Tab 切换
            GlassTabs(
                tabs = listOf("关注", "粉丝"),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            if (isLoading && currentList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    GlassWaitingMark(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.dp
                    )
                }
            } else {
                if (error != null && currentList.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(error.orEmpty(), color = extColors.textSecondary, fontSize = 13.sp)
                        Spacer(Modifier.height(12.dp))
                        DeepButton(text = "重试", onClick = { retry++; isLoading = true })
                    }
                } else if (currentList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (hidden) "该用户已隐藏此列表" else if (selectedTab == 0) "暂未关注任何人" else "还没有粉丝哦",
                            color = extColors.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    FeatheredLazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(currentList, key = { it.id }) { item ->
                            val displayName = item.nickname ?: item.username
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onUserClick(item.username.ifBlank { item.id }) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    avatarUrl = item.avatarUrl,
                                    displayName = displayName,
                                    size = 44.dp
                                )

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = displayName,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "Lv.${item.level}",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    if (!item.bio.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.bio,
                                            fontSize = 12.sp,
                                            color = extColors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        if (hasMore || isLoading || error != null) {
                            item(key = "follow-page-footer") {
                                Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                    DeepButton(
                                        text = if (error != null) "重试加载" else "加载更多",
                                        enabled = !isLoading,
                                        isLoading = isLoading,
                                        onClick = {
                                            isLoading = true
                                            if (error != null) retry++ else requestedPage++
                                        },
                                        isPrimary = false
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
