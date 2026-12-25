package top.deepcommunity.app.ui.farm

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.tween
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlyphButton
import top.deepcommunity.app.core.designsystem.component.GlyphOutlinedButton
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.QuietActivityDots
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.ui.toolbox.ToolboxPageScaffold

private val EmptyPawnLedger = parsePawnLedger("""{"schema":1,"entries":{}}""")
private val pawnModes = linkedMapOf(
    "shop" to "开店经营", "story" to "柜台主线", "guest" to "街坊寄卖",
    "stall" to "老鲲杂货摊", "night-story" to "夜值新章", "night-roam" to "偶遇来客", "weekly" to "本周同案",
)
private val shopPanes = linkedMapOf(
    "counter" to "柜台", "shelf" to "货架", "route" to "经营路线", "returning" to "回访簿",
    "sequel" to "续章", "market" to "街区", "network" to "港口经营", "career" to "事业", "books" to "账簿",
)
private fun obj(x: JsonElement?) = x as? JsonObject
private fun JsonObject.s(key: String) = (this[key] as? JsonPrimitive)?.takeUnless { it == JsonNull }?.contentOrNull.orEmpty()
private fun JsonObject.rows(key: String) = (this[key] as? JsonArray).orEmpty().mapNotNull(::obj)
private fun JsonObject.first(vararg keys: String) = keys.firstNotNullOfOrNull { s(it).takeIf(String::isNotBlank) }.orEmpty()
private fun JsonObject.block(key: String) = obj(this[key])
private fun nowWeek() = LocalDate.now(ZoneId.of("Asia/Shanghai"))
    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
private fun ledger(base: PawnLedger, key: String, value: String, seed: String? = null): PawnLedger =
    parsePawnLedger(buildJsonObject {
        put("schema", 1)
        put("entries", buildJsonObject {
            base.entries.forEach { (k, v) -> put(k, v) }
            if (seed != null) put("night-seed", seed)
            put(key, value)
        })
    }.toString())

@Composable
internal fun BorderPawnFarmEntry(onOpen: () -> Unit) {
    GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text("边境当铺", style = MaterialTheme.typography.titleMedium)
                Text("像素经营 · 进度支持账号同步", style = MaterialTheme.typography.bodySmall)
            }
            GlyphButton(onClick = onOpen) { Text("进入") }
        }
    }
}

