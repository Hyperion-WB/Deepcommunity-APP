package top.deepcommunity.app.ui.travel

import androidx.compose.foundation.background
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.ui.toolbox.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun travelDate(seconds: Long): String = runCatching {
    DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA).withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochSecond(seconds))
}.getOrDefault("")
private fun remainingTime(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    return if (s >= 3600) "${s / 3600}时${(s % 3600) / 60}分" else "${s / 60}分${s % 60}秒"
}

@Composable
fun TravelOfficeScreen(onBack: () -> Unit, active: Boolean = true, vm: TravelOfficeViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsState()
    val life = LocalLifecycleOwner.current.lifecycle
    var now by remember { mutableLongStateOf(ui.serverNow()) }
    LaunchedEffect(active, life) {
        if (active) life.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            vm.sync()
            while (isActive) {
                now = vm.ui.value.serverNow()
                vm.syncIfDue(now)
                delay(1000)
            }
        }
    }
    var savingArt by rememberSaveable { mutableStateOf("") }
    var savingGeneration by rememberSaveable { mutableLongStateOf(-1) }
    val saveOriginal = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val art = savingArt
        val generation = savingGeneration
        savingArt = ""; savingGeneration = -1
        if (uri != null && art.isNotBlank()) vm.downloadOriginal(art, uri, generation)
    }
    TravelOfficeContent(ui, now, onBack, vm::sync, vm::action, vm::history, vm::openShare, vm::share, vm::closeShare,
        downloadOriginal = { art ->
            if (savingArt.isEmpty() && ui.office?.canDownload(art) == true && !ui.downloading) {
                savingArt = art; savingGeneration = vm.downloadGeneration()
                saveOriginal.launch("D-Travel-$art.png")
            }
        })
}

