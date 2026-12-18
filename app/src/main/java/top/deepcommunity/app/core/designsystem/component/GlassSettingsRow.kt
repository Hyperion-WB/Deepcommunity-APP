package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** One neutral surface and optical rim for independent and grouped settings. */
@Composable
internal fun GlassSettingsSurface(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) = GlassBox(modifier.fillMaxWidth(), shape = DeepCorners.Card, borderWidth = .72.dp, content = content)

@Composable
internal fun GlassSettingsRow(
    title: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    explanation: String? = null,
    value: String? = null,
    enabled: Boolean = true,
    showChevron: Boolean = true,
    onClickLabel: String? = null,
    leading: (@Composable (State<Float>) -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val glyph = rememberMicroIconPress(source, enabled)
    val pressing by source.collectIsPressedAsState()
    val pressure = animateFloatAsState(if (pressing) 1f else 0f, DeepMotion.press(pressing),
        label = "settings-contact")
    val contact = rememberGlassContact(source)
    val dark = DeepTheme.extended.dark
    val haptic = LocalHapticFeedback.current
    GlassSettingsRowContent(
        title = title, icon = icon, explanation = explanation, enabled = enabled, glyph = glyph,
        modifier = modifier
            .clickable(interactionSource = source, indication = null, enabled = enabled,
                role = Role.Button, onClickLabel = onClickLabel) {
                haptic.givePulse(Pulse.Click)
                onClick()
            }
            .glassFaceLighting(GlassPlane.Tool, dark, tension = { pressure.value }, opticalGain = .36f)
            .glassContactLight(dark, { contact.value }, { pressure.value }),
        leading = leading,
        titleTail = value?.takeUnless { showChevron },
    ) {
        if (value != null && showChevron) {
            Text(value, Modifier.widthIn(max = 112.dp), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        if (showChevron) MicroIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
            Modifier.size(17.dp), DeepTheme.extended.textTertiary, glyph)
    }
}

/** Fixed geometry and one contrast hierarchy. Large text wraps in the content
 * column; the trailing switch/chevron keeps its original touch area. */
@Composable
internal fun GlassSettingsRowContent(
    title: String,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    explanation: String? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    glyph: State<Float> = IdleGlyphSignal,
    leading: (@Composable (State<Float>) -> Unit)? = null,
    titleTail: String? = null,
    switchOwnsLabel: Boolean = false,
    trailing: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val dark = DeepTheme.extended.dark
    Row(
        modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null || leading != null) {
            GlassBox(Modifier.size(32.dp).glassAccentSpill(dark,
                { maxOf(if (selected) .57f else 0f, glyphTouchBloom(glyph.value)) }, enabled),
                shape = DeepCorners.Media, backgroundColor = themedGlassBody(GlassPlane.Tool, dark),
                borderWidth = .62.dp) {
                Box(Modifier.align(Alignment.Center), contentAlignment = Alignment.Center) {
                    if (leading != null) leading(glyph)
                    else if (icon != null) MicroIcon(icon, null, Modifier.size(17.dp),
                        if (enabled) colors.primary else DeepTheme.extended.textTertiary, glyph, selected = selected)
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, if (switchOwnsLabel) Modifier.clearAndSetSemantics { } else Modifier,
                style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            if (!explanation.isNullOrBlank()) Text(explanation,
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            if (titleTail != null) Text(titleTail, style = MaterialTheme.typography.bodySmall,
                color = colors.primary, fontWeight = FontWeight.Medium)
        }
        trailing()
    }
}

/** Theme sample refracts its highlight instead of tinting the whole row. */
@Composable
internal fun AccentPreviewLens(brush: Brush, glyph: State<Float>, modifier: Modifier) {
    val lens = remember { Path() }
    Canvas(modifier) {
        val u = size.minDimension / 20f
        if (u <= 0f) return@Canvas
        val p = glyphTouchBloom(glyph.value)
        val cx = center.x
        val cy = center.y
        lens.reset()
        lens.moveTo(cx, cy - 7f * u)
        lens.cubicTo(cx + (4.2f + p) * u, cy - (7f + p) * u,
            cx + (7f + p) * u, cy - 3.6f * u, cx + (7f + p) * u, cy)
        lens.cubicTo(cx + 7.2f * u, cy + (3.9f + p) * u,
            cx + 4f * u, cy + (7f - p) * u, cx, cy + (7f - p) * u)
        lens.cubicTo(cx - 4.3f * u, cy + (7f + p) * u, cx - (7f - .6f * p) * u,
            cy + 4.0f * u, cx - (7f - .6f * p) * u, cy)
        lens.cubicTo(cx - 7f * u, cy - 4.2f * u, cx - 4.4f * u, cy - 7f * u, cx, cy - 7f * u)
        lens.close()
        clipPath(lens) {
            drawRect(brush)
            drawCircle(Color.White, (1.1f + .5f * p) * u,
                center + Offset((-2.8f + 4.9f * p) * u, (-2.6f - .8f * p) * u), alpha = .65f)
        }
    }
}
