package top.deepcommunity.app.ui.blessings

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.deepcommunity.app.R
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.ui.common.announcementDismissalKey
import top.deepcommunity.app.ui.toolbox.*
import java.time.Instant
import java.time.temporal.ChronoUnit

private data class BlessingStyle(val art: Int, val light: Long, val dark: Long)
private val styles = mapOf(
    "festive" to BlessingStyle(R.drawable.blessing_festive, 0xFFFFE7C6, 0xFF44252B),
    "sakura" to BlessingStyle(R.drawable.blessing_sakura, 0xFFF8E3F6, 0xFF432B49),
    "starlight" to BlessingStyle(R.drawable.blessing_starlight, 0xFFEAEBFF, 0xFF262E57),
    "lantern" to BlessingStyle(R.drawable.blessing_lantern, 0xFFFFE2B9, 0xFF45311F),
    "cozy" to BlessingStyle(R.drawable.blessing_cozy, 0xFFEEF0DA, 0xFF2C392E),
    "wedding" to BlessingStyle(R.drawable.blessing_wedding, 0xFFFFE2D9, 0xFF681F29),
    "birthday" to BlessingStyle(R.drawable.blessing_birthday, 0xFFFCE5EA, 0xFF493246),
    "newyear" to BlessingStyle(R.drawable.blessing_newyear, 0xFFFFE5C4, 0xFF512E28),
    "summer" to BlessingStyle(R.drawable.blessing_summer, 0xFFDBF6F2, 0xFF234E58),
    "midautumn" to BlessingStyle(R.drawable.blessing_midautumn, 0xFFFFECD2, 0xFF3C3257),
    "winter" to BlessingStyle(R.drawable.blessing_winter, 0xFFE0F0FF, 0xFF2E3B53),
    "christmas" to BlessingStyle(R.drawable.blessing_christmas, 0xFFDFEFE2, 0xFF254A40),
)

@Composable
private fun CelebrationPortrait(style: String, modifier: Modifier = Modifier) {
    Image(painterResource((styles[style] ?: styles.getValue("festive")).art), contentDescription = null,
        modifier = modifier.size(60.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BlessingBannerContent(event: BlessingEvent, wishes: List<BlessingWish>, busy: Boolean,
    open: () -> Unit, collapse: () -> Unit, dismiss: () -> Unit, quick: () -> Unit, preview: Boolean = false) {
    val motion = controlMotionAllowed()
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    val style = styles[event.style] ?: styles.getValue("festive")
    val bg = Color(if (dark) style.dark else style.light)
    val ink = if (dark) Color(0xFFFFF3DF) else Color(0xFF482E34)
    val phase = if (motion) {
        val infinite = rememberInfiniteTransition(label = "celebration-particles")
        infinite.animateFloat(0f, 1f, infiniteRepeatable(tween(11_000, easing = LinearEasing)), label = "particles")
    } else remember { mutableFloatStateOf(0f) }
    val rows = remember(wishes) { visibleWishes(wishes).take(8) }
    var wishIndex by remember(event.id, rows.size) { mutableIntStateOf(0) }
    LaunchedEffect(motion, event.id, rows.size, event.speed, event.showDanmu) {
        if (motion && event.showDanmu && rows.size > 1) while (isActive) {
            delay(when (event.speed) { "fast" -> 3000L; "slow" -> 7000L; else -> 5000L })
            wishIndex = (wishIndex + 1) % rows.size
        }
    }
    GlassBox(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp),
        shape = RoundedCornerShape(19.dp), borderColor = bg.copy(alpha = .6f), backgroundColor = bg) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp))
            .drawBehind {
                // Only small background particles move; D小妹 is a static portrait.
                for (i in 0 until 8) {
                    val x = size.width * ((i * 17 + 7) % 100) / 100f
                    val p = (phase.value + i * .137f) % 1f
                    drawCircle(ink.copy(alpha = .10f + .08f * (i % 2)), radius = (2 + i % 3).dp.toPx(),
                        center = Offset(x, p * size.height))
                }
            }.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                CelebrationPortrait(event.style)
                Column(Modifier.weight(1f)) {
                    Text(if (event.style == "wedding") "囍 · 限时祝福" else "限时祝福", color = ink,
                        style = MaterialTheme.typography.labelSmall)
                    Text(event.title, color = ink, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (event.subtitle.isNotBlank()) Text(event.subtitle, color = ink, style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!preview) {
                    GlassIconButton(collapse) { GlyphIcon(Icons.Outlined.KeyboardArrowDown, "收起横幅") }
                    GlassIconButton(dismiss) { GlyphIcon(Icons.Outlined.Close, "关闭本次横幅") }
                }
            }
            if (event.showDanmu) Text(rows.getOrNull(wishIndex)?.let { "${it.author} · ${it.content}" } ?: "把一份温柔与祝福留在这里吧",
                Modifier.fillMaxWidth().padding(horizontal = 7.dp).then(if (motion) Modifier.basicMarquee() else Modifier),
                color = ink, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!preview) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (event.allowWishes && event.quickWishes.isNotEmpty()) GlyphTextButton(onClick = quick, enabled = !busy) { Text("一键祝福", color = ink) }
                GlyphTextButton(onClick = open) { Text(if (event.allowWishes) "送祝福" else "看留言", color = ink) }
            }
        }
    }
}

