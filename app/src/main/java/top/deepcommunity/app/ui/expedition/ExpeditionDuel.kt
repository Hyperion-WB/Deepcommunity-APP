package top.deepcommunity.app.ui.expedition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton

internal val expeditionDuelEffectLabels = mapOf(
    "growth" to "攻击", "tide" to "穿透", "pantry" to "治疗", "guard" to "格挡", "energy" to "行动力"
)

@Composable
internal fun ExpeditionDuelBrief(duel: ExpeditionDuelStage) {
    Text("你的生命 ${duel.playerHp} · 对手生命 ${duel.enemyHp}", style = MaterialTheme.typography.titleSmall)
    Text("每回合对手先亮牌，你再选择应对。击败对手即可过关。", style = MaterialTheme.typography.bodySmall)
    if (duel.moves.isNotEmpty()) {
        Text("对手招式", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        duel.moves.forEach { move ->
            Text("${move.name} · 攻击 ${move.attack} · 护盾 ${move.shield}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun ExpeditionDuelBoard(
    board: ExpeditionTurn, playing: Boolean, picks: List<String>, catalog: Map<String, ExpeditionCard>,
    selectedItem: ExpeditionDuelItem?, coins: Int, onItemChange: ((String?) -> Unit)?,
) {
    val duel = board.duel ?: return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DuelHealth("我方生命", duel.hp, duel.maxHp, Modifier.weight(1f), enemy = false)
        DuelHealth("对手生命", duel.enemyHp, duel.enemyMaxHp, Modifier.weight(1f), enemy = true)
    }
    if (playing) {
        val intent = duel.intent
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("对手亮牌 · ${intent.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("攻击 ${intent.attack} · 护盾 ${intent.shield}", style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (picks.isEmpty() && selectedItem == null) {
            Text("攻击会被护盾挡住，穿透无视护盾；格挡抵消反击，治疗先于反击结算。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val selected = duelEffects(board, picks, catalog)
            val attack = selected["growth"] ?: 0
            val pierce = (selected["tide"] ?: 0) + (selectedItem?.pierce ?: 0)
            val healing = ((selected["pantry"] ?: 0) + (selectedItem?.heal ?: 0))
                .coerceAtMost((duel.maxHp - duel.hp).coerceAtLeast(0))
            val absorbed = minOf(attack, intent.shield)
            val damage = (attack - absorbed + pierce).coerceAtMost(duel.enemyHp)
            val lethal = damage >= duel.enemyHp
            val blocked = if (lethal) 0 else minOf((selected["guard"] ?: 0) + (selectedItem?.guard ?: 0), intent.attack)
            val risk = if (lethal) 0 else minOf((duel.hp + healing), intent.attack - blocked)
            Text("预演 · 造成 $damage 伤害 · 对手挡下 $absorbed · 治疗 $healing",
                style = MaterialTheme.typography.bodySmall)
            Text(
                if (lethal) "预演 · 击败对手，取消反击"
                else "预演 · 我方挡下 $blocked · 受到 $risk 伤害",
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (duel.items.isNotEmpty() || duel.itemUsed != null) DuelItemSlot(duel, selectedItem, coins, onItemChange)
    }
    duel.last?.let { last ->
        Text("上回合 · 对手打出「${last.move}」", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("我方造成 ${last.damage} 伤害 · 对手挡下 ${last.enemyBlocked}", style = MaterialTheme.typography.bodySmall)
        last.item?.let { id ->
            Text("使用道具 · ${duelItemName(duel, id)}", style = MaterialTheme.typography.bodySmall)
        }
        Text(
            if (last.enemyCancelled) "对手被击败，未能反击 · 我方恢复 ${last.healed}"
            else "我方挡下 ${last.blocked} · 受到 ${last.taken} 伤害 · 恢复 ${last.healed}",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

private fun duelItemName(duel: ExpeditionDuelTurn, id: String): String =
    duel.items.firstOrNull { it.id == id }?.name ?: when (id) {
        "tonic" -> "暖身汤"
        "brace" -> "挡板"
        "chisel" -> "破甲钩"
        else -> "战术道具"
    }

@Composable
private fun DuelItemSlot(
    duel: ExpeditionDuelTurn, selection: ExpeditionDuelItem?, coins: Int, onItemChange: ((String?) -> Unit)?
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val used = duel.itemUsed
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("战术道具 · 每局 1 次", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (used != null) {
                Text("已使用 · ${duelItemName(duel, used)}", style = MaterialTheme.typography.bodySmall)
            } else {
                Text(selection?.let { "已选 · ${it.name} · ${if (it.cost > 0) "${it.cost} 金币" else "免费"}，结算才使用" } ?: "未选择，不占行动力", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { expanded = !expanded }, enabled = onItemChange != null) {
                    Text(if (expanded) "收起道具" else if (selection == null) "选择道具" else "更换道具")
                }
                if (expanded) {
                    duel.items.forEach { item ->
                        FilterChip(
                            selected = selection?.id == item.id,
                            enabled = onItemChange != null && item.cost <= coins,
                            onClick = {
                                onItemChange?.invoke(if (selection?.id == item.id) null else item.id)
                                expanded = false
                            },
                            label = {
                                Column(Modifier.padding(vertical = 5.dp)) {
                                    Text("${item.name} · ${if (item.cost > 0) "${item.cost} 金币" else "免费"}", fontWeight = FontWeight.SemiBold)
                                    if (item.cost > coins) Text("金币不足", style = MaterialTheme.typography.labelSmall)
                                    Text(item.description, style = MaterialTheme.typography.bodySmall)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (selection != null) TextButton(onClick = {
                        onItemChange?.invoke(null)
                        expanded = false
                    }, enabled = onItemChange != null) { Text("本回合不用道具") }
                }
            }
        }
    }
}

internal fun duelEffects(
    board: ExpeditionTurn, picks: List<String>, catalog: Map<String, ExpeditionCard>
): Map<String, Int> {
    val totals = mutableMapOf<String, Int>()
    val carry = board.gradeCarry.toMutableMap()
    var previousFamily: String? = null
    for (id in picks) {
        val card = catalog[id] ?: continue
        val combo = card.combo?.takeIf { it.after == previousFamily }
        val pct = board.gradeBonusPct[board.cardGrades[id]] ?: 0
        val keys = card.effects.keys + combo?.effects.orEmpty().keys
        for (effect in keys) {
            val amount = (card.effects[effect] ?: 0) + (combo?.effects?.get(effect) ?: 0)
            if (effect == "energy") continue
            val numerator = amount * (100 + pct) + (carry[effect] ?: 0)
            carry[effect] = numerator % 100
            totals[effect] = (totals[effect] ?: 0) + numerator / 100
        }
        previousFamily = card.family
    }
    return totals
}

@Composable
private fun DuelHealth(label: String, hp: Int, maxHp: Int, modifier: Modifier, enemy: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = RoundedCornerShape(12.dp), color = colors.surfaceContainerHighest) {
        Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text("$hp / $maxHp", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(
                progress = { (hp.toFloat() / maxHp.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                color = if (enemy) colors.error else colors.primary
            )
        }
    }
}
