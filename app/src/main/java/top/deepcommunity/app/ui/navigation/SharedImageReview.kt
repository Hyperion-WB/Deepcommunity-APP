package top.deepcommunity.app.ui.navigation

import android.net.Uri
import java.io.File
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import top.deepcommunity.app.ui.common.QuickImageEditor
import top.deepcommunity.app.ui.common.quickEditedImage
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis

/** No network or posting on composition; accepting invokes the owner route's explicit action. */
@Composable
internal fun SharedImageReview(
    handoff: SharedImageHandoff,
    title: String,
    description: String,
    confirmLabel: String,
    enabled: Boolean,
    accept: (Uri, File?) -> Boolean,
) {
    val context = LocalContext.current
    val selected = handoff.uri
    var ready by remember(handoff.id, selected) { mutableStateOf(false) }
    var failed by remember(handoff.id, selected) { mutableStateOf(false) }
    var editing by remember(handoff.id) { mutableStateOf(false) }
    if (editing) {
        QuickImageEditor(source = selected, onDismiss = { editing = false }) { file ->
            val safe = quickEditedImage(context, file)
            if (safe == null || !handoff.useEdit(safe)) {
                file.delete()
                handoff.editFailed()
            }
            editing = false
        }
        return
    }
    GlassAlertDialog(
        emphasis = ModalGlassEmphasis.Reading,
        onDismissRequest = handoff.consume,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    AsyncImage(
                        model = selected, contentDescription = if (handoff.isEdited) "编辑后的图片" else "待分享的图片",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        onSuccess = { ready = true; failed = false },
                        onError = { ready = false; failed = true }
                    )
                    if (!ready) Text(if (failed) "图片已失效，请从相册重新分享。" else "正在读取图片…")
                }
                if (handoff.isEdited) Text("已编辑 · 只使用当前预览图")
                if (handoff.editApplyFailed) Text("未能保存编辑结果，图片没有发送。请重新编辑或取消。")
                TextButton(enabled = ready && enabled, onClick = { editing = true }) {
                    Text(if (handoff.isEdited) "继续编辑" else "裁剪 / 标注 / 打码")
                }
                Text(description)
            }
        },
        dismissButton = { TextButton(onClick = handoff.consume) { Text("取消分享") } },
        confirmButton = {
            TextButton(enabled = ready && enabled && !handoff.editApplyFailed, onClick = { handoff.confirm(accept) }) { Text(confirmLabel) }
        },
    )
}
