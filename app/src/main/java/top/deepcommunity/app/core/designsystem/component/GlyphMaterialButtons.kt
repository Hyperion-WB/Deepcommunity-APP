package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.FilledTonalButton as MaterialFilledTonalButton
import androidx.compose.material3.IconButton as MaterialIconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedButton as MaterialOutlinedButton
import androidx.compose.material3.TextButton as MaterialTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled

/** Reuse Material input semantics and ripple; paint-only tactile motion is separate from the optional glyph setting. */
@Composable
private fun glyphButtonSource(
    source: MutableInteractionSource?,
    enabled: Boolean,
): MutableInteractionSource? {
    if (source != null || !enabled || (!LocalGlyphMotionEnabled.current && !controlMotionAllowed())) return source
    return remember { MutableInteractionSource() }
}

@Composable
private fun Modifier.glyphButtonFace(source: MutableInteractionSource?, enabled: Boolean, style: ControlFaceStyle): Modifier {
    val allowed = controlMotionAllowed()
    if (!allowed || !enabled || source == null) return this
    return controlFaceFeedback(rememberControlPressure(source, enabled, allowed), style, allowed)
}
// The material Surface retains the original colors, contrast, ripple and
// clickable geometry. A narrow draw-only shoulder adds optical depth without
// re-rendering lists or introducing a per-button backdrop.
@Composable
private fun Modifier.glyphMaterialOptics(shape: Shape, enabled: Boolean): Modifier {
    if (!enabled || shape != DeepCorners.Control) return this
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    return glassDepthEdges(dark, refracted = false, corner = DeepCorners.ControlRadius,
        tension = { 0f }, strength = if (dark) .62f else .53f)
}

@Composable
internal fun GlyphButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = DeepCorners.Control,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = glyphButtonSource(interactionSource, enabled)
    val glyph = if (source != null) rememberMicroIconPress(source, enabled) else IdleGlyphSignal
    MaterialButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).glyphButtonFace(source, enabled, ControlFaceStyle.Filled)
            .glyphMaterialOptics(shape, enabled),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = source,
        content = { CompositionLocalProvider(LocalGlyphSignal provides glyph) { content() } },
    )
}

@Composable
internal fun GlyphTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = DeepCorners.Control,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = glyphButtonSource(interactionSource, enabled)
    val glyph = if (source != null) rememberMicroIconPress(source, enabled) else IdleGlyphSignal
    MaterialTextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).glyphButtonFace(source, enabled, ControlFaceStyle.Text),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = source,
        content = { CompositionLocalProvider(LocalGlyphSignal provides glyph) { content() } },
    )
}

@Composable
internal fun GlyphOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = DeepCorners.Control,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = glyphButtonSource(interactionSource, enabled)
    val glyph = if (source != null) rememberMicroIconPress(source, enabled) else IdleGlyphSignal
    MaterialOutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).glyphButtonFace(source, enabled, ControlFaceStyle.Outline),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = source,
        content = { CompositionLocalProvider(LocalGlyphSignal provides glyph) { content() } },
    )
}

@Composable
internal fun GlyphFilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = DeepCorners.Control,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = glyphButtonSource(interactionSource, enabled)
    val glyph = if (source != null) rememberMicroIconPress(source, enabled) else IdleGlyphSignal
    MaterialFilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).glyphButtonFace(source, enabled, ControlFaceStyle.Tonal)
            .glyphMaterialOptics(shape, enabled),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = source,
        content = { CompositionLocalProvider(LocalGlyphSignal provides glyph) { content() } },
    )
}

/** Compact native actions use their existing Material touch target and focus.
 * The optional glyph receives the same physical press (no extra click handler). */
@Composable
internal fun GlyphIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val source = glyphButtonSource(interactionSource, enabled)
    val glyph = if (source != null) rememberMicroIconPress(source, enabled) else IdleGlyphSignal
    MaterialIconButton(
        onClick = onClick, modifier = modifier.glyphButtonFace(source, enabled, ControlFaceStyle.Tool),
        enabled = enabled, colors = colors, interactionSource = source,
        content = { CompositionLocalProvider(LocalGlyphSignal provides glyph) { content() } },
    )
}
