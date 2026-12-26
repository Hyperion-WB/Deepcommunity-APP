package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.FarmSnapshot
import kotlin.math.roundToInt

private val reportPeriods = listOf("today" to "今日", "yesterday" to "昨日", "week" to "本周", "month" to "本月")
private val costNames = mapOf("seed" to "种子", "fertilizer" to "肥料", "tool" to "工具", "supply" to "补给",
    "protection" to "防护", "fishery" to "渔具", "ingredients" to "采购")

@Composable
internal fun FarmAnalyticsPanel(api: FarmApi, owner: String?, currentOwner: () -> String?) = key(owner) {
    var payload by remember { mutableStateOf<FarmAnalytics?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var period by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(reload) {
        if (owner == null || currentOwner() != owner) return@LaunchedEffect
        error = null
        try {
            val result = farmBody(api.farmAnalytics())
            if (currentOwner() == owner) payload = result
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { if (currentOwner() == owner) error = farmFeedback(e) }
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 550.dp), verticalArrangement=Arrangement.spacedBy(7.dp)) {
        GlassTabs(listOf("经营趋势", "库存和排行", "历史月报"), tab, { tab = it })
        error?.let { Text(it, color=MaterialTheme.colorScheme.error); GlyphTextButton({ reload++ }) { Text("重试") } }
        val data=payload
        if (data==null) { if (error==null) QuietActivityDots(true); return@Column }
        FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f,false), verticalArrangement=Arrangement.spacedBy(7.dp)) {
            if (tab==0) {
                item("period") { GlassTabs(reportPeriods.map { it.second }, period, { period=it }) }
                val selected=data.periods[reportPeriods[period.coerceIn(reportPeriods.indices)].first]
                item("actual") { FarmGlassCard {
                    when (selected?.coverage) {
                        "partial" -> Text("仅从新版账本启用后开始统计，之前记录不完整。", style=MaterialTheme.typography.labelSmall)
                        "covered" -> Text("已记录实际经营数据（北京时间）", style=MaterialTheme.typography.labelSmall)
                        else -> Text("暂无本时段完整经营数据，不以零冒充未记录的数据。")
                    }
                    selected?.totals?.let { AnalyticsTotals(it) }
                    if (selected?.series?.any { it.net!=null } == true) {
                        FarmTrendChart(selected.series)
                        Text("折线表示实际净利润；空缺日期表示未记录。", style=MaterialTheme.typography.labelSmall)
                    }
                } }
                items(selected?.series.orEmpty().distinctBy { it.date },key={"date:"+it.date}) { day ->
                    Row(Modifier.fillMaxWidth().padding(horizontal=5.dp), horizontalArrangement=Arrangement.SpaceBetween) {
                        Text(day.date); Text(day.net?.let { "$it 金币" } ?: "无记录")
                    }
                }
            } else if (tab==1) {
                item("stock") { FarmGlassCard {
                    Text("当前可交易库存估值", style=MaterialTheme.typography.titleMedium)
                    Text("作物 ${data.stock["harvested"] ?: 0} · 成品 ${data.stock["processed"] ?: 0} · 鱼获 ${data.stock["fish"] ?: 0}")
                    Text("估值按当前基础价格，仅供参考，不是成交报价。", style=MaterialTheme.typography.bodySmall)
                    Text("理论作物单位时间收益 · 按 ${data.baselineUnits} 份基础产量", style=MaterialTheme.typography.titleSmall)
                } }
                items(data.ranking.distinctBy { it.id },key={"ranking:"+it.id}) { crop -> FarmGlassCard {
                    Text(crop.name, style=MaterialTheme.typography.titleSmall)
                    Text("理论时均 ${crop.hourly} · 毛利 ${crop.margin} · 种子 ${crop.seed} 金币")
                    Text("不含季节、实际生长、额外加成、税费与交易变化。", style=MaterialTheme.typography.labelSmall)
                } }
            } else {
                item("monthly-title") { Text("最近已记录的月份（最多 24 个月）", style=MaterialTheme.typography.titleMedium) }
                if (data.months.isEmpty()) item("monthly-empty") { Text("尚未记录历史月份。") }
                items(data.months.distinctBy { it.month },key={"month:"+it.month}) { month -> FarmGlassCard {
                    Text(month.month.orEmpty(), style=MaterialTheme.typography.titleSmall); AnalyticsTotals(month)
                } }
                item("crop-title") { Text("实际作物经营记录", style=MaterialTheme.typography.titleMedium) }
                items(data.crops.distinctBy { it.id },key={"crop:"+it.id}) { crop -> FarmGlassCard {
                    Text(crop.name, style=MaterialTheme.typography.titleSmall)
                    Text("收入 ${crop.gross} · 成本 ${crop.expense} · 税 ${crop.tax} · 净收益 ${crop.net}")
                    Text("已售 ${crop.units} 份", style=MaterialTheme.typography.labelSmall)
                } }
            }
            item("refresh") { GlyphTextButton({ reload++ }) { Text("刷新经营报表") } }
        }
    }
}

