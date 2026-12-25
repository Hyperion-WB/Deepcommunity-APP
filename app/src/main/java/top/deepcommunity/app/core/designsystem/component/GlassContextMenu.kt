package top.deepcommunity.app.core.designsystem.component

import android.app.ActivityManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.LocalThemeTransition

private val MenuShape = RoundedCornerShape(22.dp)

/** Upgrade the material, not the native Popup positioning and focus contract.
 * It can still flip above the anchor, scroll in the remaining space by the
 * keyboard, close on Back/outside touch and restore focus to the anchor.
 */
@Composable
internal fun GlassContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .5f
    val shell = themedGlassBody(GlassPlane.Panel, dark).copy(alpha = if (dark) .92f else .91f)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier.widthIn(min = 172.dp, max = 240.dp)
            .semantics { paneTitle = title }
            .glassFaceLighting(GlassPlane.Panel, dark, opticalGain = .80f)
            .contextRim(dark, MenuShape),
        offset = DpOffset(0.dp, 5.dp),
        properties = PopupProperties(focusable = true),
        shape = MenuShape,
        containerColor = shell,
        tonalElevation = 0.dp,
        shadowElevation = 9.dp,
        border = BorderStroke(.75.dp, colors.onSurface.copy(alpha = if (dark) .19f else .13f))
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 15.dp, end = 15.dp, top = 5.dp, bottom = 7.dp)
                .semantics { heading() }
        )
        content()
    }
}

/** The chat Popup is a separate window. Render Kyant's actual directional rim
 * only on the opened surface, without pretending it can sample live chat
 * pixels or allocating a glass layer on each message. */
private fun Modifier.contextRim(dark: Boolean, shape: Shape): Modifier = composed {
    val context = LocalContext.current
    val view = LocalView.current
    val useOptics = remember(context, view) {
        Build.VERSION.SDK_INT >= 33 && view.isHardwareAccelerated &&
            context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == false &&
            context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == false
    }
    if (!useOptics) Modifier else {
        val edge = remember(dark) {
            Highlight(
                width = .8.dp,
                blurRadius = .35.dp,
                alpha = if (dark) .68f else .86f,
                style = HighlightStyle.Default(intensity = if (dark) .69f else .86f, angle = 118f, falloff = 1.45f)
            )
        }
        Modifier.drawBackdrop(
            backdrop = emptyBackdrop(),
            shape = { shape },
            effects = {},
            highlight = { edge },
            shadow = null
        )
    }
}

/** Keep Material's menu item semantics, native key handling and touch target.
 * Neutral ink and a compact icon tray replace the stock tinted row artwork. */
@Composable
internal fun GlassContextAction(
    text: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    destructive: Boolean = false,
    separate: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .5f
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val glyphPress = rememberMicroIconPress(interaction)
    val motion = LocalThemeTransition.current != null
    val active = animateFloatAsState(
        targetValue = if (pressed || focused) 1f else 0f,
        animationSpec = tween(if (!motion) 0 else if (pressed) 145 else 225, easing = DeepMotion.glide),
        label = "glass-menu-selection"
    )
    val ink = if (destructive) colors.error else colors.onSurface
    val neutral = if (dark) Color.White else Color.Black
    if (separate) {
        Box(
            Modifier.padding(horizontal = 14.dp, vertical = 4.dp).fillMaxWidth().height(1.dp)
                .background(neutral.copy(alpha = if (dark) .14f else .09f))
        )
    }
    DropdownMenuItem(
        text = { Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) },
        leadingIcon = {
            Box(
                Modifier.size(30.dp).clearAndSetSemantics { }.background(
                    (if (destructive) colors.error else neutral).copy(alpha = if (dark) .11f else .065f),
                    CircleShape
                ),
                contentAlignment = Alignment.Center
            ) { MicroIconSlot(glyphPress, icon) }
        },
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 6.dp).clip(DeepCorners.Control)
            .drawBehind {
                // A highlight is only paint; keep menu measurement and item
                // content completely out of the per-frame press state.
                drawRect((if (destructive) colors.error else neutral).copy(
                    alpha = active.value * if (dark) .16f else .085f
                ))
            },
        contentPadding = PaddingValues(horizontal = 8.dp),
        colors = MenuDefaults.itemColors(textColor = ink, leadingIconColor = ink),
        interactionSource = interaction
    )
}
