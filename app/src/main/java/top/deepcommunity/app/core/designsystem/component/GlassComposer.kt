package top.deepcommunity.app.core.designsystem.component

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.os.PowerManager
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
    backdrop: DockBackdrop? = null,
    textFieldValue: TextFieldValue? = null,
    onTextFieldValueChange: ((TextFieldValue) -> Unit)? = null,
    onEditingChange: ((Boolean) -> Unit)? = null,
    focusRequest: Int = 0,
    onKeyboardRequested: (() -> Unit)? = null,
    dismissOnDownDrag: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val compactLandscape = top.deepcommunity.app.ui.navigation.LocalTabletWindow.current.compactLandscape
    val haptic = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val requester = remember { FocusRequester() }
    var requestedKeyboard by remember { mutableStateOf(false) }
    val value = textFieldValue.takeIf { onTextFieldValueChange != null }
    val visibleText = value?.text ?: text
    val ready = composerCanSend(visibleText, attached, uploading, sending)
    val contact = remember { ComposerContact() }
    val allowMotion = rememberComposerMotionPolicy()
    val composerMotionAllowed = allowMotion()
    var editing by remember { mutableStateOf(false) }
    val accessibility = LocalView.current.context.getSystemService(AccessibilityManager::class.java)
    val dismissInput by rememberUpdatedState<(() -> Unit)?>(
        if (dismissOnDownDrag && (editing || panelOpen) && accessibility?.isTouchExplorationEnabled != true) ({
            requestedKeyboard = false
            keyboard?.hide()
            focus.clearFocus()
            if (panelOpen) onPanelChange(false)
        }) else null
    )
    val bottomAir = if (compactLandscape) 5.dp else 10.dp
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var sendSequence by remember { mutableIntStateOf(0) }
    val sendFlight = rememberSendGlyphFlight(sendSequence, composerMotionAllowed)
    fun tap() = haptic.givePulse(Pulse.Click)
    fun send() {
        if (ready) {
            tap()
            sendSequence++
            onSend()
        }
    }

    var handledFocus by remember { mutableStateOf(focusRequest) }
    LaunchedEffect(focusRequest, panelOpen) {
        if (focusRequest != handledFocus && !panelOpen) {
            handledFocus = focusRequest
            withFrameNanos { }
            onKeyboardRequested?.invoke()
            requester.requestFocus()
            keyboard?.show()
        }
    }

    // Only the keyboard button restores the IME; Back still just dismisses the sticker tray.
    LaunchedEffect(panelOpen, requestedKeyboard) {
        if (requestedKeyboard && !panelOpen) {
            withFrameNanos { }
            requester.requestFocus()
            keyboard?.show()
            requestedKeyboard = false
        }
    }
    BackHandler(enabled = panelOpen) {
        requestedKeyboard = false
        onPanelChange(false)
    }
    Box(Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, top = if (compactLandscape) 4.dp else 8.dp, bottom = bottomAir), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = 720.dp).fillMaxWidth().observeContact(contact, allowMotion) { dismissInput }) {
            ComposerSurface(Modifier.matchParentSize(), contact, backdrop, navInset + bottomAir, editing || panelOpen)
            Row(
                Modifier.fillMaxWidth().zIndex(1f).padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ComposerAction(
                    allowMotion = allowMotion,
                    onClick = {
                        tap()
                        // An explicit switch to stickers replaces the IME, never the draft.
                        if (panelOpen) {
                            requestedKeyboard = true
                            onKeyboardRequested?.invoke()
                            // If the field acquires focus now, the parent's tray handoff
                            // reserves its existing space until the IME is actually visible.
                            requester.requestFocus()
                        } else {
                            requestedKeyboard = false
                            if (editing) focus.clearFocus()
                        }
                        onPanelChange(!panelOpen)
                    },
                    modifier = Modifier.semantics {
                        stateDescription = if (panelOpen) "已展开" else "已收起"
                    }
                ) {
                    Box(Modifier.size(36.dp).background(
                        if (panelOpen) colors.primary.copy(alpha = .13f) else Color.Transparent, CircleShape
                    ), contentAlignment = Alignment.Center) {
                        ComposerToolGlyph(ComposerGlyph.InputMode, if (panelOpen) "切换到键盘" else "打开表情面板",
                            Modifier.size(24.dp), keyboard = panelOpen, tint = colors.primary, motionAllowed = composerMotionAllowed)
                    }
                }
                ComposerAction(
                    allowMotion = allowMotion,
                    onClick = { tap(); onAttach() },
                    enabled = !uploading && !sending
                ) {
                    if (uploading) {
                        GlassWaitingMark(Modifier.size(20.dp).semantics { contentDescription = "正在上传图片" },
                            strokeWidth = 2.dp)
                    } else {
                        ComposerToolGlyph(ComposerGlyph.Photo, "选择图片", Modifier.size(22.dp),
                            tint = if (sending) colors.onSurfaceVariant else colors.primary, motionAllowed = composerMotionAllowed)
                    }
                }
                // Rich editing stays opt-in. String-backed article/other callers
                // keep their existing internal selection and IME ownership.
                val fieldStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface, fontSize = 16.sp)
                val fieldModifier = Modifier.weight(1f).heightIn(min = 48.dp).focusRequester(requester)
                    .semantics { contentDescription = hint }
                    .onFocusChanged {
                        val focused = it.isFocused
                        if (editing != focused) {
                            if (focused) haptic.givePulse(Pulse.Tick)
                            editing = focused
                            onEditingChange?.invoke(focused)
                        }
                        if (focused && panelOpen) {
                            onKeyboardRequested?.invoke()
                            onPanelChange(false)
                        }
                    }
                    .onPreviewKeyEvent { event ->
                        // Plain Enter remains a newline. One key-up per chord avoids key-repeat sends.
                        val shortcut = event.key == Key.Enter && (event.isCtrlPressed || event.isMetaPressed)
                        if (shortcut && event.type == KeyEventType.KeyUp) send()
                        shortcut
                    }
                val decorateField: @Composable (inner: @Composable () -> Unit) -> Unit = { field ->
                    Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart) {
                        if (visibleText.isEmpty()) Text(hint, fontSize = 14.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, color = DeepTheme.extended.textSecondary)
                        field()
                    }
                }
                if (value != null && onTextFieldValueChange != null) {
                    BasicTextField(
                        value = value, onValueChange = onTextFieldValueChange,
                        textStyle = fieldStyle, cursorBrush = SolidColor(colors.primary), maxLines = if (compactLandscape) 2 else 3,
                        modifier = fieldModifier, decorationBox = decorateField
                    )
                } else {
                    BasicTextField(
                        value = text, onValueChange = onTextChange,
                        textStyle = fieldStyle, cursorBrush = SolidColor(colors.primary), maxLines = if (compactLandscape) 2 else 3,
                        modifier = fieldModifier, decorationBox = decorateField
                    )
                }
                val sendTint = DeepTheme.accentBrush
                val sendAvailability = animateFloatAsState(
                    if (ready) 1f else 0f,
                    tween(if (allowMotion()) 220 else 0, easing = DeepMotion.glide),
                    label = "composer-fill"
                )
                ComposerAction(onClick = { send() }, allowMotion = allowMotion, enabled = ready,
                    showPressFace = false) {
                    val flightActive = remember(sendFlight) { derivedStateOf { sendFlight.value > 0f } }
                    val retainsInk = ready || sending || flightActive.value
                    Box(Modifier.size(38.dp).background(colors.onSurface.copy(alpha = .08f), CircleShape),
                        contentAlignment = Alignment.Center) {
                        // Only the optical fill moves, never recompose the input row each frame.
                        Box(Modifier.matchParentSize().graphicsLayer {
                            alpha = if (ready || sending || flightActive.value) 1f else sendAvailability.value.coerceIn(0f, 1f)
                        }.background(sendTint, CircleShape))
                        ComposerSendFeedback(sending, sendFlight,
                            if (retainsInk) colors.onPrimary else DeepTheme.extended.textTertiary, Modifier.size(21.dp),
                            motionAllowed = composerMotionAllowed)
                    }
                }
            }
        }
    }
}

