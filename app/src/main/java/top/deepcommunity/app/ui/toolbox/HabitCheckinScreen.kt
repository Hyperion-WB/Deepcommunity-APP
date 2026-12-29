package top.deepcommunity.app.ui.toolbox

import top.deepcommunity.app.core.designsystem.component.GlassIconButton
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.theme.AccentLike
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.HabitEntryDto
import top.deepcommunity.app.data.model.HabitGoalDto
import top.deepcommunity.app.data.model.HabitRankDto
import top.deepcommunity.app.data.model.HabitTodayDto

/**
 * 原生习惯打卡页面
 */
@Composable
fun HabitCheckinScreen(
    onBackClick: () -> Unit,
    viewModel: ToolboxViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val repo = viewModel.communityRepo

    var selectedTab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    var todayProgress by remember { mutableStateOf(HabitTodayDto()) }
    var myGoals by remember { mutableStateOf<List<HabitGoalDto>>(emptyList()) }
    var feedEntries by remember { mutableStateOf<List<HabitEntryDto>>(emptyList()) }
    var ranks by remember { mutableStateOf<List<HabitRankDto>>(emptyList()) }
    var loadError by remember(selectedTab) { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var isLoading by remember(selectedTab) { mutableStateOf(true) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var checkinTargetGoal by remember { mutableStateOf<HabitGoalDto?>(null) }

    fun loadAll() { refresh++ }

    LaunchedEffect(refresh) {
        repo.getHabitToday().collect {
            if (it is Resource.Success) todayProgress = it.data
            if (it is Resource.Error) Toast.makeText(context, it.message, Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(selectedTab, refresh) {
        loadError = null
        isLoading = true
        when (selectedTab) {
            0 -> repo.getMyHabitGoals().collect { res ->
                if (res !is Resource.Loading) isLoading = false
                if (res is Resource.Error) loadError = res.message
                if (res is Resource.Success) myGoals = res.data
            }
            1 -> repo.getHabitFeed("public").collect { res ->
                if (res !is Resource.Loading) isLoading = false
                if (res is Resource.Error) loadError = res.message
                if (res is Resource.Success) feedEntries = res.data
            }
            else -> repo.getHabitLeaderboard().collect { res ->
                if (res !is Resource.Loading) isLoading = false
                if (res is Resource.Error) loadError = res.message
                if (res is Resource.Success) ranks = res.data
            }
        }
    }

    ToolboxPageScaffold(
        title = "习惯打卡",
        subtitle = "今日已完成 ${todayProgress.completed} / ${todayProgress.total} 项目标",
        onBackClick = onBackClick,
        onRefreshClick = { loadAll() },
        trailingAction = {
            GlassIconButton(liveGlass = true, onClick = { showCreateDialog = true }) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "新建习惯",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            ToolboxSegmentedTabs(
                tabs = listOf("我的目标", "打卡广场", "自律排行"),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it }
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (isLoading) {
                ToolboxLoadingBox()
            } else if (loadError != null) {
                ToolboxLoadError(loadError.orEmpty()) { loadAll() }
            } else {
                FeatheredLazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            if (myGoals.isEmpty()) {
                                item { ToolboxEmptyBox("还没有创建习惯目标，点击右上角 + 新建一个吧") }
                            } else {
                                items(myGoals, key = { it.id }) { goal ->
                                    HabitGoalCard(
                                        goal = goal,
                                        onCheckinClick = {
                                            ThemeManager.hapticIfEnabled(haptic)
                                            checkinTargetGoal = goal
                                        }
                                    )
                                }
                            }
                        }
                        1 -> {
                            if (feedEntries.isEmpty()) {
                                item { ToolboxEmptyBox("暂无公开打卡记录") }
                            } else {
                                items(feedEntries, key = { it.id }) { entry ->
                                    HabitFeedCard(
                                        entry = entry,
                                        onLikeClick = {
                                            ThemeManager.hapticIfEnabled(haptic)
                                            scope.launch {
                                                repo.toggleHabitLike(entry.id, entry.liked).collect { res ->
                                                    if (res is Resource.Success) {
                                                        feedEntries = feedEntries.map {
                                                            if (it.id == entry.id) {
                                                                it.copy(liked = res.data.liked, likeCount = res.data.likeCount)
                                                            } else it
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        else -> {
                            if (ranks.isEmpty()) {
                                item { ToolboxEmptyBox("暂无排行数据") }
                            } else {
                                items(ranks, key = { "${it.rank}_${it.goal.id}" }) { rankItem ->
                                    HabitRankCard(rankItem)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var isPublic by remember { mutableStateOf(true) }
        var creating by remember { mutableStateOf(false) }

        GlassAlertDialog(
            onDismissRequest = { if (!creating) showCreateDialog = false },

            title = { Text("新建习惯目标", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("习惯名称（如：每日背 30 个单词）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("补充说明（可选）") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { isPublic = !isPublic }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("公开到打卡广场", fontSize = 13.sp)
                        Text(
                            text = if (isPublic) "公开" else "仅自己可见",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !creating && title.isNotBlank(),
                    onClick = {
                        scope.launch {
                            creating = true
                            repo.createHabitGoal(
                                title = title.trim(),
                                description = desc.trim(),
                                visibility = if (isPublic) "public" else "private"
                            ).collect { res ->
                                if (res !is Resource.Loading) creating = false
                                when (res) {
                                    is Resource.Success -> {
                                        showCreateDialog = false
                                        Toast.makeText(context, "习惯目标创建成功", Toast.LENGTH_SHORT).show()
                                        loadAll()
                                    }
                                    is Resource.Error -> Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                    else -> Unit
                                }
                            }
                        }
                    }
                ) {
                    Text(if (creating) "创建中…" else "创建")
                }
            },
            dismissButton = {
                TextButton(enabled = !creating, onClick = { showCreateDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    checkinTargetGoal?.let { goal ->
        var note by remember { mutableStateOf("") }
        var submitting by remember { mutableStateOf(false) }

        GlassAlertDialog(
            onDismissRequest = { if (!submitting) checkinTargetGoal = null },

            title = { Text("完成打卡 · ${goal.title}", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("记录一下今天的打卡心得（可选）") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !submitting,
                    onClick = {
                        scope.launch {
                            submitting = true
                            repo.checkInHabit(goal.id, note.trim()).collect { res ->
                                if (res !is Resource.Loading) submitting = false
                                when (res) {
                                    is Resource.Success -> {
                                        checkinTargetGoal = null
                                        Toast.makeText(context, "打卡成功！继续保持 🔥", Toast.LENGTH_SHORT).show()
                                        loadAll()
                                    }
                                    is Resource.Error -> Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                    else -> Unit
                                }
                            }
                        }
                    }
                ) {
                    Text(if (submitting) "提交中…" else "确认打卡")
                }
            },
            dismissButton = {
                TextButton(enabled = !submitting, onClick = { checkinTargetGoal = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun HabitGoalCard(
    goal: HabitGoalDto,
    onCheckinClick: () -> Unit
) {
    GlassBox(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = goal.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (goal.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = goal.description,
                        fontSize = 12.sp,
                        color = DeepTheme.extended.textSecondary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "连续 ${goal.currentStreak} 天 · 最高 ${goal.longestStreak} 天 · ${if (goal.visibility == "public") "公开" else "私密"}",
                    fontSize = 11.sp,
                    color = DeepTheme.extended.textTertiary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            if (goal.checkedInToday) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("已打卡", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            } else {
                DeepButton(
                    text = "打卡",
                    height = 36.dp,
                    onClick = onCheckinClick,
                    modifier = Modifier.width(78.dp)
                )
            }
        }
    }
}

@Composable
private fun HabitFeedCard(
    entry: HabitEntryDto,
    onLikeClick: () -> Unit
) {
    val ownerName = entry.goal.owner.nickname ?: entry.goal.owner.username
    GlassBox(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(
                    avatarUrl = entry.goal.owner.avatarUrl,
                    displayName = ownerName,
                    size = 34.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(ownerName, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${entry.goal.title} · 连续 ${entry.goal.currentStreak} 天",
                        fontSize = 11.sp,
                        color = DeepTheme.extended.textTertiary
                    )
                }
                Text(entry.checkinDate, fontSize = 11.sp, color = DeepTheme.extended.textTertiary)
            }
            if (entry.content.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = entry.content,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onLikeClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (entry.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "点赞",
                    tint = if (entry.liked) AccentLike else DeepTheme.extended.textTertiary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${entry.likeCount}",
                    fontSize = 12.sp,
                    color = if (entry.liked) AccentLike else DeepTheme.extended.textTertiary
                )
            }
        }
    }
}

@Composable
private fun HabitRankCard(rankItem: HabitRankDto) {
    val ownerName = rankItem.goal.owner.nickname ?: rankItem.goal.owner.username
    GlassBox(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (rankItem.rank <= 3) MaterialTheme.colorScheme.primary
                        else DeepTheme.extended.surfaceElevated
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${rankItem.rank}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (rankItem.rank <= 3) MaterialTheme.colorScheme.onPrimary else DeepTheme.extended.textSecondary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(rankItem.goal.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(ownerName, fontSize = 11.sp, color = DeepTheme.extended.textTertiary)
            }
            Text(
                text = "连续 ${rankItem.goal.currentStreak} 天",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
