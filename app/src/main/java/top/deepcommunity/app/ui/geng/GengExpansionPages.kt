package top.deepcommunity.app.ui.geng

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.*

/** These controls only display server projections and send exact existing action
 * contracts through GengBrawlViewModel's persisted request/revision pipeline. */
@Composable
internal fun GengCampPanel(view: GengView, enabled: Boolean, action: GengAct, refresh: () -> Unit) {
    val camp = view.camp
    if (camp == null) { GengCard("放置远征", "当前版本的云存档尚未提供远征功能。"); return }
    val slots = camp.rows("slots").filter { it.number("slot") in 0..2 }
    val routes = camp.rows("routes").filter { it.flag("unlocked") }
    val ready = slots.count { it.field("job").flag("ready") }
    GengCard("放置远征", "未上阵伙伴离线探索，完成后回来领奖 · 营地 Lv.${camp.number("level")}") {
        GengSmall("${slots.count { it.flag("unlocked") }} 个开放席位 · $ready 个可领取")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GengAction("一键领奖", { action("expedition_claim_all", buildJsonObject {}) }, Modifier.weight(1f), enabled && ready > 0)
            GengAction("刷新状态", refresh, Modifier.weight(1f), enabled, isPrimary = false)
        }
    }
    slots.forEach { row ->
        val slot = row.number("slot")
        val job = row.field("job")
        GengCard("远征席位 ${slot + 1}",
            if (!row.flag("unlocked")) "升级营地后开放" else if (job == null) "空闲 · 选择路线" else if (job.flag("ready")) "远征完成，等待领取" else "正在远征") {
            when {
                !row.flag("unlocked") -> Unit
                job != null -> {
                    val route = camp.rows("routes").find { it.value("id") == job.value("route") }
                    Text(route?.value("name") ?: "远征任务", fontWeight = FontWeight.Bold)
                    GengSmall(if (job.flag("ready")) "伙伴等待归队" else "更新时剩余约 ${gengDuration(job.number("secondsLeft"))}")
                    GengSmall(job.field("reward").gengPoints())
                    GengSmall(job.value("collectible"))
                    val crew = job.labels("lineup")
                    if (crew.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        crew.take(5).forEach { id -> GengPortrait(id, Modifier.size(40.dp)) }
                    }
                    GengAction("领取奖励", { action("expedition_claim", buildJsonObject { put("slot", slot) }) },
                        enabled = enabled && job.flag("ready"))
                }
                routes.isEmpty() -> GengSmall("暂无已解锁路线，请先推进主线。")
                else -> ExpeditionPick(view, slot, routes, enabled, action)
            }
        }
    }
    val upgrade = camp.field("upgrade")
    GengCard("营地升级", if (upgrade == null) "已达到当前上限" else "升至 Lv.${upgrade.number("targetLevel")} · 需通关 ${upgrade.number("unlockStage")} 关") {
        if (upgrade != null) {
            val cost = upgrade.field("cost").gengPoints()
            var confirm by remember { mutableStateOf(false) }
            GengSmall("消耗 $cost")
            GengAction("升级营地", { confirm = true }, enabled = enabled && upgrade.flag("available"))
            if (confirm) GengDialog(onDismissRequest = { confirm = false }) {
                Text("确认升级营地？", style = MaterialTheme.typography.titleLarge)
                Text("花费 $cost，解锁新的远征席位。")
                GengDialogButton("确认升级", true) { confirm = false; if (enabled && upgrade.flag("available")) action("camp_upgrade", buildJsonObject {}) }
                GengDialogButton("取消", false) { confirm = false }
            }
        }
    }
}