@Composable
internal fun BorderPawnScreen(
    active: Boolean,
    onBack: () -> Unit,
    cloud: BorderPawnCloudViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val loggedIn by cloud.loggedIn.collectAsState()
    val generation by cloud.generation.collectAsState()
    val identity = remember(loggedIn, generation) { cloud.identity() }
    val scope = rememberCoroutineScope()
    var engine by remember { mutableStateOf<PawnNativeRules?>(null) }
    var startupAttempt by remember { mutableIntStateOf(0) }
    var startupError by remember { mutableStateOf<String?>(null) }
    var slot by remember(identity) { mutableIntStateOf(1) }
    var mode by remember(identity) { mutableStateOf("shop") }
    var pane by remember(identity) { mutableStateOf("counter") }
    var week by remember(identity) { mutableStateOf(nowWeek()) }
    var current by remember(identity, slot) { mutableStateOf<PawnLedger?>(null) }
    var initialComparisonDone by remember(identity, slot) { mutableStateOf(false) }
    var remote by remember(identity, slot) { mutableStateOf<PawnRemote?>(null) }
    var view by remember(identity, slot, mode, week) { mutableStateOf<JsonObject?>(null) }
    var notice by remember(identity, slot) { mutableStateOf("") }
    var busy by remember(identity, slot) { mutableStateOf(false) }
    var confirmation by remember(identity, slot, mode, week) { mutableStateOf<JsonObject?>(null) }
    var storagePanel by remember { mutableStateOf(false) }
    var choose by remember(identity, slot) { mutableStateOf("") }
    var handbook by remember { mutableStateOf(false) }
    var advisor by remember(identity, slot, mode) { mutableStateOf<JsonObject?>(null) }
    var reopened by remember(identity, slot) { mutableIntStateOf(0) }
    val saveKey = if (mode == "weekly") "weekly:$week" else mode
    val seed = remember(identity, slot) { UUID.randomUUID().toString() }

    fun explain(e: Exception) {
        notice = (e as? PawnSyncError)?.message ?: "这步未能完成。原有账簿没有被覆盖。"
    }
    fun chooseMode(next: String) {
        if (!busy && next != mode) { mode = next; pane = "counter"; if (next == "weekly") week = nowWeek() }
    }
    BackHandler(active && (storagePanel || handbook || confirmation != null || advisor != null)) {
        when { confirmation != null -> confirmation = null; advisor != null -> advisor = null; handbook -> handbook = false; else -> storagePanel = false }
    }

    LaunchedEffect(active, startupAttempt) {
        if (!active) return@LaunchedEffect
        startupError = null
        try {
            val connected = PawnNativeRules.connect(context)
            engine = connected
            try { kotlinx.coroutines.awaitCancellation() }
            finally { connected.close(); if (engine === connected) engine = null }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            // No script, response payload or account identifiers in diagnostics.
            Log.w("BorderPawn", "Native rules startup failed: " + e.javaClass.simpleName)
            startupError = (e as? PawnEngineUnavailable)?.message ?: "本机规则引擎暂不可用。可以重试，存档未改动。"
        }
    }
    LaunchedEffect(active, identity, slot) {
        if (!active || identity == null || initialComparisonDone) return@LaunchedEffect
        busy = true
        try {
            val local = cloud.readBackup(identity, slot, "device")
            // Open the verified account/slot backup while the cloud read runs. Keep
            // all writes disabled until the comparison is finished.
            val common = cloud.readBackup(identity, slot, "synced")
            if (cloud.identity() != identity) return@LaunchedEffect
            if (local != null) {
                current = local
                reopened++
                notice = "已打开本机账簿，正在核对云端…"
            }
            val server = try { cloud.get(identity, slot) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { explain(e); null }
            if (cloud.identity() != identity) return@LaunchedEffect
            remote = server
            val fromCloud = server?.ledger
            val phoneHasUnsentMoves = local?.hasProgress == true && local.entries != common?.entries
            val merged = if (fromCloud != null && !phoneHasUnsentMoves) fromCloud else local ?: fromCloud ?: EmptyPawnLedger
            if (fromCloud != null && merged.entries == fromCloud.entries) {
                if (local?.entries != fromCloud.entries) cloud.keepBackup(identity, slot, "device", fromCloud)
                cloud.keepBackup(identity, slot, "synced", fromCloud)
            }
            if (current?.entries != merged.entries) {
                view = null
                current = merged
                reopened++
            }
            if (phoneHasUnsentMoves && fromCloud?.hasProgress == true && merged.entries != fromCloud.entries) {
                notice = "本机和云端账簿不同，未合并或覆盖。可在存档中查看。"
                storagePanel = true
            } else if (server != null) notice = "已核对云端账簿。"
            initialComparisonDone = true
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { explain(e) }
        finally { busy = false }
    }
    LaunchedEffect(active, engine, identity, slot, mode, week, reopened) {
        val rules = engine ?: return@LaunchedEffect
        val local = current ?: return@LaunchedEffect
        if (!active || identity == null) return@LaunchedEffect
        try {
            val oldSeed = (local.entries["night-seed"] as? JsonPrimitive)?.contentOrNull ?: seed
            view = rules.open(mode, slot, (local.entries[saveKey] as? JsonPrimitive)?.contentOrNull, oldSeed,
                week.takeIf { mode == "weekly" }).block("view")
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            Log.w("BorderPawn", "Native slot open failed: " + e.javaClass.simpleName)
            startupError = (e as? PawnEngineUnavailable)?.message ?: "这份账簿暂时打不开。可以重试，存档未改动。"
        }
    }

    fun perform(action: JsonObject) {
        val rules = engine ?: return
        val who = identity ?: return
        val base = current ?: return
        if (busy || view == null || cloud.identity() != who) return
        busy = true
        scope.launch {
            try {
                val out = rules.propose(action)
                val candidate = out.s("save")
                if (candidate.isNotEmpty()) {
                    val packed = ledger(base, saveKey, candidate,
                        seed.takeIf { mode == "night-roam" && "night-seed" !in base.entries })
                    // The previous state remains active unless this accepted action is durably saved.
                    cloud.keepBackup(who, slot, "device", packed)
                    rules.commit()
                    current = packed
                    view = out.block("view")
                    if (mode == "shop" && action.s("type") == "close_day") pane = "books"
                    if (mode == "shop" && action.s("type") == "next_day") pane = "counter"

                    val known = remote
                    // Auto-sync only when the last known cloud copy matches our pre-action baseline.
                    // A changed revision, offline slot or unresolved divergence never overwrites cloud.
                    if (known != null && (known.ledger?.entries ?: EmptyPawnLedger.entries) == base.entries) {
                        try {
                            remote = cloud.put(who, slot, known.revision, packed)
                            cloud.keepBackup(who, slot, "synced", packed)
                        }
                        catch (e: CancellationException) { throw e }
                        catch (e: Exception) {
                            // Local move was committed durably. Lost cloud response is
                            // not evidence of rejection: drop stale CAS baseline and read next.
                            remote = null
                            notice = "本机已记账，云端保存结果待核对。请重新读取云端，暂不会自动覆盖。"
                            storagePanel = true
                            return@launch
                        }
                    }
                }
                notice = out.s("message")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { explain(e) }
            finally { busy = false }
        }
    }

    fun sync(direction: String) {
        val who = identity ?: return
        if (busy) return
        busy = true
        scope.launch {
            try {
                val local = current ?: EmptyPawnLedger
                val previous = remote
                val r = cloud.get(who, slot)
                remote = r
                initialComparisonDone = true
                if (direction != "compare" && previous?.revision != r.revision) {
                    notice = "云端进度刚刚更新。请先查看新版本，再确认要保留哪份。"
                    return@launch
                }
                val server = r.ledger ?: EmptyPawnLedger
                when (direction) {
                    "cloud" -> {
                        if (local.hasProgress) cloud.keepBackup(who, slot, "local", local)
                        cloud.keepBackup(who, slot, "device", server)
                        cloud.keepBackup(who, slot, "synced", server)
                        view = null
                        current = server
                        reopened++
                        notice = "已打开云存档。原有本机账簿仍留有备份。"
                    }
                    "device" -> {
                        check(local.hasProgress)
                        if (server.hasProgress) cloud.keepBackup(who, slot, "cloud", server)
                        remote = cloud.put(who, slot, r.revision, local)
                        cloud.keepBackup(who, slot, "synced", local)
                        notice = "已将本机进度同步到云端。"
                    }
                    else -> {
                        if (current == null) {
                            cloud.keepBackup(who, slot, "device", server)
                            cloud.keepBackup(who, slot, "synced", server)
                            view = null
                            current = server
                            reopened++
                            notice = "已打开并核对云端账簿。"
                        } else if (local.entries == server.entries) {
                            cloud.keepBackup(who, slot, "synced", local)
                            notice = "本机与云端账簿一致，已完成核对。"
                        } else notice = "已更新云端状态。请核对两份进度后再选择。"
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (direction == "device") {
                    remote = null
                    notice = "云端保存结果待核对，本机进度仍保留。请重新读取云端再决定。"
                } else explain(e)
            }
            finally { choose = ""; busy = false }
        }
    }

    ToolboxPageScaffold(
        title = "边境当铺",
        subtitle = "港务第七街",
        onBackClick = onBack,

    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PawnMenuButton("玩法手册", false, true, Modifier.weight(1f)) { handbook = true }
            PawnMenuButton("云存档", false, identity != null && !busy, Modifier.weight(1f)) { storagePanel = true }
        }
        if (identity == null) {
            Text("请登录后再打开你的当铺。", Modifier.padding(20.dp))
        } else if (startupError != null) {
            Text(startupError.orEmpty(), Modifier.padding(20.dp))
            GlyphButton(onClick = { startupAttempt++ }, modifier = Modifier.padding(horizontal = 20.dp)) { Text("重新打开") }
        } else {
            PawnTabs(pawnModes, mode, busy, ::chooseMode)
            if (mode == "shop") PawnTabs(shopPanes, pane, busy || view == null) { pane = it }
            val data = view
            // Keep the toolbar and status location fixed while a new ledger is being projected.
            if (data == null) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (notice.isEmpty()) QuietActivityDots(true)
                    Text(if (notice.isEmpty()) "正在打开账簿…" else "当前账簿未打开。可在存档中重试。", Modifier.weight(1f))
                }
            } else key(mode, pane, slot, week) {
                PawnView(data, mode, pane, busy, week, notice, { week = it }, { advisor = it }) { action -> confirmation = action }
            }
        }
    }
    val pending = confirmation
    if (pending != null) PawnActionDialog(pending, { confirmation = null }) {
        confirmation = null; perform(it)
    }

    if (storagePanel && identity != null) {
        val who = identity
        GlassAlertDialog(
            emphasis = ModalGlassEmphasis.Reading,
            onDismissRequest = { if (!busy) { choose = ""; storagePanel = false } },
            title = { Text(if (choose.isBlank()) "当铺云存档" else if (choose == "cloud") "使用云端账簿？" else "用本机账簿更新云端？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (choose.isBlank()) {
                        PawnTabs(mapOf("1" to "档位一", "2" to "档位二", "3" to "档位三"), slot.toString(), busy) { slot = it.toInt() }
                        Text("本机：${current?.report ?: "尚未读取"}")
                        Text("云端：${remote?.ledger?.report ?: if (remote != null) "暂无存档" else "未读取"}")
                        if (notice.isNotBlank()) Text(notice)
                        GlyphOutlinedButton(onClick = { sync("compare") }, enabled = !busy) { Text("重新核对云端") }
                        GlyphOutlinedButton(onClick = { choose = "cloud" }, enabled = !busy && remote?.ledger?.hasProgress == true) { Text("使用云端账簿") }
                        GlyphOutlinedButton(onClick = { choose = "device" }, enabled = !busy && current?.hasProgress == true) { Text("同步本机账簿") }
                        GlyphOutlinedButton(onClick = {
                            busy = true
                            scope.launch {
                                try {
                                    if (current?.hasProgress == true) return@launch
                                    val old = readLegacyPawnSlot(context, who, slot)
                                    if (old != null && old.hasProgress && cloud.identity() == who) {
                                        cloud.keepBackup(who, slot, "device", old)
                                        view = null
                                        current = old
                                        reopened++
                                        notice = "已恢复到本机，未上传或覆盖云存档。"
                                    } else notice = "此档位没找到旧版进度。"
                                } catch (e: CancellationException) { throw e }
                                catch (e: Exception) { explain(e) }
                                finally { busy = false }
                            }
                        }, enabled = !busy && current?.hasProgress != true) { Text("读取旧版进度（只恢复本机）") }
                    } else Text("只有你确认后才会切换。被替换的账簿会先留一份本机备份；云端更新会核对版本。")
                }
            },
            confirmButton = {
                GlyphButton(onClick = { if (choose.isNotBlank()) sync(choose) else storagePanel = false }, enabled = !busy) {
                    Text(if (choose.isNotBlank()) "确认" else "关闭")
                }
            },
            dismissButton = { if (choose.isNotBlank()) GlyphOutlinedButton(onClick = { choose = "" }, enabled = !busy) { Text("取消") } },
        )
    }
    val adviceCase = advisor
    if (adviceCase != null && identity != null)
        PawnNativeAdvisor(adviceCase, slot, identity, cloud) { advisor = null }
    if (handbook) PawnHandbook { handbook = false }
}

@Composable
private fun PawnTabs(tabs: Map<String, String>, selected: String, busy: Boolean, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        tabs.forEach { (id, label) ->
            PawnMenuButton(label, selected == id, !busy) { onSelect(id) }
        }
    }
}