private class ComposerContact {
    var down by mutableStateOf(false)
    var pull by mutableStateOf(Offset.Zero)
    var lightX by mutableFloatStateOf(.5f)
}

@Composable
private fun rememberComposerMotionPolicy(): () -> Boolean {
    val host = LocalView.current
    val themeMotion by rememberUpdatedState(controlMotionAllowed())
    return remember(host) {
        val context = host.context
        val power = context.getSystemService(PowerManager::class.java)
        val accessibility = context.getSystemService(AccessibilityManager::class.java)
        val lowRam = context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
        val allowed = {
            themeMotion && !lowRam && host.isHardwareAccelerated && ValueAnimator.areAnimatorsEnabled() &&
                power?.isPowerSaveMode != true && accessibility?.isTouchExplorationEnabled != true
        }
        allowed
    }
}

/** Observe at the parent without taking any events from BasicTextField or the
 * three buttons. On Final, the child has already made its selection/scroll decision. */
private fun Modifier.observeContact(
    contact: ComposerContact, allowMotion: () -> Boolean,
    dismissInput: () -> (() -> Unit)?
): Modifier = pointerInput(contact, allowMotion) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.type != PointerType.Touch) return@awaitEachGesture
            var optical = allowMotion()
            // Do not steal selected text, scrolling, buttons or accessibility gestures.
            // Only recognize a currently active input's unclaimed single-finger down drag.
            var dismissCandidate = dismissInput() != null
            if (!optical && !dismissCandidate) return@awaitEachGesture
            val width = size.width.coerceAtLeast(1).toFloat()
            val slop = viewConfiguration.touchSlop
            val dismissThreshold = 42.dp.toPx().coerceAtLeast(slop * 2f)
            if (optical) {
                contact.pull = Offset.Zero
                contact.lightX = (down.position.x / width).coerceIn(0f, 1f)
                contact.down = true
            }
            var committed = false
            try {
                while (true) {
                    val point = awaitPointerEvent(PointerEventPass.Final).changes.singleOrNull() ?: break
                    if (point.id != down.id) break
                    val delta = point.position - down.position
                    val moved = kotlin.math.abs(delta.x) > slop || kotlin.math.abs(delta.y) > slop
                    val longPress = point.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis
                    if (dismissCandidate && !committed && (longPress || (point.isConsumed && moved) ||
                            !followsComposerDismissDirection(delta.x, delta.y, slop))) dismissCandidate = false
                    if (dismissCandidate && point.pressed && composerDismissReached(delta.x, delta.y, dismissThreshold)) {
                        committed = true
                        point.consume()
                    }
                    if (!point.pressed) {
                        if (committed && dismissCandidate && composerDismissReached(delta.x, delta.y, dismissThreshold)) {
                            dismissInput()?.invoke()
                        }
                        break
                    }
                    if (optical && !followsComposerTouch(delta.x, delta.y, slop, point.isConsumed, longPress)) {
                        optical = false
                        contact.down = false
                    }
                    if (optical) {
                        contact.pull = delta / density
                        contact.lightX = (point.position.x / width).coerceIn(0f, 1f)
                    }
                    if (!optical && !dismissCandidate) break
                }
            } finally {
                // Keep the last displacement while the spring returns it to zero.
                contact.down = false
            }
        }
    }