@Composable
internal fun TravelOfficeContent(
    ui: TravelUi, now: Long, onBack: () -> Unit, refresh: () -> Unit,
    action: (TravelAction) -> Unit, history: (Boolean, String, Boolean) -> Unit,
    openShare: (TravelLetter) -> Unit, share: (String) -> Unit, closeShare: () -> Unit,
    downloadOriginal: (String) -> Unit = {}
) {
    val office = ui.office
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var region by rememberSaveable { mutableStateOf("全部") }
    var cityQuery by rememberSaveable { mutableStateOf("") }
    var cityLimit by rememberSaveable { mutableIntStateOf(15) }
    var cityUnvisited by rememberSaveable { mutableStateOf(false) }
    var albumQuery by rememberSaveable { mutableStateOf("") }
    var albumRegion by rememberSaveable { mutableStateOf("全部") }
    var albumFilter by rememberSaveable { mutableStateOf("全部") }
    var albumLimit by rememberSaveable { mutableIntStateOf(15) }
    var companion by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf("") }
    var hours by rememberSaveable { mutableIntStateOf(2) }
    var gear by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var queue by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var depart by remember { mutableStateOf(false) }
    var opened by rememberSaveable { mutableIntStateOf(0) }
    val enabled = office != null && !ui.busy && !ui.needsSync
    val listState = key(tab) { rememberLazyListState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(office?.version, office?.trip?.city) {
        if (office != null) {
            if (chosen !in office.cities) chosen = office.cities.keys.firstOrNull().orEmpty()
            if (!office.knownCompanion(companion)) companion = ""
            gear = ArrayList(gear.filter { it in office.owned || (it == "meal" && office.meals > 0) })
            queue = ArrayList(queue.filter { id -> queuedTravelCities(office).any { it.id == id } }.take(2))
            if (office.trip != null) { depart = false; gear = arrayListOf(); queue = arrayListOf(); companion = "" }
        }
    }
    ToolboxPageScaffold("D小妹旅行邮局", office?.let { "菜园金币 ${it.balance} · 已寄 ${it.count} 封信" }, onBack, refresh) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 760.dp).fillMaxSize().padding(horizontal = 12.dp)) {
                TravelTabs(listOf("小屋", "出发", "日记", "图鉴", "小铺"), tab, { selected ->
                    tab = selected
                    if (selected == 2 && office != null) history(ui.starred, ui.city, false)
                })
                if (ui.busy || ui.downloading) LinearProgressIndicator(Modifier.fillMaxWidth())
                ui.message?.let { Text(it, Modifier.padding(vertical = 5.dp), color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall) }
                if (ui.needsSync) {
                    GlyphButton(onClick = refresh, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) { Text("结果待确认 · 刷新邮局") }
                }
                if (office == null) {
                    if (ui.busy) ToolboxLoadingBox()
                    else ToolboxLoadError(ui.message ?: "尚未连接邮局", refresh)
                    return@Column
                }
                FeatheredLazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("travel-office-list"), state = listState, contentPadding = PaddingValues(top = 5.dp, bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (tab) {
                        0 -> {
                            item {
                                TravelPanel {
                                    val theme = office.decor.firstNotNullOfOrNull { travelTheme[it] } ?: "home"
                                    TravelPicture(theme, "D小妹的小屋", modifier = Modifier.fillMaxWidth().aspectRatio(1.85f))
                                    Text("欢迎回家，旅行家", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                                    Text("放下手机也能继续旅行，归来自动寄信、结算到菜园金币。")
                                    Text("邮戳 ${office.stamps.size} 种 · 重游券 ${office.tickets} 张 · 未读 ${office.unread} 封",
                                        color = MaterialTheme.colorScheme.primary)
                                    office.trip?.let { trip ->
                                        Text("正在前往 ${office.cities[trip.city]?.name ?: trip.city}", fontWeight = FontWeight.Bold)
                                        Text(if (now >= trip.end) "抵达待确认，请刷新邮局" else "剩余 ${remainingTime(trip.end - now)} · 预计 ${travelDate(trip.end)}")
                                        LinearProgressIndicator(progress = { ((now - trip.start).toFloat() / (trip.end - trip.start).coerceAtLeast(1)).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth())
                                        trip.companion?.takeIf(String::isNotBlank)?.let { Text("同行伙伴 · $it") }
                                        if (trip.queue.isNotEmpty()) Text("后续行程 · " + trip.queue.joinToString(" → ") { office.cities[it]?.name ?: it })
                                    } ?: GlyphButton(onClick = { tab = 1 }, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text("规划下一趟旅行") }
                                    if (office.unread > 0) GlyphTextButton(onClick = { tab = 2; history(false, "", false) }) { Text("查看新明信片") }
                                    if (office.passportAvailable()) office.letters.firstOrNull()?.let { letter ->
                                        val city = office.cities[letter.city]
                                        if (city != null) {
                                            Text("最近来信 · ${city.name}", fontWeight = FontWeight.SemiBold)
                                            TravelPicture(letterArt(city, letter), cardTitle(city, letterArt(city, letter)),
                                                Modifier.fillMaxWidth().aspectRatio(1.85f))
                                            GlyphTextButton(onClick = { tab = 2; opened = letter.number; history(false, "", false) }) { Text("阅读最近来信") }
                                        }
                                    }
                                }
                            }
                            item {
                                TravelPanel {
                                    Text("小屋装饰", style = MaterialTheme.typography.titleMedium)
                                    if (office.owned.none { it in travelDecor }) Text("在小铺购买装饰，给旅途留一个家。")
                                    office.owned.filter { it in travelDecor }.forEach { key ->
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(travelShop[key]?.first ?: key, Modifier.weight(1f))
                                            GlyphTextButton(onClick = { action(TravelAction("decorate", item = key)) }, enabled = enabled) {
                                                Text(if (key in office.decor) "收起" else "布置")
                                            }
                                        }
                                    }
                                    Text("展览架 ${office.display.size}/3", style = MaterialTheme.typography.titleSmall)
                                    office.display.forEach { key ->
                                        val city = office.cities[key.substringBeforeLast("-")]
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(city?.let { if (key.endsWith("-rare")) it.rare else it.gift } ?: key, Modifier.weight(1f))
                                            GlyphTextButton(onClick = { action(TravelAction("display", item = key)) }, enabled = enabled) { Text("收起") }
                                        }
                                    }
                                    GlyphTextButton(onClick = { tab = 3 }) { Text("从图鉴挑选展品") }
                                }
                            }
                        }
                        1 -> {
                            if (office.trip != null) item { TravelPanel { Text("旅行正在进行中，归来后再开始新行程。"); GlyphTextButton(onClick = { tab = 0 }) { Text("查看行程") } } }
                            else {
                                item {
                                    val regions = listOf("全部") + office.cities.values.map { it.region }.distinct()
                                    TravelTabs(regions, regions.indexOf(region).coerceAtLeast(0), { region = regions[it]; cityLimit = 15 })
                                    if (office.passportAvailable()) GlassSearchField(cityQuery,
                                        { cityQuery = it.take(80); cityLimit = 15 }, "搜索城市、地标、伙伴", Modifier.fillMaxWidth().padding(top = 6.dp))
                                    if (office.passportAvailable()) Row(verticalAlignment = Alignment.CenterVertically) {
                                        GlassChoicePill(cityUnvisited, cityUnvisited, { cityUnvisited = !cityUnvisited; cityLimit = 15 }, compact = true) { Text("仅未到访") }
                                        GlyphTextButton(onClick = {
                                            nextTravelCandidates(office).randomOrNull()?.let { chosen = it.id; region = "全部"; cityQuery = ""; cityUnvisited = false; cityLimit = 15 }
                                        }, enabled = enabled && nextTravelCandidates(office).isNotEmpty()) { Text("邮局帮我选") }
                                    }
                                }
                                item {
                                    TravelPanel {
                                        Text("行程准备 · ${office.cities[chosen]?.name.orEmpty()}", style = MaterialTheme.typography.titleMedium)
                                        TravelTabs(travelHours.map { "${it}小时" }, travelHours.indexOf(hours).coerceAtLeast(0), { hours = travelHours[it] })
                                        Text("装备", fontWeight = FontWeight.Bold)
                                        listOf("meal", "bag", "charm").forEach { key ->
                                            val available = if (key == "meal") office.meals > 0 else key in office.owned
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                Text(travelShop[key]?.first.orEmpty(), Modifier.weight(1f))
                                                Checkbox(key in gear, onCheckedChange = { check -> gear = ArrayList(if (check) (gear + key).distinct() else gear - key) }, enabled = available && enabled)
                                            }
                                        }
                                        if (office.passportAvailable()) {
                                            Text("同行伙伴", fontWeight = FontWeight.Bold)
                                            val friends = listOf("") + office.companions()
                                            if (friends.size == 1) Text("抵达一座城后，认识新的旅伴。", style = MaterialTheme.typography.bodySmall)
                                            else LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                items(friends, key = { it }) { friend ->
                                                    GlassChoicePill(companion == friend, companion == friend,
                                                        { companion = friend }, compact = true) {
                                                        Text(if (friend.isEmpty()) "独自旅行" else friend)
                                                    }
                                                }
                                            }
                                        }
                                        Text("连续行程 · 最多再选 2 站（同样时长，不额外携带装备）", style = MaterialTheme.typography.bodySmall)
                                        val q = queuedTravelCities(office)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(q, key = { it.id }) { city ->
                                                val selected = city.id in queue
                                                GlassChoicePill(selected, selected, {
                                                    queue = ArrayList(if (selected) queue - city.id else if (queue.size < 2) queue + city.id else queue)
                                                }, compact = true) { Text(city.name) }
                                            }
                                        }
                                        Text("基础归来收益 ${office.base * (hours / 2)} 农场金币 · 不收税")
                                        GlyphButton(onClick = { depart = true }, enabled = enabled && canTravel(office, chosen),
                                            modifier = Modifier.fillMaxWidth()) { Text("确认行程") }
                                    }
                                }
                                val cities = passportSearch(office.cities.values, cityQuery, region).filter {
                                    !cityUnvisited || (office.stamps[it.id]?.visits ?: 0) == 0
                                }
                                if (cities.isEmpty()) item { ToolboxEmptyBox("未找到符合条件的城市") }
                                items(cities.take(cityLimit), key = { it.id }) { city ->
                                    val reason = office.routes[city.id].orEmpty()
                                    TravelPanel {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            TravelPicture(city.id, city.name, modifier = Modifier.size(92.dp, 72.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(city.name + " · " + city.region, style = MaterialTheme.typography.titleMedium)
                                                Text(city.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                Text(if (reason.isEmpty()) city.place else reason, style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            GlyphTextButton(onClick = { chosen = city.id; scope.launch { listState.animateScrollToItem(0) } }, enabled = enabled && canTravel(office, city.id)) {
                                                Text(if (chosen == city.id) "已选" else "选择")
                                            }
                                        }
                                    }
                                }
                                if (cities.size > cityLimit) item {
                                    GlyphButton(onClick = { cityLimit += 15 }, modifier = Modifier.fillMaxWidth()) { Text("展开更多城市 · ${cities.size - cityLimit}") }
                                }
                            }
                        }
                        2 -> {
                            item {
                                TravelPanel {
                                    Text("旅行日记 · ${office.count} 封", style = MaterialTheme.typography.titleMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        GlyphTextButton(onClick = { history(false, "", false); opened = 0 }, enabled = !ui.busy) { Text("全部") }
                                        GlyphTextButton(onClick = { history(true, "", false); opened = 0 }, enabled = !ui.busy) { Text("收藏") }
                                        if (office.unread > 0) GlyphTextButton(onClick = { action(TravelAction("read")) }, enabled = enabled) { Text("全部已读") }
                                    }
                                    if (ui.starred) Text("正在查看收藏", color = MaterialTheme.colorScheme.primary)
                                    if (ui.city.isNotEmpty()) Text("城市：${office.cities[ui.city]?.name.orEmpty()}")
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(office.stamps.keys.toList(), key = { it }) { id ->
                                            GlassChoicePill(ui.city == id, ui.city == id, { history(false, id, false); opened = 0 }, compact = true) {
                                                Text(office.cities[id]?.name.orEmpty())
                                            }
                                        }
                                    }
                                }
                            }
                            if (ui.letters.isEmpty()) item { ToolboxEmptyBox("还没有明信片，出发去旅行吧") }
                            items(ui.letters, key = { it.number }) { letter ->
                                val city = office.cities[letter.city]
                                val art = city?.let { letterArt(it, letter) } ?: letter.city
                                TravelPanel {
                                    TravelPicture(art, city?.let { cardTitle(it, art) } ?: letter.city,
                                        modifier = Modifier.fillMaxWidth().aspectRatio(if (opened == letter.number) 1.5f else 2.2f),
                                        preview = office.passportAvailable() && opened == letter.number)
                                    if (city != null && office.passportAvailable()) Text(cardTitle(city, art), fontWeight = FontWeight.Medium)
                                    listOfNotNull(letter.postmark, letter.weather?.let { "故事天气 · $it" }, letter.companion?.takeIf(String::isNotBlank)?.let { "同行 · $it" })
                                        .takeIf { it.isNotEmpty() }?.let { Text(it.joinToString(" · "), style = MaterialTheme.typography.bodySmall) }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(city?.name.orEmpty() + " · " + travelDate(letter.end), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                        GlyphTextButton(onClick = { action(TravelAction("star", item = letter.number.toString())) }, enabled = enabled) {
                                            Text(if (letter.star) "★ 已收藏" else "☆ 收藏")
                                        }
                                    }
                                    Text(letter.story, maxLines = if (opened == letter.number) Int.MAX_VALUE else 3,
                                        overflow = TextOverflow.Ellipsis)
                                    Text("农场金币 +${letter.coins} · 特产 ${letter.gift} · 珍藏 ${letter.rare}", style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlyphTextButton(onClick = { opened = if (opened == letter.number) 0 else letter.number }) {
                                            Text(if (opened == letter.number) "收起" else "展开信件")
                                        }
                                        GlyphTextButton(onClick = { openShare(letter) }, enabled = enabled && !ui.shareUncertain) { Text("寄到群聊") }
                                    }
                                    if (opened == letter.number && office.canDownload(art)) {
                                        GlyphTextButton(onClick = { downloadOriginal(art) }, enabled = enabled && !ui.downloading,
                                            modifier = Modifier.fillMaxWidth()) { Text("下载已收藏原图 PNG") }
                                    }
                                }
                            }
                            if (ui.hasMore) item { GlyphButton(onClick = { history(ui.starred, ui.city, true) },
                                enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) { Text("加载更多明信片") } }
                        }
                        3 -> {
                            val passport = office.passportAvailable()
                            item {
                                TravelPanel {
                                    Text("已收集 ${office.stamps.size} / ${office.cities.size} 枚不同邮戳",
                                        style = MaterialTheme.typography.titleMedium)
                                    if (passport) {
                                        Text("旅行护照 · ${passportTitle(office.stamps.size)}", color = MaterialTheme.colorScheme.primary)
                                        Text("${collectedCards(office)} / ${passportCards(office)} 张明信片 · 双卡城市重游解锁第二幅")
                                        Text("四季邮戳 ${office.stamps.values.sumOf { it.marks.distinct().size }} / ${office.cities.size * 8} · 北京时间抵达季节及昼夜", style = MaterialTheme.typography.bodySmall)
                                        Text("城市勋章 · " + listOf(5, 20, 50, 100).joinToString("  ") { if (office.stamps.size >= it) "✓ ${it}城" else "○ ${it}城" }, style = MaterialTheme.typography.bodySmall)
                                        val levels = listOf(5, 20, 50, 100)
                                        val next = levels.firstOrNull { it > office.stamps.size }
                                        Text(if (next != null) "下一阶段：$next 城 · 还差 ${next - office.stamps.size} 城" else "已完成百城收藏")
                                        LinearProgressIndicator(progress = { (office.stamps.size / (next ?: 100).toFloat()).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth())
                                        if (office.companions().isNotEmpty()) {
                                            Text("旅行伙伴 · 相遇 ${office.companions().size} 种", fontWeight = FontWeight.SemiBold)
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(office.companions(), key = { it }) { name ->
                                                    val count = office.bonds[name] ?: 0
                                                    Column {
                                                        Text(name, fontWeight = FontWeight.Medium)
                                                        Text("${if (count >= 10) "挚友" else if (count >= 3) "好友" else "初识"} · 同行 $count 次", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    GlassSearchField(albumQuery, { albumQuery = it.take(80); albumLimit = 15 },
                                        "搜索城市、地标、旅伴、卡名", Modifier.fillMaxWidth())
                                    val regions = listOf("全部") + office.cities.values.map { it.region }.distinct()
                                    TravelTabs(regions, regions.indexOf(albumRegion).coerceAtLeast(0), { albumRegion = regions[it]; albumLimit = 15 })
                                    val filters = listOf("全部", "已到访", "未到访") + if (passport) listOf("重游卡") else emptyList()
                                    TravelTabs(filters, filters.indexOf(albumFilter).coerceAtLeast(0), { albumFilter = filters[it]; albumLimit = 15 })
                                }
                            }
                            val catalog = passportSearch(office.cities.values, albumQuery, albumRegion).filter { city ->
                                val visited = (office.stamps[city.id]?.visits ?: 0) > 0
                                when (albumFilter) {
                                    "已到访" -> visited
                                    "未到访" -> !visited
                                    "重游卡" -> !city.second.isNullOrBlank()
                                    else -> true
                                }
                            }
                            if (catalog.isEmpty()) item { ToolboxEmptyBox("未找到符合条件的邮戳") }
                            items(catalog.take(albumLimit), key = { it.id }) { city ->
                                val stamp = office.stamps[city.id]
                                TravelPanel {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        TravelPicture(city.id, city.name, Modifier.size(98.dp, 72.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(city.name + " · " + city.region, fontWeight = FontWeight.Medium)
                                            Text(city.title + " · " + city.animal, style = MaterialTheme.typography.bodySmall)
                                            Text(if (stamp != null) "到访 ${stamp.visits} 次 · 特产 ${stamp.gift} · 珍藏 ${stamp.rare}" else "尚未到访")
                                        }
                                    }
                                    if (passport && !city.second.isNullOrBlank()) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically) {
                                            if (stamp?.second == true) TravelPicture("${city.id}-return", city.second, Modifier.size(98.dp, 72.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(city.second, fontWeight = FontWeight.Medium)
                                                Text(if (stamp?.second == true) "重游卡已收集" else "重游后可收集", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                    if (stamp != null) {
                                        if (stamp.marks.isNotEmpty()) Text("季节邮戳 · " + stamp.marks.joinToString("、"), style = MaterialTheme.typography.bodySmall)
                                        if (stamp.gift > 0) GlyphTextButton(onClick = { action(TravelAction("display", item = "${city.id}-gift")) }, enabled = enabled) {
                                            Text(if ("${city.id}-gift" in office.display) "收起 ${city.gift}" else "展示 ${city.gift}")
                                        }
                                        if (stamp.rare > 0) GlyphTextButton(onClick = { action(TravelAction("display", item = "${city.id}-rare")) }, enabled = enabled) {
                                            Text(if ("${city.id}-rare" in office.display) "收起 ${city.rare}" else "展示 ${city.rare}")
                                        }
                                        GlyphTextButton(onClick = { tab = 2; history(false, city.id, false) }, enabled = !ui.busy) { Text("查看来信") }
                                        if (office.canDownload(city.id)) GlyphTextButton(onClick = { downloadOriginal(city.id) }, enabled = enabled && !ui.downloading) { Text("下载城市卡原图") }
                                        if (office.canDownload("${city.id}-return")) GlyphTextButton(onClick = { downloadOriginal("${city.id}-return") }, enabled = enabled && !ui.downloading) { Text("下载重游卡原图") }
                                    }
                                }
                            }
                            if (catalog.size > albumLimit) item {
                                GlyphButton(onClick = { albumLimit += 15 }, modifier = Modifier.fillMaxWidth()) { Text("展开更多图鉴 · ${catalog.size - albumLimit}") }
                            }
                        }
                        else -> {
                            item { Text("余额 ${office.balance} 农场金币", style = MaterialTheme.typography.titleMedium) }
                            items(office.prices.entries.toList(), key = { it.key }) { (key, price) ->
                                val title = travelShop[key] ?: (key to "")
                                TravelPanel {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        travelTheme[key]?.let { TravelPicture(it, title.first, Modifier.size(82.dp, 66.dp)) }
                                        Column(Modifier.weight(1f)) {
                                            Text(title.first, fontWeight = FontWeight.SemiBold)
                                            Text(title.second, style = MaterialTheme.typography.bodySmall)
                                            Text(if (key == "meal") "库存 ${office.meals} 份" else if (key in office.owned) "已拥有" else "${price} 金币")
                                        }
                                        GlyphButton(onClick = { confirm = key }, enabled = enabled && key !in office.owned && office.balance >= price) {
                                            Text(if (key in office.owned) "已拥有" else "购买")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    val buying = confirm
    if (office != null && buying != null) GlassAlertDialog(
        onDismissRequest = { confirm = null }, title = { Text("购买${travelShop[buying]?.first.orEmpty()}？") },
        text = { Text("将使用 ${office.prices[buying]} 菜园金币，确认后永久生效或进入便当库存。") },
        confirmButton = { GlyphTextButton(onClick = { confirm = null; action(TravelAction("buy", item = buying)) }, enabled = enabled) { Text("确认购买") } },
        dismissButton = { GlyphTextButton(onClick = { confirm = null }) { Text("取消") } }
    )
    if (office != null && depart) GlassAlertDialog(
        onDismissRequest = { depart = false }, title = { Text("出发去 ${office.cities[chosen]?.name.orEmpty()}？") },
        text = { Text("旅行 ${hours} 小时" + (if (queue.isNotEmpty()) "，连续 ${queue.size + 1} 站" else "") +
            (if (office.routes[chosen] == "重游券") "，使用 1 张重游券" else "") +
            (if (office.knownCompanion(companion)) "，同行伙伴：$companion" else "") + "。离线也会按时完成。") },
        confirmButton = { GlyphTextButton(onClick = {
            depart = false; tab = 0
            action(TravelAction("go", item = chosen, hours = hours, gear = gear.toSet(), queue = queue,
                ticket = office.routes[chosen] == "重游券", companion = companion.takeIf(office::knownCompanion).orEmpty()))
        }, enabled = enabled && canTravel(office, chosen)) { Text("开始旅行") } },
        dismissButton = { GlyphTextButton(onClick = { depart = false }) { Text("取消") } }
    )
    ui.rooms?.let { rooms ->
        GlassAlertDialog(
            onDismissRequest = closeShare, title = { Text("明信片寄到群聊") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("仅分享明信片图片和故事，不公开金币、奖励或后续行程。")
                    if (ui.shareUncertain) Text("发送待确认，重试只允许原群聊。", color = MaterialTheme.colorScheme.error)
                    if (rooms.isEmpty()) Text("没有可发送的已加入群聊")
                    androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 240.dp)) {
                        items(rooms, key = { it.id }) { room ->
                            GlyphTextButton(onClick = { share(room.id) }, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) {
                                Text(room.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }, confirmButton = { GlyphTextButton(closeShare, enabled = !ui.busy) { Text("关闭") } }
        )
    }
}

@Composable
private fun TravelTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
        items(labels.size) { index ->
            GlassChoicePill(selected == index, selected == index, { onSelect(index) }, compact = true) { Text(labels[index], maxLines = 1) }
        }
    }
}

@Composable private fun TravelPanel(content: @Composable ColumnScope.() -> Unit) {
    GlassSettingsSurface {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp), content = content)
    }
}

@Composable private fun TravelPicture(key: String, label: String, modifier: Modifier = Modifier, preview: Boolean = false) {
    AsyncImage(model = if (preview) travelPreview(key) else travelArt(key), contentDescription = label,
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentScale = ContentScale.Crop)
}
