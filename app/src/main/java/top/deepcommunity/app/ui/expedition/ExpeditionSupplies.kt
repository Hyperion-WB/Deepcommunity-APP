package top.deepcommunity.app.ui.expedition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis

private fun poolName(pool: String): String = if (pool == "collector") "至尊随机卡" else "普通／稀有随机卡"

@Composable
internal fun ExpeditionSupplyDirectory(profile: ExpeditionProfile, pending: String?, busy: Boolean, quote: (String, Int) -> Unit) {
    ExpeditionGamePanel {
        ExpeditionGameHeading("补给目录", "碎片兑换与战术补给",
            "随机兑换也有机会得到 SSS。重复卡不保证提升，图鉴保留每张牌的最高品级。")
        for (pool in listOf("standard", "collector")) {
            val cost = profile.redeemPools[pool] ?: continue
            Button(enabled = !busy && (pending == pool || pending == null && profile.shards >= cost),
                onClick = { quote(pool, cost) }) {
                Text(if (pending == pool) "核对${poolName(pool)}" else "${poolName(pool)} · $cost 碎片")
            }
        }
        profile.supplyShop?.let { shop ->
            Text("牌组扩容 · ${shop.capacityPermitCost} 金币／局", style = MaterialTheme.typography.titleSmall)
            Text("只在新主线按需扩容，开局确认后扣费。", style = MaterialTheme.typography.bodySmall)
            Text("战术道具 · 一局限用一个", style = MaterialTheme.typography.titleSmall)
            shop.items.forEach { item ->
                Text("${item.name} · ${if (item.cost > 0) "${item.cost} 金币" else "免费"}：${item.description}",
                    style = MaterialTheme.typography.bodySmall)
            }
            Text("新主线战斗中选择，结算时才支付；不提前买入或囤积。", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun ExpeditionPoolQuote(
    pool: String, cost: Int, profile: ExpeditionProfile, pending: String?, busy: Boolean, error: String?,
    close: () -> Unit, confirm: () -> Unit
) {
    val retry = pending == pool
    val valid = profile.redeemPools[pool] == cost && cost > 0
    GlassAlertDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Text(if (retry) "核对上次兑换？" else "兑换${poolName(pool)}？") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("花费 $cost 碎片获得 1 张${poolName(pool)}，可能重复。")
                Text("当前 ${profile.shards} 碎片。可能抽到 SSS，但不保证。")
                if (retry) Text("使用原请求核对，不会重复扣除。")
                if (!valid) Text("报价已变化，请关闭后再试。", color = MaterialTheme.colorScheme.error)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { Button(enabled = !busy && valid && (retry || pending == null && profile.shards >= cost), onClick = confirm) {
            Text(if (retry) "核对结果" else "确认兑换 · $cost 碎片")
        } },
        dismissButton = { TextButton(enabled = !busy, onClick = close) { Text("取消") } },
        emphasis = ModalGlassEmphasis.Reading
    )
}
