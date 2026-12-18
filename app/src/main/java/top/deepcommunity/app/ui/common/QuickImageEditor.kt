package top.deepcommunity.app.ui.common

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.GlassBox
import java.io.File
import kotlin.math.roundToInt

private enum class EditTool(val label: String) { Crop("裁剪"), Oval("圈画"), Redact("遮挡") }
private val emptyPhotoPlan = QuickImageEditPlan(null, emptyList())
private const val markLimit = 40

/** Only '应用编辑' exports a copy. No operation here sends or modifies the original. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickImageEditor(source: Uri, onDismiss: () -> Unit, onEdited: (File) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val deliver by rememberUpdatedState(onEdited)
    var bitmap by remember(source) { mutableStateOf<Bitmap?>(null) }
    var decodeFailed by remember(source) { mutableStateOf(false) }
    var exporting by remember(source) { mutableStateOf(false) }
    var exportFailed by remember(source) { mutableStateOf(false) }
    var tool by remember(source) { mutableStateOf(EditTool.Crop) }
    var history by remember(source) { mutableStateOf(listOf(emptyPhotoPlan)) }
    val plan = history.last()
    LaunchedEffect(source) {
        try {
            bitmap = QuickImageEditEngine.decode(context, source)
            decodeFailed = bitmap == null
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { decodeFailed = true }
    }
    fun commit(rect: QuickImageRect) {
        val now = history.last()
        val next = when (tool) {
            EditTool.Crop -> now.copy(crop = rect)
            EditTool.Oval, EditTool.Redact -> {
                if (now.marks.size >= markLimit) return
                now.copy(marks = now.marks + QuickImageMark(rect,
                    if (tool == EditTool.Oval) QuickImageMarkKind.Oval else QuickImageMarkKind.Redact))
            }
        }
        if (next != now) history = (history + next).takeLast(markLimit + 4)
        exportFailed = false
    }
    Dialog(onDismissRequest = { if (!exporting) onDismiss() }, properties = DialogProperties(
        usePlatformDefaultWidth = false, dismissOnBackPress = !exporting, dismissOnClickOutside = false
    )) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
            .safeDrawingPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassBox(shape = RoundedCornerShape(24.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = !exporting, onClick = onDismiss) { Text("取消") }
                    Text("编辑图片", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(enabled = bitmap != null && plan != emptyPhotoPlan && !exporting, onClick = {
                        val image = bitmap ?: return@TextButton
                        exporting = true
                        exportFailed = false
                        scope.launch {
                            var output: File? = null
                            try {
                                val edited = QuickImageEditEngine.export(context, image, plan)
                                output = edited
                                deliver(edited)
                                output = null
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { exportFailed = true }
                            finally { output?.delete(); exporting = false }
                        }
                    }) { Text(if (exporting) "正在处理…" else "应用编辑") }
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xff19191c), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center) {
                val image = bitmap
                if (image == null) Text(if (decodeFailed) "无法打开图片，请返回重选。" else "正在读取图片…", color = Color.White)
                else EditCanvas(image, tool, plan, !exporting, ::commit)
            }
            GlassBox(shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        EditTool.entries.forEach { item ->
                            TextButton(enabled = !exporting, modifier = Modifier.semantics { selected = tool == item },
                                onClick = { tool = item }) {
                                Text(item.label, color = if (item == tool) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        TextButton(enabled = history.size > 1 && !exporting, onClick = {
                            history = history.dropLast(1); exportFailed = false
                        }) { Text("撤销") }
                        TextButton(enabled = plan != emptyPhotoPlan && !exporting, onClick = {
                            history = listOf(emptyPhotoPlan); exportFailed = false
                        }) { Text("重置") }
                    }
                    Text(when {
                        exportFailed -> "未能保存编辑，原图未改动。请重试。"
                        tool != EditTool.Crop && plan.marks.size >= markLimit -> "已达标记上限，可以撤销或重置。"
                        tool == EditTool.Crop -> "在图片上拖出要保留的区域。"
                        tool == EditTool.Oval -> "拖动圈出想强调的位置。"
                        else -> "拖出实心遮挡区域。应用后，发送的是遮挡后的副本。"
                    }, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun EditCanvas(bitmap: Bitmap, tool: EditTool, plan: QuickImageEditPlan, enabled: Boolean,
    commit: (QuickImageRect) -> Unit) {
    val pixels = remember(bitmap) { bitmap.asImageBitmap() }
    val currentCommit by rememberUpdatedState(commit)
    var pending by remember(bitmap, tool) { mutableStateOf<QuickImageRect?>(null) }
    Canvas(Modifier.fillMaxSize().semantics {
        contentDescription = "图片编辑画布，当前工具：${tool.label}"
        if (enabled && tool != EditTool.Redact) customActions = listOf(CustomAccessibilityAction(
            if (tool == EditTool.Crop) "保留图片中央区域" else "圈出图片中央区域"
        ) {
            currentCommit(QuickImageRect(.15f, .15f, .85f, .85f)); true
        })
    }.pointerInput(bitmap, tool, enabled) {
        if (!enabled) return@pointerInput
        var fitted = Rect.Zero
        var anchor: Offset? = null
        detectDragGestures(
            onDragStart = { point ->
                fitted = editPhotoFit(Size(size.width.toFloat(), size.height.toFloat()), bitmap.width, bitmap.height)
                anchor = point.takeIf { fitted.contains(it) }
            },
            onDragCancel = { pending = null; anchor = null },
            onDragEnd = { pending?.let(currentCommit); pending = null; anchor = null },
            onDrag = { change, _ ->
                val start = anchor
                if (start != null) {
                    change.consume()
                    val candidate = normalizeEditPhotoRect(fitted, start, change.position)
                    pending = candidate?.takeIf { (it.right - it.left) * fitted.width >= 8.dp.toPx() &&
                        (it.bottom - it.top) * fitted.height >= 8.dp.toPx() }
                }
            }
        )
    }) {
        val fit = editPhotoFit(size, bitmap.width, bitmap.height)
        if (fit.isEmpty) return@Canvas
        drawImage(pixels, dstOffset = IntOffset(fit.left.roundToInt(), fit.top.roundToInt()),
            dstSize = IntSize(fit.width.roundToInt().coerceAtLeast(1), fit.height.roundToInt().coerceAtLeast(1)))
        fun place(r: QuickImageRect) = Rect(fit.left + fit.width * r.left, fit.top + fit.height * r.top,
            fit.left + fit.width * r.right, fit.top + fit.height * r.bottom)
        fun mark(mark: QuickImageMark) {
            val r = place(mark.rect)
            when (mark.kind) {
                QuickImageMarkKind.Redact -> drawRect(Color.Black, r.topLeft, r.size)
                QuickImageMarkKind.Oval -> drawOval(Color(0xffff5a6f), r.topLeft, r.size,
                    style = Stroke((minOf(bitmap.width, bitmap.height) * .007f).coerceAtLeast(2f) * fit.width / bitmap.width))
            }
        }
        val live = pending
        clipRect(fit.left, fit.top, fit.right, fit.bottom) {
            // Show the same compositing order as the export: masks cover
            // annotation strokes as well as the source pixels.
            plan.marks.filter { it.kind == QuickImageMarkKind.Oval }.forEach { mark(it) }
            if (live != null && tool == EditTool.Oval) mark(QuickImageMark(live, QuickImageMarkKind.Oval))
            plan.marks.filter { it.kind == QuickImageMarkKind.Redact }.forEach { mark(it) }
            if (live != null && tool == EditTool.Redact) mark(QuickImageMark(live, QuickImageMarkKind.Redact))
        }
        val crop = if (tool == EditTool.Crop) live ?: plan.crop else plan.crop
        crop?.let { value ->
            val r = place(value)
            val shade = Color.Black.copy(alpha = .56f)
            drawRect(shade, fit.topLeft, Size(fit.width, r.top - fit.top))
            drawRect(shade, Offset(fit.left, r.bottom), Size(fit.width, fit.bottom - r.bottom))
            drawRect(shade, Offset(fit.left, r.top), Size(r.left - fit.left, r.height))
            drawRect(shade, Offset(r.right, r.top), Size(fit.right - r.right, r.height))
            drawRect(Color.White, r.topLeft, r.size, style = Stroke(1.5.dp.toPx()))
        }
    }
}

internal fun editPhotoFit(canvas: Size, width: Int, height: Int): Rect {
    if (width <= 0 || height <= 0 || canvas.width <= 0f || canvas.height <= 0f) return Rect.Zero
    val scale = minOf(canvas.width / width, canvas.height / height)
    val w = width * scale
    val h = height * scale
    return Rect((canvas.width - w) * .5f, (canvas.height - h) * .5f,
        (canvas.width + w) * .5f, (canvas.height + h) * .5f)
}

internal fun normalizeEditPhotoRect(fit: Rect, from: Offset, to: Offset): QuickImageRect? {
    if (fit.isEmpty) return null
    fun x(p: Offset) = ((p.x - fit.left) / fit.width).coerceIn(0f, 1f)
    fun y(p: Offset) = ((p.y - fit.top) / fit.height).coerceIn(0f, 1f)
    val left = minOf(x(from), x(to)); val right = maxOf(x(from), x(to))
    val top = minOf(y(from), y(to)); val bottom = maxOf(y(from), y(to))
    return if (right > left && bottom > top) QuickImageRect(left, top, right, bottom) else null
}