/** Game travel tabs retain their original routes and busy guards; no navigation side effects. */
@Composable
private fun PawnMenuButton(label: String, selected: Boolean, enabled: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val motion = rememberThemeMotionAllowed()
    val tone by animateColorAsState(
        targetValue = if (selected) colors.primaryContainer else colors.surfaceVariant,
        animationSpec = tween(if (motion) 150 else 0),
        label = "pawn-menu-tone",
    )
    val shape = RoundedCornerShape(8.dp)
    Box(modifier.heightIn(min = 48.dp).clip(shape).background(tone)
        .border(1.dp, if (selected) colors.primary else colors.outlineVariant, shape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 13.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.labelLarge,
            color = (if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant)
                .copy(alpha = if (enabled) 1f else 0.6f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

// UI-only projections. Actual transactions and valid placements remain checked by PawnNativeRules.
internal fun pawnQuoteStep(current: Int?, range: IntRange, delta: Int): Int? =
    if (range.isEmpty()) null else ((current ?: range.first).toLong() + delta.toLong())
        .coerceIn(range.first.toLong(), range.last.toLong()).toInt()

internal fun pawnShelfOccupies(originX: Int, originY: Int, width: Int, height: Int,
    rotated: Boolean, x: Int, y: Int): Boolean {
    val w = if (rotated) height else width
    val h = if (rotated) width else height
    return w > 0 && h > 0 && x.toLong() >= originX && x.toLong() < originX.toLong() + w &&
        y.toLong() >= originY && y.toLong() < originY.toLong() + h
}

@Composable
private fun PawnActionDialog(option: JsonObject, onClose: () -> Unit, execute: (JsonObject) -> Unit) {
    val type = option.s("type")
    val field = option.s("input").ifBlank { when (type) { "display" -> "price"; "sell" -> "ask"; "pay_arrears" -> "amount"; else -> "" } }
    var input by remember(option) { mutableStateOf(option.s(field)) }
    val n = input.toIntOrNull()
    val range = (option.s("min").toIntOrNull() ?: 1)..(option.s("max").toIntOrNull() ?: 15000)
    GlassAlertDialog(
        emphasis = ModalGlassEmphasis.Reading,
        onDismissRequest = onClose,
        title = { Text(option.s("label").ifBlank { "确认这笔业务" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf(option.s("cost").takeIf(String::isNotEmpty)?.let { "支付 $it 银" },
                    option.s("proceeds").takeIf(String::isNotEmpty)?.let { "收入 $it 银" },
                    option.s("costParts").takeIf(String::isNotEmpty)?.let { "耗用 $it 修理件" },
                    option.s("detail").takeIf(String::isNotEmpty)).filterNotNull().forEach { Text(it) }
                if (field.isNotBlank()) {
                    OutlinedTextField(
                        value = input, onValueChange = { input = it.filter(Char::isDigit).take(8) }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("金额 · ${range.first}–${range.last}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    // Convenience controls only change the editable value, never submit a transaction.
                    if (!range.isEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PawnMenuButton("−10", false, true, Modifier.weight(1f)) {
                            input = pawnQuoteStep(n, range, -10)?.toString() ?: input
                        }
                        PawnMenuButton("+10", false, true, Modifier.weight(1f)) {
                            input = pawnQuoteStep(n, range, 10)?.toString() ?: input
                        }
                    }
                }
            }
        },
        confirmButton = {
            GlyphButton(enabled = field.isBlank() || n != null && n in range, onClick = {
                execute(buildJsonObject {
                    val fields = setOf("type", "id", "price", "ask", "amount", "sceneId", "caseId", "quoteRev",
                        "clueId", "customerId", "choiceId", "qty", "quantity", "stockId", "branchId", "stopId",
                        "lotId", "itemId", "recipeId", "x", "y", "rotation", "rotate", "role", "kind",
                        "week", "asked", "barter", "provenance", "enabled", "name", "code", "from", "to",
                        "targetId", "lotIds", "rotated", "slot", "contractId", "routeId", "method", "position", "clientId", "amount", "turn")
                    option.forEach { (k, v) ->
                        if (k != field && k in fields && v != JsonNull
                            && !(k == "price" && type == "buy")) put(k, v)
                    }
                    if (field.isNotBlank() && n != null) put(field, n)
                })
            }) { Text("确认") }
        },
        dismissButton = { GlyphOutlinedButton(onClick = onClose) { Text("取消") } },
    )
}

private val blockLabels = mapOf(
    "offers" to "供货单", "customers" to "今日买家", "stock" to "现有货品", "detained" to "暂扣账",
    "jobs" to "委托单", "events" to "今日事件", "unlocks" to "店铺扩建", "signs" to "今日店招",
    "demandRows" to "街区行情", "shelf" to "货架布局", "audit" to "港务核查", "pressure" to "港区变局",
    "result" to "柜台回执", "followups" to "上班回访", "route" to "经营路线", "returning" to "回访簿",
    "sequel" to "港口续章", "network" to "港口经营", "career" to "事业经营", "ledger" to "近期流水",
    "receipt" to "同案回执", "receipts" to "近期结算", "archive" to "暂存与记录", "history" to "交易记录",
    "scene" to "眼前这件货", "inventory" to "封存货单", "shared" to "同货不同解",
    "stops" to "地图 · 港区站点", "branches" to "分店经营", "recipes" to "工坊整备", "choices" to "可选操作",
    "clues" to "已查证词", "licenses" to "行业凭照", "contracts" to "经营契据", "queue" to "待完成",
    "notes" to "账房记注", "finished" to "已完成", "listed" to "在架货品", "workshop" to "工位",
)
private fun rowsFor(data: JsonObject, mode: String, pane: String): List<Pair<String, JsonObject>> {
    val keys = if (mode != "shop") listOf("scene", "offers", "shared", "result", "inventory", "archive", "history")
    else when (pane) {
        "counter" -> listOf("result", "followups", "offers", "customers", "audit", "pressure")
        "shelf" -> listOf("stock", "detained", "workshop")
        "route", "returning", "sequel", "network", "career" -> listOf(pane)
        "market" -> listOf("demandRows", "jobs", "events", "unlocks", "signs")
        else -> listOf("result", "receipts", "ledger")
    }
    return keys.flatMap { name ->
        val group = data.block(name)?.let(::listOf) ?: data.rows(name)
        val limited = if (name in setOf("archive", "history", "receipts", "ledger")) group.takeLast(30).asReversed() else group
        limited.map { name to it }
    }
}

@Composable
private fun PawnView(
    data: JsonObject,
    mode: String,
    pane: String,
    busy: Boolean,
    week: String,
    notice: String,
    onWeek: (String) -> Unit,
    onAdvisor: (JsonObject) -> Unit,
    select: (JsonObject) -> Unit,
) {
    val disabled = busy || data.s("warning").isNotBlank() || (data["errors"] as? JsonArray)?.isNotEmpty() == true
    val rows = remember(data, mode, pane) { rowsFor(data, mode, pane) }
    val screenTitle = data.first("title").ifBlank { data.block("chapter")?.s("title").orEmpty().ifBlank { pawnModes[mode].orEmpty() } }
    LazyColumn(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("heading") {
            PawnGameHud(data, mode, pane, screenTitle, busy, notice, onAdvisor)
        }
        if (mode == "weekly") item("weeks") {
            PawnTabs(data.rows("weeks").associate { it.first("key", "weekKey") to it.first("key", "weekKey") }, week, busy, onWeek)
        }
        if (mode == "shop" && pane == "shelf" && data.block("shelf") != null) item("shelf") {
            PawnShelf(data.block("shelf")!!, data.rows("stock"), disabled, select)
        }
        // Present the actual item before the next decision, not a list of buttons before the scene.
        val focus = if (mode != "shop") data.block("scene") else null
        if (focus != null) item("focus-scene") {
            PawnTile {
                Text("鉴定台", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                PawnDetail(focus, disabled, select, mode = mode, featured = true)
            }
        }
        if (mode != "shop" || pane == "counter" || pane == "books")
            item("actions") {
                val options = data.rows("options")
                if (options.isNotEmpty()) PawnTile {
                    Text("柜台操作", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    PawnOptions(options, disabled, select)
                }
            }

        items(if (focus != null) rows.filterNot { it.first == "scene" } else rows) { (name, group) ->
            PawnTile {
                val tag = blockLabels[name]
                if (tag != null) Text(tag, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                PawnDetail(group, disabled, select, mode = mode)
            }
        }
        if (data.s("receipt").isNotBlank()) item("receipt") {
            val context = LocalContext.current
            PawnTile {
                Text(data.s("receipt"))
                GlyphOutlinedButton(onClick = {
                    val c = context.getSystemService(android.content.ClipboardManager::class.java)
                    c?.setPrimaryClip(android.content.ClipData.newPlainText("同案回执", data.s("receipt")))
                }) { Text("复制回执") }
            }
        }
        if (rows.isEmpty() && pane !in setOf("shelf", "counter")) item("empty") {
            Text("这一页暂未有可办理的记录。", Modifier.padding(8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PawnGameHud(data: JsonObject, mode: String, pane: String, title: String,
    busy: Boolean, notice: String, onAdvisor: (JsonObject) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scene = when {
        mode == "shop" && pane == "network" -> "outer-harbor.webp"
        mode == "shop" && pane == "career" -> "career-harbor.webp"
        mode == "shop" && pane == "counter" -> "shop-room.webp"
        mode in setOf("story", "guest") -> "shop.webp"
        mode != "shop" -> "shop-room.webp"
        else -> null
    }
    val frame = RoundedCornerShape(12.dp)
    val phase = when (data.s("phase")) {
        "intake" -> "待鉴定"
        "held" -> "货已收下"
        "result" -> "交易回执"
        "open" -> "营业中"
        "closed" -> "已打烊"
        else -> pawnModes[mode].orEmpty()
    }
    Column(Modifier.fillMaxWidth().clip(frame).background(colors.surface)
        .border(1.dp, colors.outlineVariant, frame)) {
        if (scene != null) Box(Modifier.fillMaxWidth()) {
            PawnArtwork(scene, null, title, wide = true, immersive = true)
            // Opaque title/phase labels stay legible over the original pixel-art scene.
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE151517))))
                .padding(start = 13.dp, end = 13.dp, top = 24.dp, bottom = 9.dp)) {
                Text(phase, color = Color(0xFFFFD593), style = MaterialTheme.typography.labelMedium)
                Text(title, color = Color.White, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        } else Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(phase, color = colors.primary, style = MaterialTheme.typography.labelMedium)
            Text(shopPanes[pane] ?: title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        }
        val stats = listOfNotNull(
            data.s("day").takeIf(String::isNotBlank)?.let { "班次" to it },
            data.s("cash").takeIf(String::isNotBlank)?.let { "营运银" to it },
            data.s("parts").takeIf(String::isNotBlank)?.let { "修理件" to it },
            data.s("stockLimit").takeIf(String::isNotBlank)?.let { "库位" to "${data.s("mainStockCount")} / $it" },
            data.s("remainingInspections").takeIf(String::isNotBlank)?.let { "鉴定" to it },
            data.s("remainingBargains").takeIf(String::isNotBlank)?.let { "议价" to it },
        )
        stats.chunked(3).forEach { line ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                line.forEach { (label, value) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(6.dp))
                        .background(colors.surfaceVariant).padding(8.dp)) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace, color = colors.primary, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            val status = if (busy) "正在记录账簿…" else notice.ifBlank { "账簿已打开" }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                if (busy) QuietActivityDots(true)
                Text(status, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant, minLines = 2)
            }
            val brief = data.s("brief").ifBlank { data.block("chapter")?.s("brief").orEmpty() }
            if (brief.isNotBlank()) Text(brief, style = MaterialTheme.typography.bodyMedium)
            if (data.s("warning").isNotBlank()) Text(data.s("warning"), color = colors.error)
            data.block("advisor")?.let { info ->
                PawnMenuButton("柜台助手", false, !busy) { onAdvisor(info) }
            }
        }
    }
}

@Composable
private fun PawnTile(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp), content = content)
}
private val baseArt = mapOf("watch" to 0, "radio" to 1, "beacon" to 2, "logbook" to 3, "lens" to 4, "battery" to 5,
    "key" to 6, "tin" to 7, "map" to 8, "token" to 9, "musicbox" to 10, "compass" to 11,
    "lamp" to 2, "relay" to 5, "ticket" to 3, "glass" to 4, "sensor" to 11, "badge" to 9)
private val stallArt = listOf("overalls-ball", "fizz-frog", "low-volume-mokugyo", "monday-stamp", "sunny-thermometer",
    "nap-blind", "desk-fern", "one-second-pager", "last-seat-hook", "reverse-timer", "empty-refill", "slow-chime")
private val bespoke = mapOf("stock-fizz-frog" to 1, "stock-muted-block" to 2, "stock-short-meeting" to 9,
    "stock-empty-refill" to 10, "stock-slow-bell" to 11, "stock-paper-fern" to 6)

private val pawnArtworkCache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
}

@Composable
private fun PawnArtwork(file: String, cell: Int?, title: String, wide: Boolean = false, immersive: Boolean = false, featured: Boolean = false) {
    val context = LocalContext.current
    val texture by produceState<Pair<Pair<String, Int?>, Bitmap>?>(null, file, cell) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val tileKey = "$file#${cell ?: "whole"}"
                pawnArtworkCache.get(tileKey)?.let { return@runCatching (file to cell) to it }
                val bitmap = pawnArtworkCache.get(file)
                    ?: context.assets.open("border-pawn/assets/" + file).use { BitmapFactory.decodeStream(it) }
                        ?.also { pawnArtworkCache.put(file, it) }
                    ?: return@runCatching null
                val tile = if (cell == null) bitmap else {
                    val w = bitmap.width / 4
                    val h = bitmap.height / 3
                    if (cell !in 0..11 || w <= 0 || h <= 0) return@runCatching null
                    Bitmap.createBitmap(bitmap, w * (cell % 4), h * (cell / 4), w, h)
                }
                if (cell != null) pawnArtworkCache.put(tileKey, tile)
                (file to cell) to tile
            }.getOrNull()
        }
    }
    val bitmap = texture?.takeIf { it.first == (file to cell) }?.second
    // Keep the same artwork rectangle even before decoding or if an asset is missing.
    Box((if (wide) Modifier.fillMaxWidth().heightIn(min = 126.dp, max = if (immersive) 176.dp else 212.dp).aspectRatio(2.3f)
        else Modifier.size(if (featured) 108.dp else 76.dp)).clip(if (immersive) RoundedCornerShape(0.dp) else DeepCorners.Card)
        .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            val image = remember(bitmap) { bitmap.asImageBitmap() }
            Image(image, title, modifier = Modifier.matchParentSize(), contentScale = if (wide) ContentScale.Crop else ContentScale.Fit)
        } else Text(title.take(12), Modifier.padding(6.dp), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PawnDetail(group: JsonObject, busy: Boolean, select: (JsonObject) -> Unit, mode: String, depth: Int = 0, featured: Boolean = false) {
    val item = group.block("item")
    val title = group.first("name", "title", "label").ifBlank { item?.s("name").orEmpty() }
    val artId = group.first("itemId", "id")
    val art = baseArt[group.s("art").ifBlank { item?.s("art").orEmpty() }]
    val stallIndex = stallArt.indexOf(artId)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        when {
            artId in setOf("overalls-ball", "stock-overalls-ball") -> PawnArtwork("basketball-toy.webp", null, title, featured = featured)
            artId in bespoke -> PawnArtwork("guest-props.webp", bespoke[artId], title, featured = featured)
            mode == "stall" && stallIndex >= 0 -> PawnArtwork("stall-props.webp", stallIndex, title, featured = featured)
            art != null -> PawnArtwork("artifacts.webp", art, title, featured = featured)
        }
        if (title.isNotBlank()) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (featured) Text(group.first("seller", "supplier").ifBlank { "柜台货物" },
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(title, style = if (featured) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
        }
    }
    val body = group.first("brief", "description", "opening", "story", "message", "ending", "detail", "line", "note", "reason", "text")
    if (body.isNotBlank()) Text(body, style = MaterialTheme.typography.bodyMedium)
    val stats = listOfNotNull(
        group.first("seller", "supplier").takeIf(String::isNotBlank),
        group.first("provenanceLabel", "condition").takeIf(String::isNotBlank),
        group.first("price", "ask").takeIf(String::isNotBlank)?.let { "标价 $it 银" },
        group.s("estimate").takeIf { it.toIntOrNull() != null }?.let { "估值 $it 银" },
        group.s("percent").takeIf(String::isNotBlank)?.let { "行情 $it%" },
    ).joinToString("　·　")
    if (stats.isNotBlank()) Text(stats, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    PawnOptions(group.rows("options"), busy, select)
    if (depth >= 5) return
    if (group.s("type").isNotBlank() && group.s("label").isNotBlank()) PawnOptions(listOf(group), busy, select)
    for ((key, child) in group) {
        if (key in setOf("options","item","quotes","art","state","history","factionNames")) continue
        val children = (child as? JsonObject)?.let(::listOf) ?: ((child as? JsonArray)?.mapNotNull(::obj).orEmpty())
        if (children.isEmpty()) continue
        if (blockLabels.containsKey(key)) Text(blockLabels.getValue(key), style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
        children.take(40).forEach { node -> PawnDetail(node, busy, select, mode, depth + 1) }
    }
}

@Composable
private fun PawnOptions(options: List<JsonObject>, busy: Boolean, select: (JsonObject) -> Unit) {
    if (options.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.filter { it.s("type").isNotBlank() && it.s("label").isNotBlank() }.forEach { action ->
            val disabled = busy || action.s("disabled") == "true"
            val text = action.s("label")
            val note = action.first("reason", "detail")
            val colors = MaterialTheme.colorScheme
            val type = action.s("type")
            val inspection = type in setOf("inspect", "inspect_offer", "stock_inspect")
            val impact = action.s("cost").takeIf(String::isNotBlank)?.let { "−$it 银" }
                ?: action.s("proceeds").takeIf(String::isNotBlank)?.let { "+$it 银" }
                ?: if (inspection) "鉴定" else if (action.s("input").isNotBlank()) "议价" else ""
            val shape = RoundedCornerShape(8.dp)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
                .background(if (inspection || disabled) colors.surfaceVariant else colors.primaryContainer)
                .border(1.dp, if (disabled || inspection) colors.outlineVariant else colors.primary.copy(alpha = 0.45f), shape)
                .clickable(enabled = !disabled, role = Role.Button) { select(action) }
                .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                        color = if (disabled || inspection) colors.onSurfaceVariant else colors.onPrimaryContainer)
                    if (note.isNotBlank()) Text(note, style = MaterialTheme.typography.bodySmall,
                        color = if (disabled || inspection) colors.onSurfaceVariant else colors.onPrimaryContainer)
                }
                if (impact.isNotBlank()) Text(impact, style = MaterialTheme.typography.labelMedium,
                    color = if (disabled) colors.onSurfaceVariant else colors.primary)
            }
        }
    }
}

@Composable
private fun PawnShelf(board: JsonObject, stock: List<JsonObject>, busy: Boolean, select: (JsonObject) -> Unit) {
    val offered = board.rows("items")
    var selected by remember { mutableStateOf<String?>(null) }
    var rotated by remember { mutableStateOf(false) }
    val live = offered.firstOrNull { it.s("lotId") == selected }
    val width = (board.s("width").toIntOrNull() ?: 5).coerceIn(1, 6)
    val height = (board.s("height").toIntOrNull() ?: 3).coerceIn(1, 3)
    val places = board.block("placements").orEmpty()
    PawnTile {
        Text("展示架", style = MaterialTheme.typography.titleMedium)
        Text("选中一件货，再轻点架位。大件占多格，可转向。")
        PawnTabs(offered.associate { it.s("lotId") to (stock.firstOrNull { row -> row.s("id") == it.s("lotId") }?.s("name") ?: "货品") },
            selected.orEmpty(), busy) { selected = it; rotated = false }
        GlyphOutlinedButton(enabled = live != null && !busy, onClick = { rotated = !rotated }) { Text(if (rotated) "已旋转" else "旋转摆放") }
        for (y in 0 until height) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (x in 0 until width) {
                    // Occupied tiles use the engine-projected footprint, including rotation.
                    val placed = places.entries.firstOrNull { (lot, value) ->
                        val p = obj(value) ?: return@firstOrNull false
                        val item = offered.firstOrNull { it.s("lotId") == lot } ?: return@firstOrNull false
                        val px = p.s("x").toIntOrNull() ?: return@firstOrNull false
                        val py = p.s("y").toIntOrNull() ?: return@firstOrNull false
                        val pw = (item.s("width").toIntOrNull() ?: 1).coerceIn(1, 6)
                        val ph = (item.s("height").toIntOrNull() ?: 1).coerceIn(1, 3)
                        val turn = p.s("rotated") == "true"
                        pawnShelfOccupies(px, py, pw, ph, turn, x, y)
                    }
                    val colors = MaterialTheme.colorScheme
                    val highlighted = placed != null && placed.key == selected
                    val name = placed?.let { lot -> stock.firstOrNull { it.s("id") == lot.key }?.s("name") }.orEmpty()
                    val title = if (placed == null) "+" else name.take(3).ifBlank { "货品" }
                    val shape = RoundedCornerShape(6.dp)
                    Box(Modifier.weight(1f).heightIn(min = 48.dp)
                        .clip(shape)
                        .background(if (highlighted) colors.primaryContainer else if (placed != null) colors.secondaryContainer else colors.surfaceVariant)
                        .border(1.dp, if (highlighted) colors.primary else colors.outlineVariant, shape)
                        .clickable(enabled = live != null && !busy, role = Role.Button) {
                            select(buildJsonObject {
                                put("type","shelf_place");put("label","摆到第 ${y+1} 行第 ${x+1} 格")
                                put("lotId", selected);put("x",x);put("y",y);put("rotated",rotated)
                            })
                        }.padding(4.dp), contentAlignment = Alignment.Center) {
                        Text(title, style = MaterialTheme.typography.labelSmall, maxLines = 2,
                            overflow = TextOverflow.Ellipsis, color = when {
                                highlighted -> colors.onPrimaryContainer
                                placed != null -> colors.onSecondaryContainer
                                else -> colors.onSurfaceVariant
                            })
                    }
                }
            }
        }
        PawnOptions(listOfNotNull(
            buildJsonObject { put("type","shelf_sort");put("label","整理展示架");put("disabled",board.s("canSort")!="true") },
            buildJsonObject { put("type","shelf_batch_undo");put("label","撤销上次批量调整");put("disabled",board.s("canUndoBatch")!="true") },
        ), busy, select)
    }
}

@Composable
private fun PawnHandbook(onClose: () -> Unit) {
    val pages = listOf(
        "开铺" to "同一本账号账簿分三个档位。营运银只在当铺内部结算，和菜园金币互不扣减。离开页面不等于结账。",
        "验货与议价" to "先检查编号、工单和来路，再决定买入。买家会按状况、行情及证据开价；只盯高价可能招来复核。",
        "货架与夜班" to "展示价、库位和摆放都会跨班保留。关门前核对租金、欠款和暂扣货，再开下一班。修理与工坊不一定让所有买家的出价上升。",
        "委托与长线" to "街区提供委托、店招和扩店路线。回访、港区经营及事业页会随班次陆续开放，先前留下的物件可能再次被认领。",
        "夜值、街坊与周案" to "街坊寄卖、老鲲摊和夜值用不同账本。周案人人起始银相同，旧周案可补玩；回执只会复制，不会自动发到社区。",
        "云存档" to "先核对本机与云端的档位，再决定使用哪本账。发现两个设备各有进度时不自动覆盖。旧版应用进度可在空白档位手动找回。",
    )
    var page by remember { mutableIntStateOf(0) }
    val motion = rememberThemeMotionAllowed()
    GlassAlertDialog(
        emphasis = ModalGlassEmphasis.Reading,
        onDismissRequest = onClose,
        title = { Text("当铺手册　${page+1} / ${pages.size}") },
        text = {
            AnimatedContent(page, transitionSpec = {
                fadeIn(androidx.compose.animation.core.tween(if (motion) 170 else 0)) togetherWith
                    fadeOut(androidx.compose.animation.core.tween(if (motion) 120 else 0))
            }, label = "pawn-book") { i ->
                Column(Modifier.heightIn(min = 155.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(pages[i].first, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(pages[i].second, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        dismissButton = { GlyphOutlinedButton(onClick = { page-- }, enabled = page > 0) { Text("上一页") } },
        confirmButton = {
            GlyphButton(onClick = { if (page < pages.lastIndex) page++ else onClose() }) {
                Text(if (page == pages.lastIndex) "合上手册" else "下一页")
            }
        },
    )
}