@Composable
private fun ExpeditionPick(view: GengView, slot: Int, routes: List<JsonObject>, enabled: Boolean, action: GengAct) {
    var routeId by rememberSaveable(slot) { mutableStateOf(routes.firstOrNull().value("id")) }
    val route = routes.find { it.value("id") == routeId } ?: routes.first()
    val crew = route.number("crew").coerceIn(1, 5)
    var selected by rememberSaveable(slot, routeId) { mutableStateOf(arrayListOf<String>()) }
    val heroes = view.availableExpeditionHeroes()
    val ids = heroes.map { it.id }
    val picks = selected.filter { it in ids }.distinct().take(crew)
    val payload = view.expeditionPayload(slot, route.value("id"), picks)
    GengChoices(routes.associate { it.value("id") to "${it.value("name")} · ${it.number("hours")}小时" }, route.value("id")) {
        routeId = it
        selected = arrayListOf()
    }
    GengSmall("需要 $crew 名闲置伙伴 · 已选 ${picks.size}/$crew")
    GengSmall("归来奖励 · ${route.field("reward").gengPoints()}")
    if (heroes.isEmpty()) GengSmall("暂无闲置伙伴，已上阵与远征中的角色不可重复派遣。")
    if (heroes.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(heroes, key = { it.id }) { hero ->
            val picked = hero.id in picks
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GengPortrait(hero.id, Modifier.size(50.dp))
                GengAction(if (picked) "✓ ${hero.name}" else hero.name, {
                    selected = ArrayList(if (picked) picks - hero.id else (picks + hero.id).take(crew))
                }, enabled = enabled && (picked || picks.size < crew), isPrimary = picked)
            }
        }
    }
    GengAction("开始远征", {
        if (payload != null) { action("expedition_start", payload); selected = arrayListOf() }
    }, enabled = enabled && payload != null)
}

@Composable internal fun GengNewbiePanel(view: GengView, enabled: Boolean, action: GengAct) {
    val newbie = view.camp.field("newbie")
    if (newbie == null) { GengCard("七日成长", "云存档尚未提供成长任务。"); return }
    GengCard("七日成长", "成长第 ${newbie.number("ageDays")} 天 · 完成每日目标领取养成材料。") {
        val days = newbie.rows("days")
        GengMeter(days.count { it.flag("claimed") }, days.size.coerceAtLeast(1), Modifier.fillMaxWidth())
    }
    newbie.rows("days").forEach { day ->
        val n = day.number("day")
        GengCard("第 $n 日 · ${day.value("title")}", day.value("detail")) {
            GengSmall(day.field("reward").gengPoints())
            GengAction(if (day.flag("claimed")) "已领取" else if (day.flag("eligible")) "领取奖励" else "尚未达成",
                { action("newbie_claim", buildJsonObject { put("day", n) }) },
                enabled = enabled && n in 1..7 && day.flag("eligible") && !day.flag("claimed"))
        }
    }
}

@Composable internal fun GengCosmeticsPanel(view: GengView, enabled: Boolean, action: GengAct) {
    val cosmetics = view.camp.field("cosmetics")
    val collection = view.camp.field("collection")
    if (cosmetics == null && collection == null) { GengCard("外观与收藏", "云存档尚未提供纪念收藏。"); return }
    var purchase by remember { mutableStateOf<JsonObject?>(null) }
    GengCard("外观收藏", "皮肤与纪念品纯收藏，不增加战力。") {
        if (!cosmetics.value("equipped").isBlank() && cosmetics.value("equipped") != "none")
            GengAction("恢复默认外观", { action("cosmetic_equip", buildJsonObject { put("id", "none") }) }, enabled = enabled, isPrimary = false)
    }
    cosmetics.rows("catalog").forEach { row ->
        val owned = row.flag("owned")
        val equipped = row.flag("equipped")
        GengCard(row.value("name"), row.value("description")) {
            if (!row.flag("unlocked") && !owned) GengSmall(row.value("condition"))
            if (!owned) GengSmall("价格 · " + row.field("cost").gengPoints())
            GengAction(when { equipped -> "使用中"; owned -> "装备"; !row.flag("unlocked") -> "未解锁"; else -> "购买收藏" },
                { if (owned) action("cosmetic_equip", buildJsonObject { put("id", row.value("id")) }) else purchase = row },
                enabled = enabled && !equipped && (owned || row.flag("unlocked") && view.wallet.canPay(row.field("cost"))))
        }
    }
    GengCard("远征纪念品 · ${collection.number("count")}/${collection.rows("catalog").size}") {
        GengMeter(collection.number("count"), collection.rows("catalog").size.coerceAtLeast(1), Modifier.fillMaxWidth())
        collection.rows("catalog").forEach { row ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                GengMark(GengIcon.Star, Modifier.size(18.dp), if (row.flag("owned")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(row.value("name"), style = MaterialTheme.typography.titleSmall)
                    GengSmall(row.value("description"))
                }
                GengSmall(if (row.flag("owned")) "已收藏" else "待发现")
            }
        }
    }
    purchase?.let { row ->
        GengDialog(onDismissRequest = { purchase = null }) {
            Text("购买 ${row.value("name")}？", style = MaterialTheme.typography.titleLarge)
            Text("消耗 ${row.field("cost").gengPoints()}，不增加战力。")
            GengDialogButton("确认购买", true) {
                purchase = null
                if (enabled && view.wallet.canPay(row.field("cost"))) action("cosmetic_buy", buildJsonObject { put("id", row.value("id")) })
            }
            GengDialogButton("取消", false) { purchase = null }
        }
    }
}

