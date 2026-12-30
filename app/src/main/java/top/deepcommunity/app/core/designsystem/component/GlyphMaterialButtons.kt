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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.platform.LocalHapticFeedback
import top.deepcommunity.app.core.common.clickWithFeedback
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.theme.DeepCorners

/** Reuse Material input semantics and ripple; paint-only tactile motion is separate from the optional glyph setting. */
@Composable
private fun glyphButtonSource(
    source: MutableInteractionSource?,
    enabled: Boolean,
): MutableInteractionSource? {
    if (source != null || !enabled) return source
    return remember { MutableInteractionSource() }
}

/** Reuse the same Material press stream for the face, reflection and glyph.
 * Layout, focus targets and the Material ripple remain unchanged. */
@Composable
private fun Modifier.glyphButtonFace(source: MutableInteractionSource?, enabled: Boolean,
    style: ControlFaceStyle, shape: Shape? = null): Modifier {
    if (!enabled || source == null) return this
    val allowed = controlMotionAllowed()
    val pressure = rememberControlPressure(source, enabled, allowed)
    var face = controlFaceFeedback(pressure, style, allowed)
    if (shape == DeepCorners.Control && style != ControlFaceStyle.Text) {
        val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
        val point = rememberGlassContact(source)
        val width = remember { mutableIntStateOf(0) }
        // Depth is always visible, even when motion is disabled; only the
        // shoulders respond to the point of contact, never the text.
        face = face.clip(DeepCorners.Control).onSizeChanged { width.intValue = it.width }
            .glassDepthEdges(dark, refracted = false, corner = DeepCorners.ControlRadius,
                tension = { pressure.value }, contactX = {
                    val contact = point.value
                    if (contact.isSpecified && width.intValue > 0) contact.x / width.intValue else null
                }, strength = if (dark) .78f else .85f)
    }
    return face
}

/** Neutral and prominent default faces allow limited transmission while
 * custom/destructive colors retain their original contrast. Repeated list
 * controls never allocate a scene sampler. */
@Composable
private fun glassButtonColors(colors: ButtonColors, style: ControlFaceStyle,
    shape: Shape, enabled: Boolean): ButtonColors {
    if (!enabled || shape != DeepCorners.Control) return colors
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < .5f
    val base = colors.containerColor
    val fill = when {
        style == ControlFaceStyle.Filled && base == scheme.primary ->
            base.copy(alpha = if (dark) .96f else .94f)
        style == ControlFaceStyle.Tonal && base == scheme.secondaryContainer ->
            base.copy(alpha = if (dark) .86f else .78f)
        else -> base
    }
    return if (fill == base) colors else colors.copy(containerColor = fill)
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
    val feedback = LocalHapticFeedback.current
    MaterialButton(
        onClick = { feedback.clickWithFeedback(onClick) },
        modifier = modifier.heightIn(min = 48.dp).glyphButtonFace(source, enabled, ControlFaceStyle.Filled, shape),
        enabled = enabled,
        shape = shape,
        colors = glassButtonColors(colors, ControlFaceStyle.Filled, shape, enabled),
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
    val feedback = LocalHapticFeedback.current
    MaterialTextButton(
        onClick = { feedback.clickWithFeedback(onClick) },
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

/** Opt-in for forms that toggle two or more actions from enabled to disabled
 * in the same frame. Material still owns disabled input/focus/ripple while
 * our source and paint-only pressure/glyph scopes remain installed during
 * the busy period. This prevents swapping an external source for Material's
 * internally remembered source on every request. Ordinary buttons keep the
 * existing lazy-disabled path above. */
@Composable
internal fun StableGlyphTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val motion = controlMotionAllowed()
    val pressure = rememberControlPressure(source, motionAllowed = motion)
    val glyph = rememberMicroIconPress(source)
    val feedback = LocalHapticFeedback.current
    MaterialTextButton(
        onClick = { feedback.clickWithFeedback(onClick) },
        modifier = modifier.heightIn(min = 48.dp)
            .controlFaceFeedback(pressure, ControlFaceStyle.Text, motion),
        enabled = enabled,
        shape = DeepCorners.Control,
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
    val feedback = LocalHapticFeedback.current
    MaterialOutlinedButton(
        onClick = { feedback.clickWithFeedback(onClick) },
        modifier = modifier.heightIn(min = 48.dp).glyphButtonFace(source, enabled, ControlFaceStyle.Outline, shape),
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
    val feedback = LocalHapticFeedback.current
    MaterialFilledTonalButton(
        onClick = { feedback.clickWithFeedback(onClick) },
        modifier = modifier.heightIn(min = 48.dp).glyphButtonFace(source, enabled, ControlFaceStyle.Tonal, shape),
        enabled = enabled,
        shape = shape,
        colors = glassButtonColors(colors, ControlFaceStyle.Tonal, shape, enabled),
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
    val feedback = LocalHapticFeedback.current
    MaterialIconButton(
        onClick = { feedback.clickWithFeedback(onClick) }, modifier = modifier.glyphButtonFace(source, enabled, ControlFaceStyle.Tool),
        enabled = enabled, colors = colors, interactionSource = source,
        content = { CompositionLocalProvider(LocalGlyphSignal provides glyph) { content() } },
    )
}
