package top.deepcommunity.app.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material3.*
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.MainTab
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.data.model.PostItemDto

internal val LocalTabletWindow = staticCompositionLocalOf { TabletWindowProfile(0f) }

/** The detail is always in the same composition slot: resizing never creates a
 * second chat VM, drops a draft, or replaces the active navigation entry. */
@Composable
internal fun TabletWorkspace(
    showMaster: Boolean,
    masterWidth: Float,
    modifier: Modifier = Modifier,
    master: @Composable () -> Unit,
    detail: @Composable () -> Unit,
) {
    Row(modifier.fillMaxSize()) {
        if (showMaster) {
            // Reveal once when the pane appears; selection, unread updates and
            // keyboard do not re-run the transition or animate measured width.
            val allowMotion = rememberThemeMotionAllowed()
            val masterArrival = remember { Animatable(if (allowMotion) 0f else 1f) }
            LaunchedEffect(allowMotion) {
                if (allowMotion) masterArrival.animateTo(1f, tween(280, easing = DeepMotion.sceneReveal))
                else masterArrival.snapTo(1f)
            }
            Box(Modifier.width(masterWidth.dp).fillMaxHeight().clipToBounds().testTag("tablet-master")) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = .78f + .22f * masterArrival.value }) { master() }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
        }
        Box(Modifier.weight(1f).fillMaxHeight().clipToBounds().testTag("tablet-detail")) { detail() }
    }
}

@Composable
internal fun TabletDetailArrival(key: Any?, enabled: Boolean, content: @Composable () -> Unit) {
    val motion = rememberThemeMotionAllowed() && enabled
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val arrival = remember(key) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(key, motion) {
        if (motion) arrival.animateTo(1f, tween(290, easing = DeepMotion.sceneReveal))
        else arrival.snapTo(1f)
    }
    // Fixed compositor travel: do not scale text or the conversation list.
    // The width and text wrapping remain stable throughout the animation.
    Box(Modifier.fillMaxSize().graphicsLayer {
        val progress = if (motion) arrival.value.coerceIn(0f, 1f) else 1f
        alpha = .74f + .26f * progress
        translationX = direction * 12.dp.toPx() * (1f - progress)
        translationY = 3.dp.toPx() * (1f - progress)
    }) { content() }
}

@Composable
internal fun TabletMainRail(
    selected: MainTab, unreadChat: Int, unreadNotice: Int,
    onSelect: (MainTab) -> Unit, onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    // Scroll only at unusually short/freeform sizes, and never depend on IME
    // height for the decision to show this rail.
    Column(modifier.width(94.dp).fillMaxHeight().background(colors.surface.copy(alpha = .92f))
        .statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 7.dp, vertical = 12.dp)
        .testTag("tablet-navigation-rail"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("深度", style = MaterialTheme.typography.titleMedium, color = colors.primary, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 6.dp), maxLines = 1)
        MainTab.entries.forEach { tab ->
            val (icon, label) = when (tab) {
                MainTab.HOME -> Icons.Outlined.Home to "首页"
                MainTab.CHAT -> Icons.Outlined.ChatBubbleOutline to "消息"
                MainTab.CREATE -> Icons.Outlined.Add to "发布"
                MainTab.NOTIFICATION -> Icons.Outlined.Notifications to "通知"
                MainTab.PROFILE -> Icons.Outlined.Person to "我的"
            }
            val count = when (tab) {
                MainTab.CHAT -> unreadChat
                MainTab.NOTIFICATION -> unreadNotice
                else -> 0
            }
            NavigationRailItem(
                selected = selected == tab,
                onClick = { if (tab == MainTab.CREATE) onCreate() else onSelect(tab) },
                icon = {
                    BadgedBox(badge = { if (count > 0) Badge { Text(if (count > 99) "99+" else count.toString()) } }) {
                        Icon(icon, contentDescription = label)
                    }
                },
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                alwaysShowLabel = true,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            )
        }
    }
}

@Composable
internal fun TabletEmptyConversation() {
    Box(Modifier.fillMaxSize().communityCanvas().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.ChatBubbleOutline, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Text("选择一个会话", style = MaterialTheme.typography.titleLarge)
            Text("消息、表情与群聊工具将在这里显示", color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun TabletPostIndex(
    posts: List<PostItemDto>,
    selectedId: String,
    loading: Boolean,
    more: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onMore: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val list = rememberLazyListState(initialFirstVisibleItemIndex = posts.indexOfFirst { it.id == selectedId }.coerceAtLeast(0))
    Column(Modifier.fillMaxSize().communityCanvas().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回原列表") }
            Text("文章列表", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            items(posts.distinctBy { it.id }, key = { it.id }, contentType = { "tablet-post-index" }) { post ->
                val selected = post.id == selectedId
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(if (selected) colors.primaryContainer else colors.surfaceVariant.copy(alpha = .34f))
                    .selectable(selected, onClick = { onSelect(post.id) }, role = Role.Tab)
                    .padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(post.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        color = if (selected) colors.onPrimaryContainer else colors.onSurface)
                    Text(post.authorNickname ?: post.authorUsername ?: post.author?.nickname ?: "居民",
                        style = MaterialTheme.typography.labelMedium, color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (posts.isEmpty() && !loading) item { Text(error ?: "当前列表暂无文章", Modifier.padding(12.dp)) }
            if (loading || more || error != null) item {
                TextButton(onClick = onMore, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text(if (loading) "加载中…" else if (error != null) "重试" else "加载更多")
                }
            }
        }
    }
}
