package top.deepcommunity.app.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import top.deepcommunity.app.data.model.AnnualScenes

@Composable
internal fun AnnualReportDialog(state: AnnualReportState, vm: AnnualReportViewModel) {
    val year = state.year ?: return
    if (!state.open) return
    Dialog(onDismissRequest=vm::close, properties=DialogProperties(usePlatformDefaultWidth=false,
        dismissOnBackPress=!state.busy, dismissOnClickOutside=!state.busy)) {
        Surface(Modifier.widthIn(max=720.dp).fillMaxWidth(.94f).fillMaxHeight(.90f),
            shape=RoundedCornerShape(26.dp), color=Color(0xff101b30)) {
            Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xff142641),Color(0xff0c1427)))).padding(16.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("年度星图", color=Color.White, style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold)
                        Text("私人报告 · 仅本人可见", color=Color(0xffb3c4dc), style=MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick=vm::close, enabled=!state.busy) { Text("关闭", color=Color(0xffe5edfa)) }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf(year, year-1).filter { it >= 2000 }.forEach { item ->
                        FilterChip(selected=state.report?.year==item&&!state.archived, enabled=!state.busy,
                            onClick={vm.load(item,false)}, label={Text("${item} 年")})
                    }
                    state.archives.forEach { archived ->
                        FilterChip(selected=state.report?.year==archived.year&&state.archived, enabled=!state.busy,
                            onClick={vm.load(archived.year,true)}, label={Text("${archived.year} 存档")})
                    }
                }
                val report=state.report
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment=Alignment.Center) {
                    if (state.loading) {
                        CircularProgressIndicator(color=Color(0xffc3df62))
                    } else if (report!=null) {
                        key(report.year,state.archived) {
                            AnnualPages(report,state.archived)
                        }
                    } else {
                        Column(horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            Text("年度报告暂未读取", color=Color(0xffd6e1f0))
                            Button(onClick={vm.load(year,false)}) { Text("重新读取") }
                        }
                    }
                }
                state.message?.let { Text(it, color=Color(0xffc9dcab), style=MaterialTheme.typography.labelMedium) }
                if (report!=null&&!state.archived) {
                    Button(onClick=vm::saveArchive, enabled=!state.busy&&!state.loading,
                        modifier=Modifier.fillMaxWidth(), shape=RoundedCornerShape(20.dp)) {
                        Text(if(state.busy) "正在核对存档…" else "保存到私人档案馆")
                    }
                }
            }
        }
    }
}

