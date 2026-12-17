package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.*
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.FarmSnapshot

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FarmRecycleDialog(
    farm: FarmSnapshot,
    row: SpoiledFarmItem,
    api: FarmApi,
    busy: Boolean,
    latestUnits: Int,
    onDismiss: () -> Unit,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit
) {
    var selected by remember(row.key) { mutableIntStateOf(minOf(500, row.units)) }
    var quoting by remember(row.key) { mutableStateOf(false) }
    var result by remember(row.key) { mutableStateOf<Pair<FarmRecycleLine, FarmRecycleQuote>?>(null) }
    var error by remember(row.key) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val maximum = minOf(500, row.units, latestUnits)
    val candidate = row.recycleLine(selected, latestUnits)
    val matchingQuote = result?.takeIf { it.first == candidate }?.second
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("回收已变质物品") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${farmItemName(farm, row.item)} · 当前可回收 $latestUnits 份")
                Text("按普通收购价一折估算，每日回收上限 100 金币。回收后会从变质库存移除。",
                    style = MaterialTheme.typography.bodySmall)
                if (maximum > 0) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 10, 50, 100, maximum).distinct().filter { it <= maximum }.sorted().forEach { amount ->
                            FilterChip(selected == amount, onClick = { selected = amount; result = null; error = null },
                                label = { Text(if (amount == maximum) "最多 $maximum" else "$amount 份") },
                                enabled = !busy && !quoting)
                        }
                    }
                }
                if (candidate == null) Text("库存已变化，请重新选数量。", color = MaterialTheme.colorScheme.error)
                error?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error) }
                matchingQuote?.let {
                    Text("预计获得 ${it.total} 金币 · 今日还可回收 ${it.remaining} 金币")
                    if (!it.canConfirm()) Text("本批低于 1 金币或超过今日额度，请调整数量。",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            GlyphFilledTonalButton(
                onClick = {
                    val line = candidate
                    if (!busy && !quoting && line != null) {
                        if (matchingQuote == null) {
                            quoting = true
                            error = null
                            scope.launch {
                                try {
                                    result = line to farmBody(api.previewRecycle(FarmRecyclePreview(listOf(line), preview = true)))
                                } catch (e: CancellationException) { throw e }
                                catch (e: Exception) { error = farmFeedback(e) }
                                finally { quoting = false }
                            }
                        } else if (matchingQuote.canConfirm()) {
                            onDismiss()
                            submit { recycleSpoiled(FarmRecycleRequest(listOf(line), matchingQuote.total)) }
                        }
                    }
                },
                enabled = !busy && !quoting && candidate != null && (matchingQuote == null || matchingQuote.canConfirm())
            ) {
                Text(if (quoting) "正在估价…" else if (matchingQuote != null) "确认回收" else "获取报价")
            }
        },
        dismissButton = { LiquidDialogButton("取消", false, onDismiss) },
        emphasis = ModalGlassEmphasis.Reading
    )
}
