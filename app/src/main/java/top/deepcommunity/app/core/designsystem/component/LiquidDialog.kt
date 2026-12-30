package top.deepcommunity.app.core.designsystem.component

import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Window
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.core.designsystem.theme.themeChangeBlend

private val LiquidDialogCorner = 30.dp

/** For content-dense floating panels without a native blur surface. */
@Composable
internal fun readableGlassPanelColor(): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    return themedGlassBody(GlassPlane.Panel, dark)
        .copy(alpha = liquidDialogFaceOpacity(dark, nativeBlur = false, emphasis = ModalGlassEmphasis.Reading))
}

/** The backdrop is a bounded, native Android window blur when available.
 * Text and controls are always rendered sharp above the glass face. */
@Composable
internal fun LiquidDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    emphasis: ModalGlassEmphasis = ModalGlassEmphasis.Standard,
    content: @Composable ColumnScope.() -> Unit
) {
    val motion = rememberThemeMotionAllowed()
    Dialog(onDismissRequest, properties = properties) {
        val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
        val view = LocalView.current
        val window = (view.parent as? DialogWindowProvider)?.window
        val density = LocalDensity.current
        val radius = with(density) { LiquidDialogCorner.toPx() }
        val blurRadius = with(density) { 13.dp.roundToPx() }.coerceIn(18, 62)
        val entry = remember { Animatable(if (motion) 0f else 1f) }
        var entered by remember { mutableStateOf(!motion) }
        LaunchedEffect(motion) {
            if (motion) entry.animateTo(1f, tween(dialogEnterMillis(motion), easing = DeepMotion.glide))
            else entry.snapTo(1f)
            entered = true
        }
        // Native blur is a fixed window outline, not a transformable surface.
        // Let the same fallback face finish its small entrance on every device,
        // then enable supported cross-window blur once. The support callback
        // can no longer snap the dialog's scale or position mid-animation.
        val nativeBlur = rememberNativeDialogBlur(window, radius, blurRadius, entered)
        val shape = RoundedCornerShape(LiquidDialogCorner)
        val face = themedGlassBody(GlassPlane.Panel, dark)
        val faceOpacity = animateFloatAsState(
            targetValue = liquidDialogFaceOpacity(dark, nativeBlur, emphasis),
            animationSpec = tween(dialogBlurBlendMillis(motion, nativeBlur), easing = DeepMotion.glide),
            label = "dialog-material-blend",
        )
        val panelWidth = (LocalConfiguration.current.screenWidthDp - 40).coerceIn(1, 420).dp
        Box(Modifier.width(panelWidth)) {
            Column(
                Modifier.fillMaxWidth().graphicsLayer {
                    val p = entry.value
                    // The exact same small, decelerating motion throughout;
                    // native blur starts only once p is 1.
                    val zoom = .962f + .038f * p
                    scaleX = zoom
                    scaleY = zoom
                    translationY = (1f - p) * 10.dp.toPx()
                    alpha = p
                }.clip(shape).themeChangeBlend(sheet = true)
                    .drawBehind { drawRect(face.copy(alpha = faceOpacity.value)) }
                    .glassFaceLighting(GlassPlane.Panel, dark, opticalGain = if (dark) .96f else .68f)
                    .liquidDialogRim(dark)
                    .glassDepthEdges(dark, refracted = false, corner = LiquidDialogCorner,
                        tension = { 0f }, strength = .67f)
                    .padding(horizontal = 19.dp, vertical = 18.dp),
                content = content
            )
        }
    }
}

@Composable
private fun rememberNativeDialogBlur(window: Window?, radius: Float, blurRadius: Int, settled: Boolean): Boolean {
    if (!settled || window == null || Build.VERSION.SDK_INT < 31) return false
    var on by remember(window) { mutableStateOf(false) }
    DisposableEffect(window, radius, blurRadius) {
        val restore = configureDialogBlur(window, radius, blurRadius) { on = it }
        onDispose { restore?.invoke() }
    }
    return on
}