@Composable internal fun GengOfflinePanel(view: GengView, enabled: Boolean, action: GengAct, refresh: () -> Unit) {
    val auto = view.offlineAuto
    if (auto == null) { GengCard("离线自动推图", "云端尚未开启此功能。"); return }
    val job = auto.field("job")
    val counts = gengOfflineCounts(auto)
    var count by rememberSaveable { mutableIntStateOf(counts.firstOrNull() ?: 10) }
    var confirm by remember { mutableStateOf("") }
    GengCard("离线自动推图", "每 ${auto.number("intervalSeconds")} 秒累积一场，回来后由服务器逐场结算，连续战败两次自动停止。") {
        if (auto.flag("active") && job != null) {
            GengSmall("已结算 ${job.number("settled")}/${job.number("count")} 场 · 待结算 ${job.number("due")} 场")
            GengMeter(job.number("settled"), job.number("count"), Modifier.fillMaxWidth())
            GengSmall("胜 ${job.number("wins")} · 负 ${job.number("losses")} · 下轮约 ${gengDuration(job.number("secondsToNext"))}")
            GengSmall("累计奖励 · " + job.field("rewards").gengPoints())
            GengAction("领取进度", { action("auto_collect", buildJsonObject {}) }, enabled = enabled && job.number("due") > 0)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GengAction("刷新状态", refresh, Modifier.weight(1f), enabled = enabled, isPrimary = false)
                GengAction("停止推图", { confirm = "stop" }, Modifier.weight(1f), enabled = enabled, isPrimary = false)
            }
            GengSmall("单次最多结算 ${auto.number("maxCollect")} 场；不会消耗战前料理。")
        } else {
            GengChoices(counts.associate { it.toString() to "$it 场" }, count.toString()) { count = it.toIntOrNull() ?: count }
            GengAction("开始离线推图", { confirm = "start" }, enabled = enabled && auto.flag("available") && count in counts)
            if (!auto.flag("available")) GengSmall("当前无可挑战主线或上阵伙伴，请先调整。")
            auto.field("last")?.let { last ->
                GengSmall("上次结算 ${last.number("settled")}/${last.number("count")} 场 · 胜 ${last.number("wins")} · 负 ${last.number("losses")}")
                GengSmall("战利品 · " + last.field("rewards").gengPoints())
                val reason = when (last.value("reason")) {
                    "defeated" -> "连续战败后停止"; "stopped" -> "手动停止"; "completed" -> "计划完成"
                    "lineup_changed" -> "阵容变化后停止"; else -> "当前不可继续"
                }
                GengSmall(reason)
            }
        }
    }
    if (confirm.isNotEmpty()) GengDialog(onDismissRequest = { confirm = "" }) {
        val stop = confirm == "stop"
        Text(if (stop) "停止本次离线推图？" else "开始 $count 场离线推图？", style = MaterialTheme.typography.titleLarge)
        Text(if (stop) "未结算的挑战机会将取消，已获得的奖励保留。" else "离开 APP 后照常累积挑战机会，回到页面时领取进度。在此期间不能改变阵容，不会消耗战前餐。")
        GengDialogButton("确认", true) {
            confirm = ""
            if (enabled) {
                if (stop && auto.flag("active")) action("auto_stop", buildJsonObject {})
                else if (!stop && !auto.flag("active") && auto.flag("available") && count in counts)
                    action("auto_start", buildJsonObject { put("count", count) })
            }
        }
        GengDialogButton("取消", false) { confirm = "" }
    }
}