@Composable
private fun AnalyticsTotals(t: FarmAnalyticsTotals) {
    Text("净利润 ${t.net} 金币", style=MaterialTheme.typography.titleLarge)
    Text("经营收入 ${t.gross} · 成本 ${t.expense} · 税费 ${t.tax}")
    Text("储备提存 ${t.reserve} · 钱包净变动 ${t.cash}")
    if (t.otherGross!=0L) Text("非经营收入 ${t.otherGross}（单独统计）",style=MaterialTheme.typography.bodySmall)
    val costs=t.costs.filterValues { it!=0L }.map { "${costNames[it.key] ?: it.key} ${it.value}" }
    if(costs.isNotEmpty()) Text(costs.joinToString(" · "),style=MaterialTheme.typography.bodySmall)
}

@Composable
private fun FarmTrendChart(values: List<FarmTrend>) {
    val primary=MaterialTheme.colorScheme.primary
    val line=MaterialTheme.colorScheme.outlineVariant
    val observed=values.mapNotNull { it.net?.toDouble() }
    if (observed.isEmpty()) return
    val low=minOf(0.0, observed.minOrNull() ?: 0.0)
    val high=maxOf(0.0, observed.maxOrNull() ?: 0.0)
    val scale=(high-low).coerceAtLeast(1.0)
    Canvas(Modifier.fillMaxWidth().height(90.dp).padding(5.dp)) {
        fun y(v: Double) = (size.height*(1-((v-low)/scale)).toFloat()).coerceIn(0f,size.height)
        val step = size.width / (values.size-1).coerceAtLeast(1)
        drawLine(line,Offset(0f,y(0.0)),Offset(size.width,y(0.0)),strokeWidth=1.dp.toPx())
        values.forEachIndexed { i, v ->
            val n=v.net ?: return@forEachIndexed
            val point=Offset(i*step,y(n.toDouble()))
            if (i>0) values[i-1].net?.let { previous ->
                drawLine(primary, Offset((i-1)*step,y(previous.toDouble())),point,strokeWidth=2.dp.toPx())
            }
            drawCircle(primary,radius=2.5.dp.toPx(),center=point)
        }
    }
}