@RequiresApi(31)
private fun configureDialogBlur(
    window: Window, radius: Float, blurRadius: Int, setAvailable: (Boolean) -> Unit
): (() -> Unit)? {
    val manager = window.windowManager
    val frame = GradientDrawable().apply {
        cornerRadius = radius
        setColor(AndroidColor.argb(2, 255, 255, 255))
    }
    val previous = window.decorView.background
    val listener = java.util.function.Consumer<Boolean> { supported ->
        window.setBackgroundBlurRadius(if (supported) blurRadius else 0)
        setAvailable(supported)
    }
    return runCatching {
        window.setBackgroundDrawable(frame)
        manager.addCrossWindowBlurEnabledListener(listener)
        val restore: () -> Unit = {
            manager.removeCrossWindowBlurEnabledListener(listener)
            window.setBackgroundBlurRadius(0)
            window.setBackgroundDrawable(previous)
        }
        restore
    }.getOrElse {
        window.setBackgroundBlurRadius(0)
        window.setBackgroundDrawable(previous)
        setAvailable(false)
        null
    }
}

private fun Modifier.liquidDialogRim(dark: Boolean) = drawWithCache {
    val r = LiquidDialogCorner.toPx()
    val stroke = .85.dp.toPx()
    val light = Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (dark) .48f else .84f),
        .27f to Color.White.copy(alpha = .12f),
        .62f to Color.Transparent,
        1f to Color.White.copy(alpha = if (dark) .24f else .52f)
    )
    onDrawBehind {
        // Keep the far edge readable even where the accent gradient is clear.
        drawRoundRect(if (dark) Color.White.copy(alpha = .11f) else Color.Black.copy(alpha = .11f),
            cornerRadius = CornerRadius(r), style = Stroke(stroke))
        drawRoundRect(light, cornerRadius = CornerRadius(r), style = Stroke(stroke))
    }
}

@Composable
internal fun LiquidDialogButton(
    label: String, primary: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.colorScheme
    val dark = palette.surface.luminance() < .5f
    val source = remember { MutableInteractionSource() }
    val focus by source.collectIsFocusedAsState()
    val motionAllowed = controlMotionAllowed()
    val pressure = rememberControlPressure(source, motionAllowed = motionAllowed)
    val point = rememberGlassContact(source)
    val feedback = LocalHapticFeedback.current
    val body = themedGlassBody(GlassPlane.Tool, dark).copy(alpha = if (primary) .91f else .64f)
    Box(modifier.clickable(source, indication = null, role = Role.Button) {
        feedback.givePulse(Pulse.Click)
        onClick()
    }) {
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .controlFaceFeedback(pressure, if (primary) ControlFaceStyle.Filled else ControlFaceStyle.Outline, motionAllowed)
            .clip(DeepCorners.Control).background(body)
            .border(1.dp, if (primary) palette.primary.copy(alpha = .30f) else palette.onSurface.copy(alpha = .11f), DeepCorners.Control)
            .glassFaceLighting(GlassPlane.Tool, dark, tension = { pressure.value })
            .glassContactLight(dark, { point.value }, { pressure.value })
            .drawWithCache {
                val width = 1.5.dp.toPx()
                onDrawBehind {
                    if (focus) drawRoundRect(palette.primary, cornerRadius = CornerRadius(DeepCorners.ControlRadius.toPx()), style = Stroke(width))
                }
            }.padding(horizontal = 9.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
                color = if (primary) palette.primary else palette.onSurface)
        }
    }
}

/** Panel styling is separate from confirmation, dismissal and secure window policy. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    emphasis: ModalGlassEmphasis = ModalGlassEmphasis.Standard,
) {
    LiquidDialog(onDismissRequest = onDismissRequest, properties = properties, emphasis = emphasis) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (title != null) {
                Box(Modifier.semantics { heading() }) {
                    ProvideTextStyle(MaterialTheme.typography.titleLarge) { title() }
                }
            }
            if (text != null) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium) { text() }
                }
            }
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    }
}
