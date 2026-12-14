package top.deepcommunity.app.ui.post

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.os.PowerManager
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import top.deepcommunity.app.core.designsystem.theme.DeepCorners

private sealed interface GlassTouch {
    data class Down(val point: Offset) : GlassTouch
    data class Up(val tapped: Boolean) : GlassTouch
}

internal class ArticleGlassContact(val allowed: () -> Boolean) {
    val pressure = Animatable(0f)
    var point by mutableStateOf(Offset(.5f, .5f))
        private set
    private val incoming = MutableSharedFlow<GlassTouch>(
        extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    fun down(point: Offset) = incoming.tryEmit(GlassTouch.Down(point))
    fun up(tapped: Boolean) = incoming.tryEmit(GlassTouch.Up(tapped))

    suspend fun animate() = incoming.collectLatest { touch ->
        when (touch) {
            is GlassTouch.Down -> {
                point = touch.point
                pressure.animateTo(1f, tween(72))
            }
            is GlassTouch.Up -> {
                articleTapPeak(pressure.value, touch.tapped)?.let { peak ->
                    pressure.animateTo(peak, tween(54))
                }
                pressure.animateTo(0f, spring(dampingRatio = .53f, stiffness = 305f, visibilityThreshold = .004f))
            }
        }
    }
}

@Composable
internal fun rememberArticleGlassContact(enabled: Boolean = true): ArticleGlassContact {
    val view = LocalView.current
    val enabledState = rememberUpdatedState(enabled)
    val contact = remember(view) {
        val context = view.context
        val power = context.getSystemService(PowerManager::class.java)
        val accessibility = context.getSystemService(AccessibilityManager::class.java)
        val lowRam = context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
        ArticleGlassContact {
            enabledState.value && view.isHardwareAccelerated && !lowRam && ValueAnimator.areAnimatorsEnabled() &&
                power?.isPowerSaveMode != true && accessibility?.isTouchExplorationEnabled != true
        }
    }
    LaunchedEffect(contact) { contact.animate() }
    return contact
}

/** This parent only observes, never consumes. A drag leaves scrolling and
 * text selection entirely to the original controls. */
internal fun Modifier.observeArticleGlass(contact: ArticleGlassContact): Modifier =
    pointerInput(contact) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.type != PointerType.Touch || !contact.allowed()) return@awaitEachGesture
            val w = size.width.coerceAtLeast(1).toFloat()
            val h = size.height.coerceAtLeast(1).toFloat()
            contact.down(Offset((down.position.x / w).coerceIn(0f, 1f), (down.position.y / h).coerceIn(0f, 1f)))
            var tapped = false
            try {
                while (true) {
                    val point = awaitPointerEvent(PointerEventPass.Final).changes.singleOrNull() ?: break
                    if (point.id != down.id) break
                    if ((point.position - down.position).getDistance() > viewConfiguration.touchSlop ||
                        point.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) break
                    if (!point.pressed) {
                        tapped = point.previousPressed
                        break
                    }
                }
            } finally {
                contact.up(tapped)
            }
        }
    }

/** Only the decoration siblings use this transform. No input moves. */
internal fun Modifier.articleGlassDeform(contact: ArticleGlassContact, face: ArticleGlassFace): Modifier =
    graphicsLayer {
        val depth = contact.pressure.value
        transformOrigin = TransformOrigin(contact.point.x, .54f)
        scaleX = face.scaleX(depth)
        scaleY = face.scaleY(depth)
        translationY = face.offsetDp(depth).dp.toPx()
    }

internal fun Modifier.articleGlassGlint(
    contact: ArticleGlassContact, dark: Boolean, face: ArticleGlassFace
): Modifier = drawWithCache {
    val round = CornerRadius(minOf(size.minDimension / 2f, DeepCorners.PanelRadius.toPx()))
    val glowRadius = if (face == ArticleGlassFace.Editor) 104.dp else 67.dp
    val glow = Brush.radialGradient(
        0f to (if (dark) Color(0x66F4FAFF) else Color(0xCCFFFFFF)),
        .34f to (if (dark) Color(0x33E7F1FF) else Color(0x60FFFFFF)),
        1f to Color.Transparent,
        center = Offset.Zero,
        radius = glowRadius.toPx()
    )
    onDrawBehind {
        val strength = contact.pressure.value.coerceIn(0f, 1f)
        if (strength > 0f) {
            val point = contact.point
            val x = size.width * point.x
            val y = size.height * (point.y * .82f - .04f)
            translate(left = x, top = y) {
                drawRoundRect(glow, topLeft = Offset(-x, -y), size = size,
                    cornerRadius = round, alpha = strength)
            }
        }
    }
}
