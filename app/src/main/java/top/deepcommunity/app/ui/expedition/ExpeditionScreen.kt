package top.deepcommunity.app.ui.expedition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import top.deepcommunity.app.core.designsystem.component.GlyphButton
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import top.deepcommunity.app.core.designsystem.component.QuietActivityDots
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.ui.toolbox.ToolboxPageScaffold

private enum class ExpeditionTab(val label: String) {
    Campaign("地图"), Collection("卡组"), Packs("补给"), Weekly("周赛"), Raid("首领"),
}

private val ExpeditionAsset = Regex("""expedition/(cards|bosses)/[a-z0-9_-]{1,60}\.webp""")

@Composable
internal fun ExpeditionPicture(path: String, description: String?, modifier: Modifier = Modifier) {
    if (!ExpeditionAsset.matches(path)) return
    val context = LocalContext.current
    val request = remember(context, path) {
        ImageRequest.Builder(context).data("file:///android_asset/$path").crossfade(false).build()
    }
    AsyncImage(
        model = request, contentDescription = description, modifier = modifier,
        contentScale = ContentScale.Crop, filterQuality = FilterQuality.None,
    )
}

@Composable
internal fun ExpeditionFarmEntry(onOpen: () -> Unit) {
    GlassBox(modifier = Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpeditionPicture(
                "expedition/cards/festival_gate.webp", null,
                Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)),
            )
            Column(Modifier.weight(1f)) {
                Text("菜园远征", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("像素卡牌 · 主线与每周挑战", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            GlyphButton(onClick = onOpen) { Text("进入") }
        }
    }
}

@Composable
internal fun ExpeditionScreen(
    active: Boolean,
    onBack: () -> Unit,
    vm: ExpeditionViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val owner = ui.ownerId ?: vm.ownerId
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { context.getSharedPreferences("expedition_appearance", 0) }
    var tab by rememberSaveable(owner) { mutableIntStateOf(ExpeditionTab.Campaign.ordinal) }
    var isText by remember(owner) { mutableStateOf(prefs.getBoolean("text:$owner", false)) }
    var shakePrice by remember(owner) { mutableIntStateOf(if (owner != null) prefs.getInt("direct-shake-price:$owner", 0) else 0) }
    val advertisedPrice = ui.profile?.draw?.cost
    val shakeEnabled = shakePrice > 0 && shakePrice == advertisedPrice
    LaunchedEffect(owner, advertisedPrice) {
        if (advertisedPrice != null && shakePrice > 0 && shakePrice != advertisedPrice) {
            shakePrice = 0
            if (owner != null) prefs.edit().remove("direct-shake-price:$owner").apply()
        }
    }
    var shakeRequest by remember(owner) { mutableIntStateOf(0) }
    val life = LocalLifecycleOwner.current.lifecycle
    val motion = rememberThemeMotionAllowed()
    LaunchedEffect(vm, life, active) {
        if (!active) return@LaunchedEffect
        life.repeatOnLifecycle(Lifecycle.State.RESUMED) { vm.refreshIfStale() }
    }
    var insideBack by remember { mutableStateOf<(() -> Unit)?>(null) }
    val registerBack: ((() -> Unit)?) -> Unit = remember { { insideBack = it } }
    val isPack = tab == ExpeditionTab.Packs.ordinal
    val shakeAvailable = rememberExpeditionShake(
        active && isPack && ui.profile != null && !ui.busy && !ui.loading && ui.receipt == null && shakeEnabled
    ) {
        shakeRequest++
    }
    val profile = ui.profile
    ToolboxPageScaffold(title = "菜园远征", subtitle = if (profile == null) "深度社区 · 原生卡牌" else null,
        onBackClick = { insideBack?.invoke() ?: onBack() }, onRefreshClick = { if (!ui.busy) vm.refresh() },
        trailingAction = {
            GlyphTextButton(onClick = {
                isText = !isText
                if (owner != null) prefs.edit().putBoolean("text:$owner", isText).apply()
            }) { Text(if (isText) "像素版" else "文字版") }
        },
    ) {
        if (profile == null) {
            Column(Modifier.fillMaxSize().navigationBarsPadding().padding(21.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally) {
                if (ui.loading) {
                    QuietActivityDots(true)
                    Text("正在读取远征进度", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(if (ui.unavailable) "远征服务还未开放" else "没能载入远征",
                        style = MaterialTheme.typography.titleLarge)
                    Text(ui.error ?: "等网站更新后再试，原有进度不会丢失。",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    GlyphButton(onClick = { vm.refresh() }) { Text("重新连接") }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${profile.coins} 金币", style = MaterialTheme.typography.labelLarge)
                Text("${profile.shards} 碎片", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.weight(1f))
                QuietActivityDots(ui.busy)
            }
            GlassTabs(
                ExpeditionTab.entries.map(ExpeditionTab::label), tab,
                {
                    if (it in ExpeditionTab.entries.indices && ui.receipt == null && !ui.busy) {
                        if (tab == ExpeditionTab.Raid.ordinal && it != tab) vm.refresh()
                        tab = it
                    }
                },
                Modifier.padding(horizontal = 12.dp),
                icons = listOf(Icons.Outlined.Landscape, Icons.Outlined.Style,
                    Icons.Outlined.AutoAwesome, Icons.Outlined.EmojiEvents, Icons.Outlined.Public),
            )
            ui.error?.takeIf { !isPack }?.let { error ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(error, Modifier.weight(1f), color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    GlyphTextButton(onClick = { vm.clearError() }) { Text("收起") }
                }
            }
            val tabState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            Box(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()) {
                tabState.SaveableStateProvider(tab) {
                    when (ExpeditionTab.entries[tab]) {
                        ExpeditionTab.Campaign -> ExpeditionCampaign(vm, ui, ui.deck, isText, registerBack)
                        ExpeditionTab.Collection -> ExpeditionCollection(vm, ui, isText)
                        ExpeditionTab.Packs -> ExpeditionPacks(vm, ui, isText, shakeRequest, shakeEnabled,
                            onShakeEnabledChange = { value ->
                                val price = if (value) profile.draw.cost.coerceAtLeast(0) else 0
                                shakePrice = price
                                if (owner != null) prefs.edit().putInt("direct-shake-price:$owner", price).apply()
                            }, reduceMotion = !motion || isText, shakeAvailable = shakeAvailable,
                            active = active, acceptedShakePrice = shakePrice)
                        ExpeditionTab.Weekly -> ExpeditionWeekly(vm, ui, isText, registerBack)
                        ExpeditionTab.Raid -> ExpeditionRaid(profile, isText, active)
                    }
                }
            }
        }
    }
}