@Composable
internal fun SiteBlessingHost(onOpen: (String) -> Unit,
    vm: BlessingViewModel = hiltViewModel(key = "site-blessing-main"), content: @Composable () -> Unit) {
    val ui by vm.ui.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(vm, lifecycle, ui.owner) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                vm.refreshActive()
                delay(if (vm.ui.value.active?.event != null) 30_000 else 90_000)
            }
        }
    }
    val active = ui.active
    val event = active?.event?.takeIf { it.active }
    LaunchedEffect(active?.serverNow, event?.id, event?.endsAt, active?.nextStart) {
        val start = blessingInstant(active?.serverNow) ?: return@LaunchedEffect
        val boundary = blessingInstant(event?.endsAt ?: active?.nextStart) ?: return@LaunchedEffect
        val waitMs = boundary.toEpochMilli() - start.toEpochMilli()
        // A stale next_start must not turn the optional banner into a tight polling loop.
        if (event == null && waitMs <= 0L) return@LaunchedEffect
        delay(waitMs.coerceAtLeast(100L))
        if (event != null) vm.expire(event.id)
        vm.refreshActive()
    }
    val key = event?.let { announcementDismissalKey(ui.owner, "blessing", it.id, it.startsAt, it.title, it.subtitle) }
    val prefs = LocalContext.current.applicationContext.getSharedPreferences("announcement_dismissals", Context.MODE_PRIVATE)
    var dismissed by remember(key) { mutableStateOf(key != null && prefs.getBoolean(key, false)) }
    DisposableEffect(key, prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            if (key == changed) dismissed = key != null && prefs.getBoolean(key, false)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val narrowLandscape = top.deepcommunity.app.ui.navigation.LocalTabletWindow.current.compactLandscape
    var collapsed by rememberSaveable(key, narrowLandscape) { mutableStateOf(narrowLandscape) }
    val show = event != null && key != null && !dismissed
    Column(Modifier.fillMaxSize().then(if (show) Modifier.statusBarsPadding() else Modifier)) {
        if (show && event != null) {
            if (collapsed) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("✦ " + event.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium)
                GlassIconButton({ collapsed = false }) { GlyphIcon(Icons.Outlined.KeyboardArrowUp, "展开祝福横幅") }
            } else BlessingBannerContent(event, active?.wishes.orEmpty(), ui.busy,
                open = { onOpen(event.id) }, collapse = { collapsed = true },
                dismiss = { if (key != null) prefs.edit().putBoolean(key, true).apply(); dismissed = true },
                quick = { vm.send(event) })
            ui.message?.let { Text(it, Modifier.padding(horizontal = 15.dp), style = MaterialTheme.typography.labelSmall) }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
    }
}

