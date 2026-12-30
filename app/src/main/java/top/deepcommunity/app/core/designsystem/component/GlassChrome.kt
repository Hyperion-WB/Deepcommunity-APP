package top.deepcommunity.app.core.designsystem.component

import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.core.designsystem.theme.LocalThemeTransition
import top.deepcommunity.app.core.designsystem.theme.themeChangeBlend

/** Let the native shell submit an entrance frame before starting a heavy body
 * or its requests. Called from a composition effect so dismiss cancels it. */
internal suspend fun awaitGlassShell() {
    withFrameNanos { }
    withFrameNanos { }
}

/** Keep the platform sheet's gesture arbitration, back, scrim, state and IME
 * behavior. Only the bounded surface is custom; never capture pixels behind a window. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlassBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    dragHandle: (@Composable () -> Unit)? = { BottomSheetDefaults.DragHandle() },
    emphasis: ModalGlassEmphasis = ModalGlassEmphasis.Standard,
    sheetGesturesEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .5f
    val body = themedGlassBody(GlassPlane.Sheet, dark)
    val surface = body.copy(alpha = sheetFaceOpacity(dark, body.alpha, emphasis))
    // A Material sheet owns a separate Android window; follow the same frame blend
    // inside its moving, clipped surface rather than covering the scrim.
    val veiledHandle: (@Composable () -> Unit)? = if (dragHandle == null) null else {
        { Box(Modifier.fillMaxWidth().themeChangeBlend(sheet = true), contentAlignment = Alignment.Center) { dragHandle() } }
    }

    // The public modifier is outside Material's vertical anchor modifier. If
    // we paint or clip a full surface there, it stays in the dialog's top
    // coordinate space while the handle and contents slide below it.
    // Let Material paint the moving Surface and draw gloss inside that Surface.
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        sheetGesturesEnabled = sheetGesturesEnabled,
        shape = DeepCorners.Sheet,
        containerColor = surface,
        contentColor = colors.onSurface,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = .34f),
        dragHandle = veiledHandle
    ) {
        Column(
            Modifier.fillMaxWidth().themeChangeBlend(sheet = true)
                .glassFaceLighting(GlassPlane.Sheet, dark, opticalGain = if (dark) .72f else .60f),
            content = content
        )
    }
}

@Composable
internal fun GlassSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    showClear: Boolean = value.isNotEmpty()
) {
    val colors = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    Box(modifier) {
        GlassChassis(Modifier.matchParentSize(), GlassPlane.Search, active = focused)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 15.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Search, null,
                tint = if (focused) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier.size(21.dp))
            BasicTextField(
                value, onValueChange,
                modifier = Modifier.weight(1f).semantics { contentDescription = hint }
                    .onFocusChanged { focused = it.isFocused },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = if (onSearch != null) ImeAction.Search else ImeAction.Done),
                keyboardActions = if (onSearch != null) KeyboardActions(onSearch = { onSearch() }) else KeyboardActions.Default,
                decorationBox = { field ->
                    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        if (value.isEmpty()) Text(hint, color = colors.onSurfaceVariant, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                        field()
                    }
                }
            )
            SearchClearAffordance(showClear) { if (onClear != null) onClear() else onValueChange("") }
        }
    }
}

/** Keep editor width and caret fixed; this fade/scale has no RowScope resize. */
@Composable
private fun SearchClearAffordance(visible: Boolean, onClear: () -> Unit) {
    val motion = LocalThemeTransition.current != null
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(if (motion) 225 else 0, easing = DeepMotion.glide)) +
                scaleIn(tween(if (motion) 255 else 0, easing = DeepMotion.glide), initialScale = if (motion) .88f else 1f),
            exit = fadeOut(tween(if (motion) 190 else 0, easing = DeepMotion.glide)) +
                scaleOut(tween(if (motion) 215 else 0, easing = DeepMotion.glide), targetScale = if (motion) .94f else 1f)
        ) {
            GlyphIconButton(enabled = visible, onClick = onClear, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.Close, "清空搜索", Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun GlassFab(onClick: () -> Unit, content: @Composable () -> Unit) {
    GlassIconButton(onClick = onClick, modifier = Modifier.size(56.dp),
        prominent = true, floating = true, content = content)
}

/** A compact action inside the floating toolbar. Touch bounds don't move while
 * the glass swells or sits above its rail. */
@Composable
internal fun GlassPillAction(
    onClick: () -> Unit,
    enabled: Boolean,
    tinted: Boolean,
    compact: Boolean,
    tapFeedback: Boolean = true,
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val contact = rememberGlassContact(source)
    val pressed by source.collectIsPressedAsState()
    val motion = controlMotionAllowed()
    val lift by animateFloatAsState(if (pressed) 1f else 0f,
        if (motion) DeepMotion.press(pressed) else androidx.compose.animation.core.snap(), label = "pill-lift")
    val glyphMotion = LocalGlyphMotionEnabled.current
    val glyphPress = rememberMicroIconPress(source, enabled)
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    val feedback = LocalHapticFeedback.current
    val brush = DeepTheme.accentBrush
    Box(Modifier.clickable(source, indication = null, enabled = enabled, role = Role.Button) {
        if (tapFeedback) feedback.givePulse(Pulse.Click)
        onClick()
    }) {
        Row(
            Modifier.heightIn(min = 44.dp).graphicsLayer {
                val p = if (glyphMotion) 0f else lift.coerceIn(-.08f, 1f)
                scaleX = 1f + .030f * p
                scaleY = 1f + .075f * p
                translationY = -1.7.dp.toPx() * p
            }.glassAccentSpill(dark, { maxOf(if (tinted) .68f else .39f, lift) }, enabled)
                .clip(CircleShape)
                .then(if (tinted) Modifier.background(brush, alpha = glassOpticProfile(GlassPlane.Action, dark).bodyOpacity)
                    else Modifier.background(themedGlassBody(GlassPlane.Tool, dark)))
                // Keep button text over its accessible ink backing; this light
                // is capped and the vivid surface underneath is still glass.
                .glassPigmentedFace(
                    if (tinted) GlassPigment.Prominent else GlassPigment.Rest,
                    dark, enabled = enabled,
                )
                .glassFaceLighting(if (tinted) GlassPlane.Action else GlassPlane.Tool,
                    dark, tension = { lift })
                .glassContactLight(dark, { contact.value }, { lift })
                .padding(horizontal = if (compact) 11.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) { MicroIconSlot(glyphPress, content) }
    }
}