@Composable
private fun ComposerSurface(
    modifier: Modifier,
    contact: ComposerContact,
    backdrop: DockBackdrop?,
    inset: Dp,
    active: Boolean
) {
    val held = contact.down
    val pressure = animateFloatAsState(
        if (held) 1f else 0f,
        if (held) tween(150, easing = DeepMotion.glide)
        else spring(dampingRatio = .86f, stiffness = 390f, visibilityThreshold = .002f),
        label = "composer-surface"
    )
    val accent = MaterialTheme.colorScheme.primary
    val dark = DeepTheme.extended.dark
    // Only the optical sibling moves. The input, selection, caret and hit
    // targets stay in a separate row, with no pointer-driven recompositions.
    val surface = modifier.graphicsLayer {
        val pull = contact.pull
        composerStretch(pull.x, pull.y, pressure.value) { x, y, growX, growY ->
            translationX = x * density
            translationY = y * density
            scaleX = 1f + 2f * growX * density / size.width.coerceAtLeast(1f)
            scaleY = 1f + 2f * growY * density / size.height.coerceAtLeast(1f)
        }
    }.drawWithCache {
        val r = minOf(28.dp.toPx(), size.minDimension / 2f)
        val corner = CornerRadius(r)
        val caustic = Brush.radialGradient(
            listOf(Color.White.copy(alpha = if (dark) .24f else .70f), Color.Transparent),
            center = Offset.Zero, radius = 72.dp.toPx()
        )
        val reflection = Brush.radialGradient(
            listOf(accent.copy(alpha = .06f), accent.copy(alpha = 0f)),
            center = Offset(r * 1.6f, size.height * 1.25f), radius = 84.dp.toPx()
        )
        val endReflection = Brush.radialGradient(
            listOf(Color.White.copy(alpha = if (dark) .17f else .36f), Color.Transparent),
            center = Offset(size.width - r * .6f, size.height * .96f), radius = (r * 1.9f).coerceAtLeast(1f)
        )
        onDrawWithContent {
            drawContent()
            if (backdrop == null) drawRoundRect(reflection, cornerRadius = corner)
            drawRoundRect(endReflection, cornerRadius = corner, alpha = .78f)
            val strength = pressure.value.coerceIn(0f, 1f)
            if (strength > 0f) {
                // Slide the cached highlight under the rounded silhouette.
                val x = contact.lightX * size.width
                translate(left = x) {
                    drawRoundRect(caustic, topLeft = Offset(-x, 0f), size = size,
                        cornerRadius = corner, alpha = strength)
                }
            }
        }
    }
    GlassChassis(surface, GlassPlane.Composer, backdrop, inset, active)
}