@Composable
internal fun BlessingHistoryScreen(initialEvent: String?, onBack: () -> Unit, vm: BlessingViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsState()
    var chosen by rememberSaveable { mutableStateOf(initialEvent) }
    var draft by rememberSaveable(chosen) { mutableStateOf("") }
    val context = LocalContext.current
    LaunchedEffect(chosen) { if (chosen == null) vm.events() else vm.board(chosen.orEmpty()) }
    LaunchedEffect(ui.message) { if (ui.message in listOf("祝福已记录", "祝福已送达")) draft = "" }
    ToolboxPageScaffold("全站祝福墙", if (chosen == null) "往期活动" else "祝福留言", onBack,
        onRefreshClick = { if (chosen == null) vm.events() else vm.board(chosen.orEmpty()) }) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 700.dp).fillMaxSize().padding(14.dp)) {
                if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                ui.message?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
                val event = ui.event?.takeIf { it.id == chosen }
                if (chosen == null) {
                    FeatheredLazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (ui.events.isEmpty() && !ui.busy) item { ToolboxEmptyBox("暂无已发布的祝福活动") }
                        items(ui.events, key = { it.id }) { row ->
                            GlassSettingsSurface {
                                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CelebrationPortrait(row.style)
                                    Column(Modifier.weight(1f)) {
                                        Text(row.title, fontWeight = FontWeight.SemiBold)
                                        Text(if (row.active) "进行中" else "已结束", style = MaterialTheme.typography.labelSmall)
                                        Text(row.subtitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    GlyphTextButton(onClick = { chosen = row.id }, enabled = !ui.busy) { Text("查看") }
                                }
                            }
                        }
                        if (ui.moreEvents) item { GlyphTextButton(onClick = { vm.events(more = true) }, enabled = !ui.busy) { Text("更多活动") } }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        GlyphTextButton(onClick = { chosen = null }, enabled = !ui.busy) { Text("全部活动") }
                        if (event?.active == true) GlyphTextButton(onClick = {
                            val key = announcementDismissalKey(ui.owner, "blessing", event.id, event.startsAt, event.title, event.subtitle)
                            if (key != null) context.applicationContext.getSharedPreferences("announcement_dismissals", Context.MODE_PRIVATE).edit().remove(key).apply()
                        }) { Text("恢复横幅") }
                    }
                    if (event != null) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            CelebrationPortrait(event.style)
                            Column(Modifier.weight(1f)) {
                                Text(event.title, style = MaterialTheme.typography.titleLarge)
                                Text(event.subtitle)
                                Text("结束：${blessingDate(event.endsAt)}（北京时间）", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (event.active && event.allowWishes) {
                            OutlinedTextField(draft, { draft = it.take(100) }, label = { Text("写下祝福") },
                                supportingText = { Text("${draft.length}/100") }, modifier = Modifier.fillMaxWidth(), maxLines = 3, enabled = !ui.busy)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (event.quickWishes.isNotEmpty()) GlyphTextButton(onClick = { vm.send(event) }, enabled = !ui.busy) { Text("一键祝福") }
                                GlyphButton(onClick = { vm.send(event, draft) }, enabled = !ui.busy && draft.isNotBlank()) { Text("发送祝福") }
                            }
                        } else Text("活动已结束或暂停留言", style = MaterialTheme.typography.bodySmall)
                    }
                    FeatheredLazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (ui.wishes.isEmpty() && !ui.busy) item { ToolboxEmptyBox("还没有留言") }
                        items(ui.wishes.takeIf { event != null }.orEmpty(), key = { it.id }) { wish ->
                            GlassSettingsSurface {
                                Column(Modifier.padding(12.dp)) {
                                    Text(wish.author, fontWeight = FontWeight.SemiBold)
                                    Text(wish.content)
                                    Text(blessingDate(wish.createdAt), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (event != null && ui.before != null) item { GlyphTextButton(onClick = { vm.board(chosen.orEmpty(), more = true) }, enabled = !ui.busy) { Text("更多留言") } }
                    }
                }
            }
        }
    }
}
