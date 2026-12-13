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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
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

/** One optical surface behind all three native composers. The comment page
 * can supply a sample; chat uses the same local light field without replaying
 * its list, which is laid out above the input rather than underneath it. */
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
    attached: Boolean = false,
    backdrop: DockBackdrop? = null
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val ready = composerCanSend(text, attached, uploading, sending)
    var editing by remember { mutableStateOf(false) }
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    fun tap() = haptic.givePulse(Pulse.Click)
    fun send() {
        if (ready) {
            tap()
            onSend()
        }
    }

    BackHandler(enabled = panelOpen) { onPanelChange(false) }
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
            GlassChassis(Modifier.matchParentSize(), GlassPlane.Composer, backdrop, navInset + 8.dp,
                active = editing || panelOpen)
            Row(
                Modifier.fillMaxWidth().zIndex(1f).padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ComposerAction(
                    onClick = {
                        tap()
                        // An explicit switch to stickers replaces the IME, never the draft.
                        if (!panelOpen && editing) focus.clearFocus()
                        onPanelChange(!panelOpen)
                    },
                    modifier = Modifier.semantics {
                        stateDescription = if (panelOpen) "已展开" else "已收起"
                    }
                ) {
                    Box(Modifier.size(36.dp).background(
                        if (panelOpen) colors.primary.copy(alpha = .13f) else Color.Transparent, CircleShape
                    ), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Mood, "表情面板", tint = colors.primary, modifier = Modifier.size(23.dp))
                    }
                }
                ComposerAction(
                    onClick = { tap(); onAttach() },
                    enabled = !uploading && !sending
                ) {
                    if (uploading) {
                        CircularProgressIndicator(Modifier.size(20.dp).semantics { contentDescription = "正在上传图片" },
                            strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Image, "选择图片", tint = if (sending) colors.onSurfaceVariant else colors.primary, modifier = Modifier.size(22.dp))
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
                            if (!editing && it.isFocused) haptic.givePulse(Pulse.Tick)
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
                ComposerAction(onClick = { send() }, enabled = ready) {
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
}

/** Stable accessible hit box, free-floating artwork. Material IconButton
 * clips its children to a state layer; here only the 38dp face has a shape. */
@Composable
private fun ComposerAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val lift by animateFloatAsState(if (pressed && enabled) 1f else 0f,
        tween(if (pressed) 80 else 155), label = "composer-action-lift")
    val colors = MaterialTheme.colorScheme
    val glass = remember(colors.surface, colors.primary) {
        Brush.verticalGradient(listOf(colors.surface, colors.primary.copy(alpha = .095f), colors.surface))
    }
    Box(modifier.size(48.dp).clickable(
        interactionSource = interactions, indication = null, enabled = enabled,
        role = Role.Button, onClick = onClick
    ), contentAlignment = Alignment.Center) {
        Box(Modifier.size(38.dp).graphicsLayer {
            scaleX = 1f + .25f * lift
            scaleY = scaleX
            translationY = -7.dp.toPx() * lift
            shadowElevation = 7.dp.toPx() * lift
            shape = CircleShape
            clip = false
        }, contentAlignment = Alignment.Center) {
            Box(Modifier.matchParentSize().graphicsLayer { alpha = lift }
                .background(glass, CircleShape)
                .border(.9.dp, Color.White.copy(alpha = .8f), CircleShape))
            content()
            if (focused) Box(Modifier.matchParentSize().border(1.5.dp, colors.primary, CircleShape))
        }
    }
}