@Composable
internal fun FarmCourtyardPanel(farm: FarmSnapshot, api: FarmApi, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit) {
    val original=farm.state.arrangement
    val owned=farm.state.ownedDecorations.toSet()
    var base by remember { mutableStateOf(original) }
    var draft by remember { mutableStateOf(original) }
    var active by remember { mutableStateOf<String?>(draft.firstOrNull()?.item) }
    var catalog by remember { mutableStateOf<Map<String,FarmFestivalDecoration>>(emptyMap()) }
    var pending by remember { mutableStateOf(false) }
    val plain=LocalFarmGameLook.current?.plain==true
    LaunchedEffect(original) {
        // Accept confirmed own save; don't silently overwrite in-progress local arrangement.
        if (draft==base || original==draft) { base=original; draft=original }
    }
    LaunchedEffect(Unit) {
        try { catalog=farmBody(api.cooperative()).decorations }
        catch(e:CancellationException){throw e}
        catch(_:Exception){/* known basic decorations remain usable */}
    }
    val basic=mapOf("gold_can" to "金色幸运洒水壶","wood_fence" to "复古木栅栏","neon_fence" to "赛博霓虹围栏")
    fun label(item:String)=catalog[item]?.name ?: basic[item] ?: item
    val eligible=owned.filter { it in basic || it in catalog }.sortedBy(::label)
    val stale=original!=base
    fun setPosition(id:String,x:Int,y:Int) {
        draft=draft.map{if(it.item==id) it.copy(x=x.coerceIn(5,95),y=y.coerceIn(8,92)) else it}
    }
    FeatheredLazyColumn(Modifier.fillMaxWidth().heightIn(max=550.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
        item("yard") { FarmGlassCard {
            Text("我的庭院 · ${draft.size}/12",style=MaterialTheme.typography.titleMedium)
            Text("点击装饰选择后调整横纵位置。保存后，访客看到云端布局。",style=MaterialTheme.typography.bodySmall)
            if(!plain) {
                val color=LocalFarmGameLook.current?.board ?: MaterialTheme.colorScheme.surfaceVariant
                BoxWithConstraints(Modifier.fillMaxWidth().height(178.dp).background(color,RoundedCornerShape(12.dp))) {
                    val stepX=(maxWidth-54.dp).coerceAtLeast(0.dp)
                    val stepY=(maxHeight-40.dp).coerceAtLeast(0.dp)
                    draft.sortedBy { it.y }.forEach { placement ->
                        Box(Modifier.offset(x=stepX*(placement.x.coerceIn(5,95)/100f),y=stepY*(placement.y.coerceIn(8,92)/100f))
                            .width(54.dp).height(40.dp).border(1.dp,if(active==placement.item) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surface,RoundedCornerShape(6.dp)).glyphClickable(onClick={active=placement.item}),
                            contentAlignment=Alignment.Center) {
                            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                FarmActionIcon(FarmGlyph.Orchard,Modifier.size(19.dp))
                                Text(label(placement.item),style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            if(stale) Text("云端布局已改变，请先还原到最新版本，避免覆盖其他设备。",color=MaterialTheme.colorScheme.error)
            val piece=draft.firstOrNull{it.item==active}
            if(piece!=null) {
                Text("调整 ${label(piece.item)} · ${piece.x}，${piece.y}",style=MaterialTheme.typography.titleSmall)
                Text("横向位置",style=MaterialTheme.typography.labelSmall)
                Slider(value=piece.x.toFloat(),onValueChange={setPosition(piece.item,it.roundToInt(),piece.y)},valueRange=5f..95f, enabled=!busy&&!stale)
                Text("纵向位置",style=MaterialTheme.typography.labelSmall)
                Slider(value=piece.y.toFloat(),onValueChange={setPosition(piece.item,piece.x,it.roundToInt())},valueRange=8f..92f, enabled=!busy&&!stale)
                GlyphTextButton({draft=draft.filterNot{it.item==piece.item};active=null},enabled=!busy&&!stale){Text("收起该装饰")}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                GlyphTextButton({base=original;draft=original;active=original.firstOrNull()?.item},enabled=!busy){Text("还原")}
                GlyphButton({pending=true},enabled=!busy&&!stale&&draft!=base&&draft.validArrangement(owned)){Text("保存布局")}
            }
        } }
        item("collection-heading"){Text("已拥有的可布置装饰",style=MaterialTheme.typography.titleSmall)}
        if(eligible.isEmpty()) item("empty"){Text("暂无可布置装饰。完成合作社活动或兑换庭院装饰后再来。")}
        items(eligible,key={"decor:"+it}){id->
            val placed=draft.any{it.item==id}
            FarmGlassCard {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                    Column(Modifier.weight(1f)){Text(label(id));Text(if(placed) "已布置" else "未布置",style=MaterialTheme.typography.labelSmall)}
                    GlyphFilledTonalButton({
                        active=id
                        if(!placed&&draft.size<12) draft=draft+FarmPlacement(id,20+20*(draft.size%4),30+24*(draft.size/4))
                    },enabled=!busy&&!stale&&(placed||draft.size<12)){Text(if(placed) "调整" else "布置")}
                }
            }
        }
    }
    if(pending) FarmConfirmation("保存庭院布局？","将 ${draft.size} 件装饰位置同步到云端。",{pending=false},{
        pending=false
        if(!busy&&!stale&&draft.validArrangement(owned)) {
            val request=FarmArrangement(draft.toList())
            submit { arrangeCourtyard(request) }
        }
    })
}
