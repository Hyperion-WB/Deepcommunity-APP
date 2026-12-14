package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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

/** Keep the platform sheet's gesture arbitration, back, scrim, state and IME
 * behavior. Only the bounded surface is custom; never capture pixels behind a window. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlassBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    dragHandle: (@Composable () -> Unit)? = { BottomSheetDefaults.DragHandle() },
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .5f
    val surface = if (dark) Color(0xF2212126) else Color(0xF4FAFAFC)
    val insideLight = remember(dark) {
        Modifier.drawWithCache {
            val lift = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = if (dark) .18f else .65f), Color.Transparent),
                center = Offset(size.width * .24f, -28.dp.toPx()),
                radius = 154.dp.toPx()
            )
            onDrawBehind { drawRect(lift) }
        }
    }

    // The public modifier is outside Material's vertical anchor modifier. If
    // we paint or clip a full surface there, it stays in the dialog's top
    // coordinate space while the handle and contents slide below it.
    // Let Material paint the moving Surface and draw gloss inside that Surface.
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = surface,
        contentColor = colors.onSurface,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = .34f),
        dragHandle = dragHandle
    ) {
        Column(Modifier.fillMaxWidth().then(insideLight), content = content)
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
            if (showClear) GlassIconButton(onClick = { if (onClear != null) onClear() else onValueChange("") }) {
                Icon(Icons.Outlined.Close, "清空搜索", Modifier.size(18.dp))
            } else Box(Modifier.size(14.dp))
        }
    }
}

@Composable
internal fun GlassFab(onClick: () -> Unit, content: @Composable () -> Unit) {
    GlassIconButton(onClick = onClick, modifier = Modifier.size(56.dp),
        prominent = true, content = content)
}

/** A compact action inside the floating toolbar. Touch bounds don't move while
 * the glass swells or sits above its rail. */
@Composable
internal fun GlassPillAction(
    onClick: () -> Unit,
    enabled: Boolean,
    tinted: Boolean,
    compact: Boolean,
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val lift by animateFloatAsState(if (pressed) 1f else 0f, DeepMotion.press(pressed), label = "pill-lift")
    val colors = MaterialTheme.colorScheme
    val feedback = LocalHapticFeedback.current
    val brush = DeepTheme.accentBrush
    Box(Modifier.clickable(source, indication = null, enabled = enabled, role = Role.Button) {
        feedback.givePulse(Pulse.Click)
        onClick()
    }) {
        Row(
            Modifier.heightIn(min = 44.dp).graphicsLayer {
                val p = lift.coerceIn(-.08f, 1f)
                scaleX = 1f + .04f * p
                scaleY = 1f + .11f * p
                translationY = -2.dp.toPx() * p
            }.clip(CircleShape)
                .then(if (tinted) Modifier.background(brush, alpha = .98f)
                    else Modifier.background(colors.primary.copy(alpha = .09f)))
                .drawWithCache {
                    val gloss = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = .24f), Color.Transparent),
                        center = Offset(size.width * .27f, -size.height * .35f),
                        radius = size.height * 1.20f
                    )
                    onDrawBehind { drawRect(gloss, alpha = .55f + .42f * lift.coerceIn(0f, 1f)) }
                }.padding(horizontal = if (compact) 11.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) { content() }
    }
}
