package top.deepcommunity.app.ui.chat

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.GlyphOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
internal fun ArtistReferenceDialog(viewModel: ChatViewModel, onDismiss: () -> Unit) {
    var source by remember { mutableStateOf<Uri?>(null) }
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope=rememberCoroutineScope()
    val choose=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (!busy && it != null) { source=it; error=null }
    }
    GlassAlertDialog(onDismissRequest={if(!busy) onDismiss()},title={Text("以图生图")},
        text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("确认提交后，参考图和修改要求才会发送给画师。", style = MaterialTheme.typography.bodyMedium)
            Text("PNG、JPEG 或 WebP · 最大 8 MB", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            source?.let { AsyncImage(model=it,contentDescription="参考图预览",modifier=Modifier.fillMaxWidth().height(136.dp).clip(MaterialTheme.shapes.medium),contentScale=ContentScale.Fit) }
            OutlinedButton(modifier=Modifier.fillMaxWidth().heightIn(min=44.dp),enabled=!busy,onClick={choose.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))}) {
                Text(if(source==null) "选择参考图" else "换一张参考图")
            }
            OutlinedTextField(value=prompt,onValueChange={if(it.length<=400) prompt=it},enabled=!busy,
                label={Text("希望怎么修改？")},placeholder={Text("例如变成像素风")},modifier=Modifier.fillMaxWidth(),maxLines=3,
                supportingText={Text("${prompt.length} / 400")})
            error?.let { Text(it,modifier=Modifier.semantics { liveRegion = LiveRegionMode.Polite },color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall) }
        }},
        confirmButton={TextButton(enabled=!busy && source!=null && prompt.isNotBlank(),onClick={
            val picked=source ?: return@TextButton
            busy=true;error=null
            scope.launch { val failure=viewModel.submitArtistReference(picked,prompt);busy=false;if(failure==null) onDismiss() else error=failure }
        }) { Text(if(busy) "正在提交…" else "提交绘制") }},
        dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text("取消")}})
}
