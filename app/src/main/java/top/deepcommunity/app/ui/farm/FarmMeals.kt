package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.deepcommunity.app.core.designsystem.component.FarmActionLabel
import top.deepcommunity.app.core.designsystem.component.FarmGlyph
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.component.GlyphFilledTonalButton
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.FarmSnapshot

@Serializable
data class FarmMealRequest(@SerialName("item_id") val itemId: String)

internal enum class MealEffect(val wire: String?, val label: String, val description: String) {
    Stamina(null, "恢复体力", "恢复最多 6 点体力，不超过 24 点"),
    WaterExp("water_exp", "浇水经验", "1 小时内浇水经验增加"),
    Steal("steal", "串门加成", "2 小时内对抗稻草人与看门狗时成功率增加"),
    Defense("defense", "菜地防护", "2 小时内稻草人与看门狗拦截率增加"),
    Cleanse(null, "解除辣椒效果", "解除辣椒陷阱造成的效果"),
    Treasure("treasure", "翻土寻宝", "3 小时内翻土寻宝概率增加"),
    Friendship("friendship", "友谊加成", "启用 2 小时的友谊加成"),
    Growth("growth", "播种推进", "3 小时内新播种的作物获得生长推进"),
    HarvestExp("harvest_exp", "收获经验", "4 小时内收获经验增加"),
    Moisture("moisture", "浇水保湿", "5 小时内暴晒时浇水可额外保湿"),
    Gold("gold", "黄金品质", "24 小时内下一次播种的黄金品质概率增加"),
    Winter("winter_yield", "冬季增产", "6 小时内冬季收获产量增加"),
    Basket("basket", "双倍收获", "6 小时内双倍收获概率增加"),
    Advance(null, "加速生长", "生长中的作物最多推进 1 小时"),
    Diamond("diamond", "钻石品质", "12 小时内新播种作物的钻石品质概率增加；当天首次享用可能在公共群播报")
}

private val supported = mapOf(
    "radish_pickle" to MealEffect.Stamina, "bean_turnip_soup" to MealEffect.Stamina,
    "garden_salad" to MealEffect.WaterExp, "spicy_cabbage" to MealEffect.Steal,
    "vegetable_stew" to MealEffect.Defense, "green_juice" to MealEffect.Cleanse,
    "roasted_yam" to MealEffect.Treasure, "summer_jam" to MealEffect.Friendship,
    "carrot_soup" to MealEffect.Growth, "asparagus_grill" to MealEffect.HarvestExp,
    "chestnut_beet_roast" to MealEffect.HarvestExp, "melon_bowl" to MealEffect.Moisture,
    "chili_blueberry_jam" to MealEffect.Moisture, "pumpkin_pie" to MealEffect.Gold,
    "winter_stew" to MealEffect.Winter, "winter_skewers" to MealEffect.Winter,
    "grain_rice" to MealEffect.Basket, "energy_cup" to MealEffect.Advance,
    "four_seasons_feast" to MealEffect.Diamond
)

internal data class MealChoice(val id: String, val name: String, val units: Long, val effect: MealEffect, val blocked: String?)

internal fun FarmSnapshot.mealChoices(now: Long): List<MealChoice> = storage.asSequence()
    .filter { it.kind == "processed" && it.count > 0 && it.reserved.isNullOrEmpty() &&
        it.expiresAt?.let { deadline -> deadline > now } != false &&
        it.freshness?.let { freshness -> freshness > 0.0 } != false }
    .groupBy { it.item }.mapNotNull { (id, lots) ->
        val base = id.removeSuffix("_star").removeSuffix("_deluxe")
        val effect = supported[base] ?: return@mapNotNull null
        val edition = when (id) {
            base + "_star" -> " · 星级"
            base + "_deluxe" -> " · 豪华"
            else -> ""
        }
        val currentStamina = mealStamina(now)
        val blocked = when {
            effect == MealEffect.Stamina && currentStamina >= 24 -> "体力已满"
            effect == MealEffect.Advance && state.plots.none { it.crop != null && it.progress < 100 && !it.evil && !it.rotten && !it.withered } -> "没有正在生长的作物"
            else -> null
        }
        MealChoice(id, (recipes[base]?.name ?: effect.label) + edition, lots.sumOf { it.count.toLong() }, effect, blocked)
    }.sortedWith(compareBy<MealChoice> { it.blocked != null }.thenBy { it.effect != MealEffect.Stamina }.thenBy { it.name })

private fun FarmSnapshot.mealStamina(now: Long): Int =
    (stamina + if (serverTime > 0) (now - serverTime).coerceAtLeast(0) / 150 else 0L).coerceIn(0, 24).toInt()

@Composable
internal fun FarmMealsPanel(
    farm: FarmSnapshot,
    busy: Boolean,
    act: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit
) {
    var pending by remember { mutableStateOf<String?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val now by produceState(farm.nowSeconds(), farm, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                value = farm.nowSeconds()
                delay(15_000)
            }
        }
    }
    val meals = remember(farm, now) { farm.mealChoices(now) }
    val active = remember(farm, now) { MealEffect.entries.mapNotNull { e -> e.wire?.let { farm.state.buffs[it] }
        ?.takeIf { it > now }?.let { e to it } }.sortedBy { it.second } }
    FeatheredLazyColumn(Modifier.fillMaxWidth().heightIn(max = 550.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 12.dp)) {
        item("summary") {
            FarmGlassCard {
                Text("体力 ${farm.mealStamina(now)}/24", style = MaterialTheme.typography.titleMedium)
                Text("只列出可享用的未预留料理。每次消耗 1 份。", style = MaterialTheme.typography.bodySmall)
                if (active.isNotEmpty()) {
                    Text("生效中的加成", style = MaterialTheme.typography.titleSmall)
                    active.forEach { (e, end) ->
                        Text("${e.label} · ${farmClock(end)} 结束（北京时间）", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (meals.isEmpty()) item("no-meals") { Text("还没有可享用的料理，可先去工坊制作。") }
        items(meals, key = { it.id }) { meal ->
            FarmGlassCard {
                Text("${meal.name} · ${meal.units} 份", style = MaterialTheme.typography.titleSmall)
                Text(meal.effect.description, style = MaterialTheme.typography.bodySmall)
                GlyphFilledTonalButton(onClick = { pending = meal.id }, enabled = !busy && meal.blocked == null) {
                    FarmActionLabel(FarmGlyph.Workshop, meal.blocked ?: "享用 1 份", showIcon = meal.blocked == null)
                }
            }
        }
    }

    pending?.let { id ->
        val meal = meals.firstOrNull { it.id == id && it.blocked == null }
        if (meal == null) {
            LaunchedEffect(id) { pending = null }
        } else FarmConfirmation("享用${meal.name}？", "消耗 1 份。 ${meal.effect.description}。", { pending = null }, {
            pending = null
            if (!busy && farm.mealChoices(farm.nowSeconds()).any { it.id == id && it.blocked == null }) {
                act { enjoyMeal(FarmMealRequest(id)) }
            }
        })
    }
}
