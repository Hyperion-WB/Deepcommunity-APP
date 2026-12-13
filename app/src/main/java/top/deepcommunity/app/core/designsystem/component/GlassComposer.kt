package top.deepcommunity.app.core.designsystem.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.composerCanSend
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** One small, static glass surface. No capture of the list, second text-field outline or blur. */
@Composable
internal fun GlassComposer(
    text: String,
    onTextChange: (String) -> Unit,
    hint: String,
    panelOpen: Boolean,
    onPanelChange: (Boolean) -> Unit,
    onAttach: () -> Unit,
    uploading: Boolean,
    sending: Boolean,
    onSend: () -> Unit,
    attached: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .5f
    val haptic = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val ready = composerCanSend(text, attached, uploading, sending)
    var editing by remember { mutableStateOf(false) }
    val shape = remember { RoundedCornerShape(28.dp) }
    val glass = remember(dark) {
        if (dark) Brush.verticalGradient(listOf(Color(0xF4323232), Color(0xF0212121), Color(0xF0262626)))
        else Brush.verticalGradient(listOf(Color(0xFCFFFFFF), Color(0xF2FFFFFF), Color(0xF4F8F8F8)))
    }
    val edge = remember(dark, editing) {
        val top = if (dark) Color.White.copy(alpha = if (editing) .36f else .22f) else Color.White
        val bottom = colors.onSurface.copy(alpha = if (editing) .17f else .08f)
        Brush.verticalGradient(listOf(top, bottom, bottom))
    }
    fun tap() = haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    fun send() {
        if (ready) {
            tap()
            onSend()
        }
    }

    BackHandler(enabled = panelOpen) { onPanelChange(false) }
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier.widthIn(max = 720.dp).fillMaxWidth()
                .shadow(5.dp, shape, clip = false, ambientColor = Color(0x25000000), spotColor = Color(0x30000000))
                .clip(shape).background(glass).border(.7.dp, edge, shape)
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    tap()
                    // An explicit switch to stickers replaces the IME, never the draft.
                    if (!panelOpen && editing) focus.clearFocus()
                    onPanelChange(!panelOpen)
                },
                modifier = Modifier.size(48.dp).semantics {
                    stateDescription = if (panelOpen) "已展开" else "已收起"
                }
            ) {
                Box(Modifier.size(36.dp).background(
                    if (panelOpen) colors.onSurface.copy(alpha = .1f) else Color.Transparent, CircleShape
                ), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Mood, "表情面板", tint = colors.onSurfaceVariant, modifier = Modifier.size(23.dp))
                }
            }
            IconButton(
                onClick = { tap(); onAttach() },
                enabled = !uploading && !sending,
                modifier = Modifier.size(48.dp)
            ) {
                if (uploading) {
                    CircularProgressIndicator(Modifier.size(20.dp).semantics { contentDescription = "正在上传图片" },
                        strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Image, "选择图片", tint = colors.onSurfaceVariant, modifier = Modifier.size(22.dp))
                }
            }
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(colors.primary),
                maxLines = 3,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .semantics { contentDescription = hint }
                    .onFocusChanged {
                        editing = it.isFocused
                        if (it.isFocused && panelOpen) onPanelChange(false)
                    }
                    .onPreviewKeyEvent { event ->
                        // Plain Enter remains a newline. One key-up per chord avoids key-repeat sends.
                        val shortcut = event.key == Key.Enter && (event.isCtrlPressed || event.isMetaPressed)
                        if (shortcut && event.type == KeyEventType.KeyUp) send()
                        shortcut
                    },
                decorationBox = { field ->
                    Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) Text(hint, fontSize = 14.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, color = DeepTheme.extended.textTertiary)
                        field()
                    }
                }
            )
            val fill by animateColorAsState(
                if (ready) colors.primary else colors.onSurface.copy(alpha = .08f), tween(150), label = "composer-fill"
            )
            val lift by animateFloatAsState(if (ready) 1f else .92f, DeepMotion.snappy(), label = "composer-send")
            IconButton(onClick = { send() }, enabled = ready, modifier = Modifier.size(48.dp)) {
                // Only the artwork scales. The hit target is a stable 48dp.
                Box(Modifier.size(38.dp).graphicsLayer { scaleX = lift; scaleY = lift }.background(fill, CircleShape),
                    contentAlignment = Alignment.Center) {
                    if (sending) CircularProgressIndicator(
                        Modifier.size(18.dp).semantics { contentDescription = "正在发送" }, strokeWidth = 2.dp
                    ) else Icon(Icons.AutoMirrored.Filled.Send, "发送", Modifier.size(19.dp),
                        tint = if (ready) colors.onPrimary else DeepTheme.extended.textTertiary)
                }
            }
        }
    }
}
