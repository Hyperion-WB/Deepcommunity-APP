package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.GlyphIcon
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import top.deepcommunity.app.data.model.FarmPlot

internal fun farmSweepHits(start: Offset, end: Offset, tile: Rect): Boolean {
    if (tile.width <= 0f || tile.height <= 0f) return false
    val delta = end - start
    var enters = 0f
    var leaves = 1f
    fun clip(origin: Float, velocity: Float, min: Float, max: Float): Boolean {
        if (velocity == 0f) return origin >= min && origin < max
        val atMin = (min - origin) / velocity
        val atMax = (max - origin) / velocity
        enters = maxOf(enters, minOf(atMin, atMax))
        leaves = minOf(leaves, maxOf(atMin, atMax))
        return enters <= leaves
    }
    return clip(start.x, delta.x, tile.left, tile.right) && clip(start.y, delta.y, tile.top, tile.bottom)
}

internal fun farmSweepSelection(existing: Set<Int>, offered: Map<Int, Rect>, start: Offset, end: Offset): Set<Int> =
    existing + offered.keys.filter { it !in existing && farmSweepHits(start, end, offered.getValue(it)) }

private class SweepLayout {
    var grid: LayoutCoordinates? = null
    val tiles = mutableMapOf<Int, LayoutCoordinates>()

    fun bounds(ids: List<Int>): Map<Int, Rect> {
        val parent = grid?.takeIf { it.isAttached } ?: return emptyMap()
        return buildMap {
            ids.forEach { id ->
                val tile = tiles[id]?.takeIf { it.isAttached } ?: return@forEach
                put(id, parent.localBoundingBoxOf(tile, clipBounds = false))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FarmPlotSweep(
    available: List<FarmPlot>,
    selected: List<Int>,
    enabled: Boolean,
    onSelect: (List<Int>) -> Unit,
    onToggle: (Int) -> Unit,
    emptyLabel: String = "本区没有已翻好的空地。",
    selectLabel: String = "全选可播地块",
    onSweeping: (Boolean) -> Unit = {},
) {
    val ids = remember(available) { available.map(FarmPlot::id) }
    val selectedSet = remember(selected) { selected.toSet() }
    val currentSelection by rememberUpdatedState(selectedSet)
    val commit by rememberUpdatedState(onSelect)
    val notifySweeping by rememberUpdatedState(onSweeping)
    val layout = remember(ids) { SweepLayout() }
    var preview by remember(ids, enabled) { mutableStateOf<Set<Int>?>(null) }
    val displayed = preview ?: selectedSet
    val allSelected = selectedSet.size == ids.size && ids.all(selectedSet::contains)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlyphTextButton(onClick = { onSelect(if (allSelected) emptyList() else ids) },
                enabled = enabled && ids.isNotEmpty() && preview == null) {
                Text(if (allSelected) "取消全选" else selectLabel)
            }
            Text("已选 ${displayed.size} 块", modifier = Modifier.padding(top = 12.dp))
        }
        if (available.isEmpty()) {
            Text(emptyLabel)
        } else {
            Text("点按逐块选；长按后滑过多块可连选。松手只更新选择。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val sweepGesture = if (!enabled) Modifier else Modifier.pointerInput(layout, ids) {
                var previous = Offset.Zero
                var offered = emptyMap<Int, Rect>()
                try {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { start ->
                            previous = start
                            offered = layout.bounds(ids)
                            if (offered.values.any { it.contains(start) }) {
                                preview = farmSweepSelection(currentSelection, offered, start, start)
                                notifySweeping(true)
                            }
                        },
                        onDrag = { change, _ ->
                            preview?.let { old ->
                                val next = farmSweepSelection(old, offered, previous, change.position)
                                if (next != old) preview = next
                            }
                            previous = change.position
                        },
                        onDragEnd = {
                            val final = preview
                            preview = null
                            if (final != null && final != currentSelection) commit(final.toList())
                            notifySweeping(false)
                        },
                        onDragCancel = { preview = null; notifySweeping(false) },
                    )
                } finally {
                    preview = null
                    notifySweeping(false)
                }
            }
            FlowRow(Modifier.fillMaxWidth().then(sweepGesture).onGloballyPositioned { layout.grid = it },
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                available.forEach { plot ->
                    key(plot.id) {
                        val checked = plot.id in displayed
                        FarmSelectableTile(checked, enabled, onClick = { if (preview == null) onToggle(plot.id) },
                            modifier = Modifier.onGloballyPositioned { layout.tiles[plot.id] = it }) {
                            Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (checked) GlyphIcon(Icons.Filled.Check, null, Modifier.size(13.dp),
                                    tint = MaterialTheme.colorScheme.primary)
                                else Spacer(Modifier.size(13.dp))
                                Text("${plot.number} 号")
                            }
                        }
                    }
                }
            }
        }
    }
}
