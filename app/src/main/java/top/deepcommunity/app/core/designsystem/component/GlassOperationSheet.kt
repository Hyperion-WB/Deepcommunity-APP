package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.LocalFrameVotes
import top.deepcommunity.app.core.common.duringMotion
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.core.designsystem.theme.themeChangeBlend
import top.deepcommunity.app.ui.navigation.LocalTabletWindow

/**
 * Explicit opt-in for operation-heavy panels only. The ordinary GlassBottomSheet
 * still owns its platform gesture state and can be used by every other caller.
 * On a narrow window this is the original native bottom sheet; expanded
 * windows get an independent end-side dialog above the existing workspace.
 *
 * State and drafts belong to the caller (not either transient window body).
 * closeThen provides one dismiss gate, so a settings action cannot navigate
 * twice or race the panel's exit. The actual system Back remains modal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlassOperationSheet(
    title: String,
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    animatePhoneDismiss: Boolean = false,
    content: @Composable ColumnScope.(expanded: Boolean, closeThen: (() -> Unit) -> Unit) -> Unit
) {
    val size = LocalTabletWindow.current
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 2f)
    val expanded = if (size.widthDp > 0f) size.split || size.compactLandscape
        else LocalConfiguration.current.screenWidthDp >= (720f + (scale - 1f) * 300f)
    val latestDismiss by rememberUpdatedState(onDismissRequest)
    if (expanded) {
        TabletOperationPanel(title, onDismissRequest) { closeThen ->
            content(true, closeThen)
        }
    } else {
        val scope = rememberCoroutineScope()
        var closing by remember { mutableStateOf(false) }
        val closeThen: (() -> Unit) -> Unit = { after ->
            if (!closing) {
                closing = true
                if (animatePhoneDismiss) scope.launch {
                    try {
                        sheetState.hide()
                        if (!sheetState.isVisible) {
                            latestDismiss()
                            after()
                        }
                    } finally {
                        closing = false
                    }
                } else {
                    latestDismiss()
                    after()
                }
            }
        }
        GlassBottomSheet(
            onDismissRequest = { if (!closing) latestDismiss() },
            sheetState = sheetState
        ) { content(false, closeThen) }
    }
}

@Composable
private fun TabletOperationPanel(
    title: String,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.((() -> Unit) -> Unit) -> Unit
) {
    val scope = rememberCoroutineScope()
    val motion = rememberThemeMotionAllowed()
    val compactLandscape = LocalTabletWindow.current.compactLandscape
    val votes = LocalFrameVotes.current
    val latestDismiss by rememberUpdatedState(onDismissRequest)
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .5f
    val body = themedGlassBody(GlassPlane.Sheet, dark)
    // No moving native blur windows or backdrop capture: a bounded readable
    // glass face and one compositor translation keep the underlying pane still.
    val surface = body.copy(alpha = sheetFaceOpacity(dark, body.alpha, ModalGlassEmphasis.Reading))
    val progress = remember { Animatable(if (motion) 0f else 1f) }
    var closing by remember { mutableStateOf(false) }
    val closeThen: (() -> Unit) -> Unit = { after ->
        if (!closing) {
            closing = true
            scope.launch {
                try {
                    if (motion) votes.duringMotion { progress.animateTo(0f, tween(if (compactLandscape) 200 else 250, easing = DeepMotion.modalSettle)) }
                    else progress.snapTo(0f)
                    latestDismiss()
                    after()
                } finally {
                    closing = false
                }
            }
        }
    }
    LaunchedEffect(motion) {
        if (!closing) {
            if (motion) votes.duringMotion { progress.animateTo(1f, tween(if (compactLandscape) 260 else 320, easing = DeepMotion.modalLift)) }
            else progress.snapTo(1f)
        }
    }
    Dialog(
        onDismissRequest = { closeThen {} },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        // This full-window modal owns its own animated scrim. Avoid the
        // platform dim and our scrim stacking to make the rest of the app dark.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window) {
            val old = window?.attributes?.dimAmount
            val oldAnimations = window?.attributes?.windowAnimations
            window?.setDimAmount(0f)
            // This side panel owns both its entry and its exit. The default
            // window animation would otherwise move/fade the full tablet surface.
            window?.setWindowAnimations(0)
            onDispose {
                if (old != null) window?.setDimAmount(old)
                if (oldAnimations != null) window?.setWindowAnimations(oldAnimations)
            }
        }
        val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
        val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 2f)
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.matchParentSize()
                    .drawBehind { drawRect(Color.Black.copy(alpha = progress.value * .34f)) }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "关闭面板"
                    ) { closeThen {} }
            )
            BoxWithConstraints(
                Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(if (compactLandscape) 6.dp else 12.dp)
            ) {
                // Use this dialog's measured window, including freeform and
                // system split screen; don't infer anything from device model.
                val desired = if (compactLandscape) (maxWidth.value * .62f)
                    .coerceIn(310f + (fontScale - 1f) * 90f, 440f)
                else (maxWidth.value * .49f).coerceIn(400f + (fontScale - 1f) * 128f, 580f)
                val panelWidth = desired.coerceAtMost(maxWidth.value).coerceAtLeast(1f).dp
                Column(
                    Modifier.align(Alignment.CenterEnd).width(panelWidth).fillMaxHeight()
                        .graphicsLayer {
                            val p = progress.value.coerceIn(0f, 1f)
                            // The glass already has a readable translucent face;
                            // only translate it, instead of blending a large offscreen layer.
                            translationX = direction * (size.width + 12.dp.toPx()) * (1f - p)
                        }
                        .clip(RoundedCornerShape(if (compactLandscape) 19.dp else 24.dp))
                        .background(surface)
                        .border(1.dp, colors.outlineVariant.copy(alpha = .45f), RoundedCornerShape(24.dp))
                        .themeChangeBlend(sheet = true)
                        .glassFaceLighting(GlassPlane.Sheet, dark, opticalGain = if (dark) .72f else .60f)
                        .semantics { paneTitle = title }
                        // Claim the panel's empty space, but do not consume
                        // children’s taps or scrolls (including editor gestures).
                        .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                        .padding(top = 9.dp, bottom = 5.dp)
                ) { content(closeThen) }
            }
        }
    }
}