@Composable
internal fun AnnualPages(report: AnnualScenes, archived: Boolean) {
    val pager=rememberPagerState { 8 }
    val scope=rememberCoroutineScope()
    Column(Modifier.fillMaxSize(), verticalArrangement=Arrangement.spacedBy(10.dp)) {
        HorizontalPager(state=pager, modifier=Modifier.weight(1f).fillMaxWidth(), key={it}) { page ->
            Column(Modifier.fillMaxSize().background(Color(0xff1a2b47),RoundedCornerShape(20.dp))
                .verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                val label=listOf("相遇","时光","活跃日历","创作","同路人","日常","专属称号","星图")[page]
                Text("${report.year} · ${(page+1).toString().padStart(2,'0')}",color=Color(0xffa4b7d6),style=MaterialTheme.typography.labelLarge)
                Text(label,color=Color(0xffc4de75),style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                when(page) {
                    0 -> { AnnualHeadline(report.displayName.ifBlank { "社区旅人" }); AnnualDetail("这一年，因为你的到来，社区多了一点星光。") }
                    1 -> { AnnualHeadline("${report.daysSinceJoin.coerceAtLeast(0)} 天"); AnnualDetail("相遇于 ${report.joined.ifBlank { "未知日期" }}"); AnnualDetail("统计截至 ${report.asOf.ifBlank{"未知日期"}}") }
                    2 -> {
                        AnnualHeadline("签到 ${report.checkins} 次")
                        AnnualDetail("全年活跃 ${report.calendar.take(366).count { it.count>0 }} 天")
                        AnnualCalendar(report)
                        AnnualDetail("每一格代表一个月内的日期，亮色为有活动的日期。")
                    }
                    3 -> {
                        AnnualHeadline("${report.totalPosts()} 篇创作")
                        AnnualDetail("收获 ${report.likes} 个点赞 · ${report.comments} 条评论")
                        if(!archived) report.top?.let { AnnualDetail("最受欢迎：${it.title.take(120)}（${it.likes} 赞）") }
                    }
                    4 -> if(archived) AnnualDetail("私人存档不保留好友身份。") else {
                        val friend=report.friend
                        if(friend==null) AnnualDetail("还没有可汇总的好友互动记录") else {
                            AnnualHeadline(friend.name.take(40)); AnnualDetail("共互动 ${friend.days} 天 · ${friend.exchanges} 次")
                            AnnualDetail("这一年与 ${friend.people} 位互关好友留下记录")
                        }
                    }
                    5 -> {
                        AnnualHeadline("日常拾光")
                        AnnualDetail(report.hobbies.readingSeconds?.let { "累计阅读 ${it.coerceAtLeast(0)/60} 分钟" } ?: "阅读：暂无记录")
                        AnnualDetail(report.hobbies.chessGames?.let { "完成棋局 $it 场" } ?: "棋局：暂无记录")
                        AnnualDetail(report.hobbies.farmUnits?.let { "菜园订单 $it 份" } ?: "菜园：暂无记录")
                    }
                    6 -> {
                        val title=when { report.totalPosts()>0 -> "故事记录者"; report.checkins>0 -> "每日守望者"; (report.hobbies.readingSeconds?:0L)>0 -> "阅读旅人"; else -> "星光旅人" }
                        AnnualHeadline(title); AnnualDetail("根据这一年可核实的社区记录生成。")
                    }
                    7 -> {
                        AnnualHeadline("下一站，再相见")
                        AnnualDetail("珍藏每一次相遇、每一次创作，和每一个平凡却快乐的日子。")
                        AnnualDetail(if(archived) "这是你的私人历史档案。" else "可将当前报告保存为私人档案；不会公开分享好友身份或文章标题。")
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            TextButton(enabled=pager.currentPage>0,onClick={scope.launch{pager.animateScrollToPage((pager.currentPage-1).coerceAtLeast(0))}}) { Text("上一幕", color=Color(0xffdfe7f8)) }
            Text("${pager.currentPage+1} / 8",color=Color(0xffb6c6de),style=MaterialTheme.typography.labelLarge)
            TextButton(enabled=pager.currentPage<7,onClick={scope.launch{pager.animateScrollToPage((pager.currentPage+1).coerceAtMost(7))}}) { Text("下一幕",color=Color(0xffdfe7f8)) }
        }
    }
}
@Composable private fun AnnualHeadline(text:String) {
    Text(text,color=Color.White,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.SemiBold,maxLines=3,overflow=TextOverflow.Ellipsis)
}
@Composable private fun AnnualDetail(text:String) {
    Text(text,color=Color(0xffc4d1e5),style=MaterialTheme.typography.bodyLarge)
}
@Composable private fun AnnualCalendar(report:AnnualScenes) {
    val dates=remember(report.calendar) {
        report.calendar.take(366).mapNotNull { d ->
            runCatching { java.time.LocalDate.parse(d.date) }.getOrNull()?.takeIf { it.year==report.year }?.let { it to d.count }
        }.toMap()
    }
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val cols=31;val rows=12
        val w=size.width/cols;val h=size.height/rows
        for(month in 1..12) {
            val days=runCatching { java.time.YearMonth.of(report.year,month).lengthOfMonth() }.getOrDefault(28)
            for(day in 1..days) {
                val count=dates[java.time.LocalDate.of(report.year,month,day)]?:0L
                val color=when { count>5 -> Color(0xffc7de75);count>0 -> Color(0xff608c74);else -> Color(0xff31415b) }
                drawRect(color,topLeft=Offset((day-1)*w,(month-1)*h),size=Size((w-1).coerceAtLeast(0f),(h-1).coerceAtLeast(0f)))
            }
        }
    }
}
