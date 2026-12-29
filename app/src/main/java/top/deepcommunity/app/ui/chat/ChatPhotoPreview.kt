package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import top.deepcommunity.app.ui.common.QuickEditedImage
import top.deepcommunity.app.ui.common.QuickImageEditor
import top.deepcommunity.app.ui.common.quickEditedImage
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.readableGlassPanelColor
import top.deepcommunity.app.core.designsystem.theme.DeepCorners

private enum class PhotoPreviewState { Loading, Ready, Unavailable }

@Composable
internal fun ChatPhotoPreview(
    draft: ChatPhotoDraft,
    quotaHint: String? = null,
    replyName: String?,
    sending: Boolean,
    onCaptionChange: (String) -> Unit,
    onChooseAnother: () -> Unit,
    onRemove: () -> Unit,
    onApplyEdit: (QuickEditedImage) -> Boolean,
    onEditRejected: () -> Unit,
    onSend: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var editing by remember(draft.source) { mutableStateOf(false) }
    if (editing && !sending) {
        QuickImageEditor(source = draft.source, onDismiss = { editing = false }) { file ->
            val safe = quickEditedImage(context, file)
            if (safe == null || !onApplyEdit(safe)) {
                file.delete()
                onEditRejected()
            }
            editing = false
        }
        return
    }
    var state by remember(draft.source) { mutableStateOf(PhotoPreviewState.Loading) }
    val image = remember(context, draft.source) {
        ImageRequest.Builder(context)
            .data(draft.source)
            .diskCachePolicy(CachePolicy.DISABLED)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .crossfade(false)
            .build()
    }
    val count = photoCaptionLength(draft.caption)
    val invalidCaption = count > CHAT_PHOTO_CAPTION_MAX
    val canSend = !draft.editApplyFailed && (state == PhotoPreviewState.Ready || draft.readyUploadPath != null)
    Dialog(
        onDismissRequest = { if (!sending) onRemove() },
        properties = DialogProperties(
            dismissOnBackPress = !sending,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        BoxWithConstraints(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            .widthIn(max = 510.dp).fillMaxWidth()) {
            val previewHeight = (maxHeight * .36f).coerceIn(76.dp, 248.dp)
            GlassBox(shape = DeepCorners.Panel, elevation = 16.dp,
                backgroundColor = readableGlassPanelColor()) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("发送图片", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.semantics { heading() })
                            Text(quotaHint ?: "先预览，再发送", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                        }
                        GlassIconButton(onClick = onRemove, enabled = !sending) {
                            Icon(Icons.Outlined.Close, contentDescription = "移除图片并返回",
                                modifier = Modifier.size(20.dp))
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(previewHeight).clip(DeepCorners.Card)
                                .background(colors.onSurface.copy(alpha = .055f)),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = image, contentDescription = "待发送的图片",
                                contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
                                onSuccess = { state = PhotoPreviewState.Ready },
                                onError = { state = PhotoPreviewState.Unavailable }
                            )
                            when (state) {
                                PhotoPreviewState.Loading -> GlassWaitingMark(
                                    Modifier.size(22.dp).semantics { contentDescription = "正在打开图片" }, strokeWidth = 2.dp
                                )
                                PhotoPreviewState.Unavailable -> Column(
                                    Modifier.padding(8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(22.dp))
                                    Text("暂时无法预览，请换一张", textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                                PhotoPreviewState.Ready -> Unit
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(start = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (draft.ownedEditFile != null) "已编辑，只发送预览图" else "裁剪 · 圈画 · 实心打码",
                                Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant)
                            GlyphTextButton(enabled = state == PhotoPreviewState.Ready && !sending,
                                onClick = { editing = true }) {
                                Text(if (draft.ownedEditFile != null) "继续编辑" else "编辑图片")
                            }
                        }
                        replyName?.takeIf { it.isNotBlank() }?.let {
                            Text("回复 $it", Modifier.padding(start = 7.dp), color = colors.primary,
                                style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        GlassBox(shape = DeepCorners.Control) {
                            BasicTextField(
                                value = draft.caption,
                                onValueChange = onCaptionChange,
                                enabled = !sending,
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(10.dp)
                                    .semantics { contentDescription = "图片说明，可选" },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                                cursorBrush = SolidColor(colors.primary),
                                decorationBox = { field ->
                                    Box {
                                        if (draft.caption.isEmpty()) Text("添加说明（可选）", color = colors.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodyMedium)
                                        field()
                                    }
                                }
                            )
                        }
                        val notice = if (draft.editApplyFailed) "未能保存编辑结果，图片没有发送。请重新编辑或换图。"
                            else draft.error ?: if (invalidCaption) "说明过长，请缩短后发送" else null
                        if (notice != null) Text(
                            notice, color = colors.error, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 7.dp).semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeepButton("换一张", onChooseAnother, modifier = Modifier.weight(1f),
                            enabled = !sending, isPrimary = false, height = 46.dp)
                        DeepButton(if (sending) "正在处理图片" else "确认发送", onSend,
                            modifier = Modifier.weight(1f), enabled = canSend && !invalidCaption,
                            isLoading = sending, height = 46.dp)
                    }
                }
            }
        }
    }
}