@Composable internal fun GengExpansionChallenge(mode: String, view: GengView, enabled: Boolean, action: GengAct) {
    val end = view.endgame
    val data = end.field(mode)
    val title = when (mode) { "endless" -> "无尽梗塔"; "weeklyTrial" -> "每周试炼"; else -> "遗迹探险" }
    if (data == null) { GengCard(title, "云存档暂未提供此挑战。"); return }
    val can = enabled && !view.offlineAuto.flag("active") && view.team.any { it != null }
    var abandon by remember { mutableStateOf(false) }
    GengCard(title, when(mode) { "endless" -> "每周更换词缀与难度，策略胜过单纯堆战力"; "weeklyTrial" -> "按阵容限制挑战本周不同难度"; else -> "在随机增益之间进行选择，探索完整遗迹" }) {
        if (view.offlineAuto.flag("active")) GengSmall("离线推图正在执行，请先结算或停止。")
        if (!data.flag("unlocked")) {
            GengSmall("主线通关第 ${data.number("unlockStage")} 关后解锁")
            return@GengCard
        }
        if (view.team.none { it != null }) GengSmall("请先安排上阵伙伴")
        when (mode) {
            "endless" -> {
                end.field("affix")?.let { Text(it.value("name"), fontWeight = FontWeight.Bold); GengSmall(it.value("description")) }
                GengSmall("本周挑战奖励 ${data.number("rewardClaims")}/${data.number("rewardLimit")}")
            }
            "weeklyTrial" -> {
                data.field("restriction")?.let { Text(it.value("name"), fontWeight = FontWeight.Bold); GengSmall(it.value("description")) }
                if (!data.flag("eligible")) GengSmall(data.labels("reasons").joinToString("；").ifBlank { "当前阵容不符合本周限制" })
            }
            else -> GengSmall("今日剩余 ${data.number("attemptsLeft")}/${data.number("dailyLimit")} 次")
        }
    }
    if (!data.flag("unlocked")) return
    val run = data.field("active")
    if (mode == "ruins" && run != null) {
        GengCard("第 ${run.number("floor")} / ${run.number("maxFloors")} 层", "探索进行中") {
            GengMeter(run.number("floor"), run.number("maxFloors"), Modifier.fillMaxWidth())
            run.field("enemy")?.let { GengSmall(it.value("name")) }
            run.rows("perks").forEach { GengSmall("已获得 · ${it.value("name")} · ${it.value("description")}") }
            val picks = run.rows("choices")
            if (picks.isNotEmpty()) Text("选择一项增益", style = MaterialTheme.typography.titleMedium)
            picks.forEach { perk ->
                GengSmall(perk.value("description"))
                GengAction(perk.value("name"), { action("ruins_choose", buildJsonObject { put("id", perk.value("id")) }) }, enabled = enabled && !view.offlineAuto.flag("active") && perk.value("id").isNotBlank())
            }
            GengAction("挑战当前层", { action("ruins_challenge", buildJsonObject {}) }, enabled = can && run.flag("canFight") && picks.isEmpty())
            GengAction("结束探索", { abandon = true }, enabled = enabled && !view.offlineAuto.flag("active"), isPrimary = false)
        }
    } else {
        data.rows("difficulties").filter { it.number("id") in 1..3 }.forEach { row ->
            val id = row.number("id")
            GengCard(row.value("name"), if (mode == "endless") "当前 ${row.number("nextFloor")} 层 · 最高 ${row.number("best")} 层" else "") {
                row.field("enemy")?.let { GengSmall(it.value("name")) }
                GengSmall(row.field("reward").gengPoints())
                val type = when (mode) { "endless" -> "endless_challenge"; "weeklyTrial" -> "weekly_trial_challenge"; else -> "ruins_start" }
                val allowed = can && when (mode) {
                    "weeklyTrial" -> data.flag("eligible") && !row.flag("cleared")
                    "ruins" -> data.number("attemptsLeft") > 0
                    else -> true
                }
                GengAction(if (row.flag("cleared")) "已完成" else if (mode == "ruins") "开始探索" else "挑战",
                    { action(type, buildJsonObject { put("difficulty", id) }) }, enabled = allowed)
            }
        }
    }
    val battle = if (mode == "ruins") data.field("lastBattle") else data.field("last")
    if (battle != null) GengCard("最近挑战结算", if (battle.flag("won")) "挑战成功" else "挑战未通过") {
        GengSmall("${battle.value("enemyName")} · ${battle.number("rounds")} 回合")
        GengSmall(battle.value("message"))
        GengSmall("奖励 · ${battle.field("rewards").gengPoints()}")
        battle.labels("log").takeLast(8).forEach { line -> GengSmall(line) }
    }
    if (mode == "ruins" && run == null) data.field("last")?.let { last ->
        GengSmall("上次探索止于 ${last.number("cleared")} 层 · " + when (last.value("result")) {
            "win" -> "探索成功"; "abandon" -> "主动结束"; else -> "探索失败"
        })
    }
    if (abandon) GengDialog(onDismissRequest = { abandon = false }) {
        Text("结束遗迹探索？", style = MaterialTheme.typography.titleLarge)
        Text("本次探索次数已经消耗，未完成的层数不会结算奖励。")
        GengDialogButton("结束", true) { abandon = false; if (enabled && !view.offlineAuto.flag("active")) action("ruins_abandon", buildJsonObject {}) }
        GengDialogButton("继续探索", false) { abandon = false }
    }
}