/** Stable accessible hit box, free-floating artwork. Material IconButton
 * clips its children to a state layer; here only the 38dp face has a shape. */
@Composable
private fun ComposerAction(
    onClick: () -> Unit,
    allowMotion: () -> Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showPressFace: Boolean = true,
    content: @Composable () -> Unit
) {
    val interactions = remember { MutableInteractionSource() }
    val contactPoint = rememberGlassContact(interactions)
    val glyphPress = rememberMicroIconPress(interactions, enabled && allowMotion())
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val rising = pressed && enabled && allowMotion()
    val lift by animateFloatAsState(if (rising) 1f else 0f,
        DeepMotion.press(rising), label = "composer-action-lift")
    val colors = MaterialTheme.colorScheme
    val dark = DeepTheme.extended.dark
    val body = themedGlassBody(GlassPlane.Tool, dark)
    val inset = with(LocalDensity.current) { 5.dp.toPx() }
    Box(modifier.size(48.dp).clickable(
        interactionSource = interactions, indication = null, enabled = enabled,
        role = Role.Button, onClick = onClick
    ), contentAlignment = Alignment.Center) {
        Box(Modifier.size(38.dp).graphicsLayer {
            shadowElevation = if (showPressFace) 5.dp.toPx() * lift.coerceAtLeast(0f) else 0f
            shape = CircleShape
            clip = false
        }.glassAccentSpill(dark, { if (showPressFace) lift else maxOf(.76f, lift) }, enabled),
            contentAlignment = Alignment.Center) {
            if (showPressFace) Box(Modifier.matchParentSize().graphicsLayer { alpha = lift.coerceIn(0f, 1f) }
                .clip(CircleShape).background(body)
                .glassFaceLighting(GlassPlane.Tool, dark, tension = { lift })
                .glassContactLight(dark, { contactPoint.value }, { lift }, { _, _ -> Offset(inset, inset) }))
            MicroIconSlot(glyphPress, content)
            if (focused) Box(Modifier.matchParentSize().border(1.5.dp, colors.primary, CircleShape))
        }
    }
}
