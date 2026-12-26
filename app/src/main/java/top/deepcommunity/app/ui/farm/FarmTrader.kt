package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.R
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.model.FarmSnapshot
import top.deepcommunity.app.data.api.FarmApi
import retrofit2.Response

@Composable
internal fun FarmTraderSummary(farm: FarmSnapshot, now: Long, enabled: Boolean, open: () -> Unit) {
    val data = farm.wanderingTrader ?: return
    val active = farm.traderCurrent(now)
    val plain = LocalFarmGameLook.current?.plain == true
    FarmGlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (active && !plain && LocalDensity.current.fontScale < 1.45f) {
                Image(painterResource(R.drawable.farm_trader_portrait), contentDescription = null, modifier = Modifier.size(56.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(if (active) "蓝袍流浪商人到访了" else "蓝袍流浪商人 · 远行中", style = MaterialTheme.typography.titleSmall)
                Text(if (active) "今日 24:00 离开 · 剩 ${data.remaining}/2 份补给"
                    else "预计 ${farmVisitorDay(data.nextDay)} 回来 · 纪念戳 ${data.stamps.count { it.owned }}/6",
                    style = MaterialTheme.typography.bodySmall)
            }
            GlyphFilledTonalButton(open, enabled = enabled) { Text("查看") }
        }
    }
}

@Composable
internal fun FarmTraderPanel(farm: FarmSnapshot, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit, refresh: () -> Unit) {
    val view = farm.wanderingTrader
    var pending by remember { mutableStateOf<FarmTraderOffer?>(null) }
    val plain = LocalFarmGameLook.current?.plain == true
    if (view == null) {
        FarmGlassCard { Text("当前服务器尚未开放流浪商人。"); GlyphTextButton(refresh, enabled = !busy) { Text("刷新菜园") } }
        return
    }
    val active = farm.traderCurrent()
    FeatheredLazyColumn(Modifier.fillMaxWidth().heightIn(max = 550.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item("arrival") { FarmGlassCard {
            Text(if (active) "今日来客 · 两只羊驼同行" else "小木摊暂时空着", style = MaterialTheme.typography.titleMedium)
            if (active) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (!plain && maxWidth >= 360.dp && LocalDensity.current.fontScale < 1.4f) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Image(painterResource(R.drawable.farm_trader_camp), "蓝袍旅商与奶白色、棕色羊驼",
                                Modifier.width(180.dp).height(104.dp))
                            Text(view.story.orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        }
                    } else Column {
                        if (!plain) Image(painterResource(R.drawable.farm_trader_camp), "蓝袍旅商与奶白色、棕色羊驼",
                            Modifier.fillMaxWidth().heightIn(max = 105.dp))
                        Text(view.story.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text("今日 24:00（北京时间）离开。打招呼免费，购买也会收下纪念戳。", style = MaterialTheme.typography.bodySmall)
                GlyphFilledTonalButton({
                    farm.traderRequest("greet")?.let { request -> submit { traderAction(request) } }
                }, enabled = !busy && farm.traderRequest("greet") != null) {
                    Text(if (view.greeted) "已收下 ${view.souvenir.orEmpty()}" else "聊一会儿 · 收下纪念戳")
                }
            } else {
                Text("下次预计 ${farmVisitorDay(view.nextDay)} 到访；每隔约 3–7 天来一次。")
                if (view.available) Text("到访时间可能已更新，请先核对菜园。")
                GlyphTextButton(refresh, enabled = !busy) { Text("刷新菜园") }
            }
        } }
        if (active) {
            item("wallet") { FarmGlassCard {
                Text("旅人的行囊 · 剩 ${view.remaining}/2 份", style = MaterialTheme.typography.titleSmall)
                Text("余额 ${farm.state.coins} 金币 · 每款限购一份，补给绑定自用，不叠加折扣。",
                    style = MaterialTheme.typography.bodySmall)
            } }
            items(view.offers.distinctBy { it.id }, key = { "stock:" + it.id }) { offer ->
                FarmGlassCard {
                    Text(offer.name, style = MaterialTheme.typography.titleSmall)
                    Text(offer.items.joinToString("、") { "${it.name} × ${it.quantity}" })
                    Text(offer.note, style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("${offer.price} 金币", style = MaterialTheme.typography.titleMedium)
                            if (offer.original > offer.price) Text("常规原价 ${offer.original} · 省 ${offer.original-offer.price}",
                                style = MaterialTheme.typography.labelSmall)
                        }
                        GlyphFilledTonalButton({ pending = offer }, enabled = !busy && farm.traderRequest("buy", offer.id)!=null) {
                            Text(when { offer.purchased -> "已购"; view.remaining<=0 -> "售罄"
                                farm.state.coins<offer.price -> "金币不足"; else -> "购买" })
                        }
                    }
                }
            }
        }
        item("stamps") { FarmGlassCard {
            Text("旅途纪念册 · ${view.stamps.count { it.owned }}/6", style = MaterialTheme.typography.titleMedium)
            Text("共相遇 ${view.encounters} 次 · 收藏随账号同步，不额外发放金币或经验。", style = MaterialTheme.typography.bodySmall)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 490.dp) 6 else if (maxWidth >= 260.dp && LocalDensity.current.fontScale<1.4f) 3 else 2
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    view.stamps.chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { s ->
                                FarmGamePanel(Modifier.weight(1f)) {
                                    Column(Modifier.padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        if (!plain) FarmActionIcon(FarmGlyph.Prize, Modifier.size(21.dp),
                                            tint = if (s.owned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                                        Text(s.name, style = MaterialTheme.typography.labelMedium)
                                        Text(if (s.owned) "已收藏" else "待相遇", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            repeat(columns-row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        } }
    }
    pending?.let { offer ->
        FarmConfirmation("购买 ${offer.name}？", "本次从菜园金币中扣除 ${offer.price}，货品仅供自己使用。", { pending = null }, {
            pending = null
            if (!busy && farm.wanderingTrader?.offers?.firstOrNull { it.id == offer.id } == offer)
                farm.traderRequest("buy", offer.id)?.let { request -> submit { traderAction(request) } }
        })
    }
}
