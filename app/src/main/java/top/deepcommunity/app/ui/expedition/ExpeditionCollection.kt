package top.deepcommunity.app.ui.expedition

import top.deepcommunity.app.core.designsystem.component.GlyphIconButton as IconButton

import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.*
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.GlyphOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.LiquidDialog
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import androidx.compose.ui.graphics.Brush

internal val expeditionFamilies = linkedMapOf(
    "crop" to "作物", "fish" to "鱼获", "meal" to "料理", "tool" to "农具",
    "person" to "人物", "special" to "特殊"
)
private val expeditionEffects = mapOf("growth" to "生长", "tide" to "水势", "pantry" to "补给", "guard" to "防护", "energy" to "行动力")
private val expeditionArtId = Regex("[a-z0-9_]{1,64}")

internal fun expeditionRarityName(rarity: String?) = when (rarity) {
    "collector" -> "至尊"; "rare" -> "稀有"; else -> "普通"
}

@Composable
internal fun expeditionRarityColor(rarity: String?): Color = when (rarity) {
    "collector" -> MaterialTheme.colorScheme.tertiary
    "rare" -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

internal fun expeditionEffectsLabel(effects: Map<String, Int>): String = effects.entries.mapNotNull { (k, v) ->
    if (v == 0) null else expeditionEffects[k]?.let { "$it ${if (v > 0) "+" else ""}$v" }
}.joinToString(" · ")

@Composable
internal fun ExpeditionCardFace(
    card: ExpeditionCard,
    isText: Boolean,
    modifier: Modifier = Modifier,
    label: String? = null,
    showEffects: Boolean = true, grade: String? = null, bonus: Int? = null, celebrate: Boolean = false
) {
    val rarity = expeditionRarityColor(card.rarity)
    val shape = RoundedCornerShape(15.dp)
    val collector = card.rarity == "collector"
    val animate = rememberThemeMotionAllowed() && !isText && celebrate
    val rim = if (!isText && collector) BorderStroke(
        2.dp, Brush.linearGradient(listOf(Color(0xFFFFDF88), Color(0xFFCD86C7), Color(0xFF74D7DF), Color(0xFFFAAD78)))
    ) else BorderStroke(1.dp, rarity.copy(alpha = if (collector) .75f else .28f))
    Surface(
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = rim
    ) {
        Column {
            if (!isText && expeditionArtId.matches(card.id)) {
                Box {
                    ExpeditionPicture(
                        "expedition/cards/${card.id}.webp", null,
                        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    )
                    if (collector) ExpeditionCollectorVeil(
                        Modifier.matchParentSize().clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    )
                    grade.expeditionGrade()?.let {
                        ExpeditionGradeBadge(it, false, collector, animate, Modifier.align(Alignment.TopEnd).padding(5.dp))
                    }
                }
            }
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(card.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "${expeditionRarityName(card.rarity)} · ${expeditionFamilies[card.family] ?: card.family} · ${card.cost} 行动力",
                    style = MaterialTheme.typography.labelSmall, color = rarity
                )
                if (isText) grade.expeditionGrade()?.let { ExpeditionGradeBadge(it, true, collector) }
                if (bonus != null && bonus > 0) Text("攻防与治疗 +$bonus%", style = MaterialTheme.typography.labelSmall)
                card.deckValue?.let { Text("主线牌组 · $it 点", style = MaterialTheme.typography.labelSmall) }
                if (showEffects) expeditionEffectsLabel(card.effects).takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
                if (label != null) Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExpeditionCollection(vm: ExpeditionViewModel, ui: ExpeditionUiState, isText: Boolean) {
    val profile = ui.profile ?: return
    val cards = remember(profile.cards) { profile.cards.associateBy { it.id } }
    val owned = remember(profile.collection) { profile.collection.toSet() }
    var family by rememberSaveable { mutableStateOf<String?>(null) }
    var rarity by rememberSaveable { mutableStateOf<String?>(null) }
    var ownedOnly by rememberSaveable { mutableStateOf(false) }
    var showDeck by rememberSaveable { mutableStateOf(false) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var redeemId by rememberSaveable { mutableStateOf<String?>(null) }
    val filtered = remember(profile.cards, family, rarity, ownedOnly, owned) {
        profile.cards.filter { (family == null || it.family == family) &&
            (rarity == null || it.rarity == rarity) && (!ownedOnly || it.id in owned) }
    }
    FeatheredLazyVerticalGrid(
        columns = GridCells.Adaptive(if (isText) 300.dp else 146.dp),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item("catalog", span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("卡组与图鉴", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("已收集 ${owned.size} / ${profile.cards.size} · ${profile.shards} 碎片",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { showDeck = true }) { Text("调整我的牌组 · ${ui.deck.size} / 8") }
                profile.deckBudget?.let { ExpeditionDeckPointsSummary(it, it.total(ui.deck, cards)) }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(family == null, { family = null }, { Text("全部类别") })
                    expeditionFamilies.forEach { (id, label) ->
                        FilterChip(family == id, { family = id }, { Text(label) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(rarity == null, { rarity = null }, { Text("全部稀有度") })
                    listOf("common", "rare", "collector").forEach { id ->
                        FilterChip(rarity == id, { rarity = id }, { Text(expeditionRarityName(id)) })
                    }
                    FilterChip(ownedOnly, { ownedOnly = !ownedOnly }, { Text("仅已收集") })
                }
            }
        }
        if (filtered.isEmpty()) item("empty", span = { GridItemSpan(maxLineSpan) }) {
            Text("没有符合筛选的卡牌。", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(filtered, key = { "card:${it.id}" }) { card ->
            val index = ui.deck.indexOf(card.id)
            ExpeditionCardFace(card, isText, Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                .clickable { detailId = card.id; redeemId = null },
                label = when { index >= 0 -> "上阵 · 第 ${index + 1} 张"; card.id in owned -> "已收集"; else -> "未收集" },
                grade = profile.cardGrades[card.id], bonus = profile.cardGrades[card.id]?.let(profile.gradeBonusPct::get))
        }
        item("milestoneHead", span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("菜园里程碑", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("完成农场目标，免费领取指定卡牌。", style = MaterialTheme.typography.bodyMedium)
            }
        }
        items(profile.milestones, key = { "milestone:${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { item ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(13.dp)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(item.label, style = MaterialTheme.typography.titleSmall)
                        Text(cards[item.cardId]?.name ?: "指定卡牌", style = MaterialTheme.typography.bodySmall)
                    }
                    if (item.eligible && !item.claimed) {
                        OutlinedButton(onClick = { vm.claim(item.id) }, enabled = !ui.busy) { Text("领取") }
                    } else Text(if (item.claimed) "已领取" else "未达成", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
    if (showDeck) ExpeditionDeckEditor(vm, ui, cards, isText) { showDeck = false }
    val detail = detailId?.let(cards::get)
    if (detail != null) {
        val inDeck = detail.id in ui.deck
        val hasCard = detail.id in owned
        val retryRedeem = detail.id == ui.pendingRedeemCardId
        val cost = if (profile.redeemPools.isNotEmpty()) null else detail.redeemCost ?: profile.redemptionCosts[detail.rarity]
        fun dismiss() {
            detailId = null
            redeemId = null
        }
        GlassAlertDialog(
            onDismissRequest = { if (!ui.busy) dismiss() },
            title = { Text(detail.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpeditionCardFace(detail, isText, Modifier.fillMaxWidth(), grade = profile.cardGrades[detail.id],
                        bonus = profile.cardGrades[detail.id]?.let(profile.gradeBonusPct::get), celebrate = true)
                    if (!hasCard && profile.redeemPools.isNotEmpty()) Text("可在补给站用碎片兑换随机卡牌。")
                    if (detail.description.isNotBlank()) Text(detail.description)
                    detail.combo?.let {
                        val after = expeditionFamilies[it.after] ?: it.after
                        Text("连锁 · 接在${after}牌之后：${it.label} ${expeditionEffectsLabel(it.effects)}")
                    }
                    if (retryRedeem) Text("上一笔兑换尚未核对。可以查询结果，不会重复扣除碎片。")
                    else if (redeemId == detail.id && !hasCard && cost != null) {
                        Text("将花费 $cost 碎片兑换此卡。现在有 ${profile.shards} 碎片。")
                    } else if (!hasCard && cost != null) Text("兑换需要 $cost 碎片 · 现有 ${profile.shards}")
                    if (hasCard && !inDeck && ui.deck.size >= 8) Text("牌组已满，先移出一张牌。")
                }
            },
            confirmButton = {
                if (retryRedeem) {
                    Button(enabled = !ui.busy, onClick = { vm.redeem(detail.id); dismiss() }) { Text("核对兑换结果") }
                } else if (hasCard) {
                    Button(enabled = !ui.busy && (inDeck || ui.deck.size < 8), onClick = {
                        vm.updateDeck(if (inDeck) ui.deck.filterNot { it == detail.id } else ui.deck + detail.id)
                        dismiss()
                    }) { Text(if (inDeck) "移出牌组" else "放入牌组") }
                } else if (cost != null) {
                    Button(enabled = !ui.busy && ui.pendingRedeemCardId == null && profile.shards >= cost, onClick = {
                        if (redeemId == detail.id) {
                            vm.redeem(detail.id)
                            dismiss()
                        } else redeemId = detail.id
                    }) { Text(if (redeemId == detail.id) "确认兑换" else "兑换卡牌") }
                }
            },
            dismissButton = { TextButton(onClick = { dismiss() }, enabled = !ui.busy) { Text("关闭") } },
            emphasis = ModalGlassEmphasis.Reading
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpeditionDeckEditor(
    vm: ExpeditionViewModel, ui: ExpeditionUiState, cards: Map<String, ExpeditionCard>,
    isText: Boolean, close: () -> Unit
) {
    val source = ui.deck
    var dragging by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf<List<String>?>(null) }
    val shown = draft ?: source
    val budget = ui.profile?.deckBudget
    val currentSource by rememberUpdatedState(source)
    val currentEnabled by rememberUpdatedState(!ui.busy)
    var startDeck by remember { mutableStateOf<List<String>>(emptyList()) }
    var distance by remember { mutableFloatStateOf(0f) }
    fun stop(commit: Boolean) {
        val result = draft
        if (commit && currentEnabled && result != null && startDeck == currentSource && result != currentSource)
            vm.updateDeck(result)
        draft = null
        dragging = null
        distance = 0f
    }
    LiquidDialog(onDismissRequest = { stop(false); close() },
        properties = DialogProperties(usePlatformDefaultWidth = false), emphasis = ModalGlassEmphasis.Reading) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("我的牌组 · ${shown.size} / 8", style = MaterialTheme.typography.titleLarge)
            budget?.let { ExpeditionDeckPointsSummary(it, it.total(shown, cards)) }
            Text("按顺序摸牌。长按右侧把手拖动，也可用上下箭头调整。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f, fill = false).featheredVerticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (shown.isEmpty()) Text("还没有上阵卡牌，可以恢复起始牌组。")
                shown.forEachIndexed { index, id -> key(id) {
                    val cardName = cards[id]?.name.orEmpty().ifEmpty { id }
                    val active = dragging == id
                    val rowHeight = remember { mutableFloatStateOf(68f) }
                    Surface(shape = RoundedCornerShape(11.dp),
                        color = if (active && !isText) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(start = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("${index + 1}", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(20.dp))
                            Column(Modifier.weight(1f)) {
                                Text(cardName, style = MaterialTheme.typography.bodyMedium)
                                if (budget != null) cards[id]?.let { Text("${it.deckPoints(budget)} 点", style = MaterialTheme.typography.labelSmall) }
                            }
                            IconButton(
                                enabled = !ui.busy && dragging == null && index > 0,
                                onClick = { vm.updateDeck(source.moved(index, index - 1)) },
                                modifier = Modifier.size(44.dp)
                            ) { Icon(Icons.Default.ArrowUpward, "上移 $cardName", Modifier.size(17.dp)) }
                            IconButton(
                                enabled = !ui.busy && dragging == null && index < shown.lastIndex,
                                onClick = { vm.updateDeck(source.moved(index, index + 1)) },
                                modifier = Modifier.size(44.dp)
                            ) { Icon(Icons.Default.ArrowDownward, "下移 $cardName", Modifier.size(17.dp)) }
                            IconButton(
                                enabled = !ui.busy && dragging == null,
                                onClick = { vm.updateDeck(source.filterNot { it == id }) },
                                modifier = Modifier.size(44.dp)
                            ) { Icon(Icons.Default.Close, "移出 $cardName", Modifier.size(16.dp)) }
                            Box(Modifier.size(44.dp)
                                .semantics { contentDescription = "长按拖动 $cardName" }
                                .pointerInput(id) {
                                    rowHeight.floatValue = 58.dp.toPx()
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            if (currentEnabled && dragging == null && id in currentSource) {
                                                dragging = id
                                                startDeck = currentSource
                                                draft = startDeck
                                                distance = 0f
                                            }
                                        },
                                        onDragEnd = { if (dragging == id) stop(true) },
                                        onDragCancel = { if (dragging == id) stop(false) },
                                        onDrag = { change, dragAmount ->
                                            if (dragging == id) {
                                                change.consume()
                                                distance += dragAmount.y
                                                val threshold = rowHeight.floatValue * .76f
                                                if (kotlin.math.abs(distance) >= threshold) {
                                                    val order = draft.orEmpty()
                                                    val old = order.indexOf(id)
                                                    if (old >= 0) {
                                                        val steps = (distance / threshold).toInt()
                                                        val next = (old + steps).coerceIn(0, order.lastIndex)
                                                        if (old != next) draft = order.moved(old, next)
                                                        distance = if (next == old || next == 0 || next == order.lastIndex) 0f
                                                            else distance - steps * threshold
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }, contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.DragHandle, contentDescription = null, modifier = Modifier.size(19.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } }
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                OutlinedButton(enabled = !ui.busy && dragging == null, onClick = vm::restoreDeck) { Text("恢复起始牌组") }
                Button(onClick = { stop(false); close() }) { Text("完成") }
            }
        }
    }
}

private fun List<String>.moved(from: Int, to: Int): List<String> {
    if (from !in indices || to !in indices || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}


@Composable
private fun ExpeditionDeckPointsSummary(budget: ExpeditionDeckBudget, points: Int) {
    val over = points > budget.expanded
    Text(
        when {
            over -> "主线 $points / ${budget.base} 点 · 超过 ${budget.expanded} 点，不能开局"
            points > budget.base -> "主线 $points / ${budget.base} 点 · ${budget.permitCost} 金币扩容本局"
            else -> "主线 $points / ${budget.base} 点 · 免费开局"
        },
        style = MaterialTheme.typography.bodySmall,
        color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    )
}