@Composable internal fun GengRaidContribution(raid: GengRaid) {
    val cap = raid.personalCap ?: return
    val contributed = raid.personalContributed ?: 0
    GengSmall("个人有效贡献 $contributed / $cap · 剩余 ${raid.personalRemaining ?: 0}")
    GengMeter(contributed, cap.coerceAtLeast(1), Modifier.fillMaxWidth())
    raid.dayContributed?.let { GengSmall("今日贡献 $it · 参与人数 ${raid.activeCount ?: 0}") }
    if (!raid.mayChallenge()) GengSmall(if (raid.remainingHp == 0) "本周首领已击败" else "个人贡献已达上限，不消耗额外挑战次数")
}

@Composable internal fun GengTacticalGear(hero: GengHero, view: GengView, enabled: Boolean, action: GengAct) {
    val data = view.tacticalSets ?: return
    Text("装备战术套装", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    if (!data.flag("unlocked")) { GengSmall("通关主线第 100 关后解锁。"); return }
    val activeHero = hero.id !in view.dispatchedHeroes()
    if (!activeHero) GengSmall("远征中的伙伴无法重铸。")
    val catalog = data.rows("catalog")
    hero.tacticSet?.let { set -> GengSmall("当前激活 ${catalog.find { it.value("id") == set.value("id") }.value("name").ifBlank { set.value("id") }} · ${set.number("pieces")} 件套") }
    catalog.forEach { row ->
        GengSmall(row.value("name") + " · 2件：" + row.value("two"))
        GengSmall("4件：" + row.value("four"))
    }
    var selectedSlot by rememberSaveable(hero.id) { mutableStateOf("") }
    var selectedSet by rememberSaveable(hero.id) { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    val slots = hero.reforgeCosts.keys.filter { it in setOf("weapon", "helmet", "armor", "charm") }
    if (slots.isEmpty()) { GengSmall("普通装备 +5 后可以刻印。"); return }
    val slot = selectedSlot.takeIf { it in slots } ?: slots.first()
    GengChoices(slots.associateWith { (gengSlots[it] ?: it) + " · ${hero.gearTactics[it]?.let { id -> catalog.find { row -> row.value("id") == id }?.value("name") } ?: "未刻印"}" }, slot) {
        selectedSlot = it; selectedSet = ""
    }
    val valid = catalog.map { it.value("id") }.filter(String::isNotBlank) + "none"
    GengChoices(catalog.associate { it.value("id") to it.value("name") } + ("none" to "移除刻印"), selectedSet) { selectedSet = it }
    val existing = hero.gearTactics[slot]
    val canReforge = enabled && activeHero && selectedSet in valid &&
        if (selectedSet == "none") existing != null else selectedSet != existing && view.wallet.canPay(hero.reforgeCosts[slot])
    val cost = if (selectedSet == "none") "不消耗铜币" else hero.reforgeCosts[slot].gengPoints()
    if (selectedSet.isNotBlank()) GengSmall("重铸：$cost · 保留强化等级，不直接增加面板战力")
    GengAction("确认重铸", { confirm = true }, enabled = canReforge, isPrimary = false)
    if (confirm) GengDialog(onDismissRequest = { confirm = false }) {
        Text("确认套装刻印？", style = MaterialTheme.typography.titleLarge)
        Text("${gengSlots[slot]} · $cost，将改变技能战术效果，不改变强化等级。")
        GengDialogButton("确认", true) {
            confirm = false
            if (canReforge) action("gear_reforge", buildJsonObject { put("id", hero.id); put("slot", slot); put("set", selectedSet) })
        }
        GengDialogButton("取消", false) { confirm = false }
    }
}
