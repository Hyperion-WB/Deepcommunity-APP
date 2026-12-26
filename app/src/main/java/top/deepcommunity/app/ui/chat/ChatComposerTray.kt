package top.deepcommunity.app.ui.chat

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed

internal class ChatTrayInsets(
    private val ime: WindowInsets,
    private val target: WindowInsets,
    private val navigation: WindowInsets,
    private val density: Density
) {
    // ChatScreen's outer bottom bar has already consumed the navigation bar.
    private fun excludingNavigation(insets: WindowInsets, d: Density) =
        (insets.getBottom(d) - navigation.getBottom(d)).coerceAtLeast(0)
    fun current(d: Density = density) = excludingNavigation(ime, d)
    fun target(d: Density = density) = excludingNavigation(target, d)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun chatTrayInsets(): ChatTrayInsets {
    val ime = WindowInsets.ime
    val target = WindowInsets.imeAnimationTarget
    val navigation = WindowInsets.navigationBars
    val density = LocalDensity.current
    return remember(ime, target, navigation, density) { ChatTrayInsets(ime, target, navigation, density) }
}

/** Compose the sticker grid at its full destination every frame, revealing it in
 * a single clipped tray. Read the animated inset at layout time, not composition. */
@Composable
internal fun ChatComposerTray(
    open: Boolean,
    handoff: ChatTrayHandoff,
    insets: ChatTrayInsets,
    onHandoffFinished: () -> Unit,
    content: @Composable () -> Unit
) {
    val returningToIme = !open && handoff == ChatTrayHandoff.ToIme
    val latestFinished = rememberUpdatedState(onHandoffFinished)
    LaunchedEffect(returningToIme, insets) {
        if (!returningToIme) return@LaunchedEffect
        // On hardware/floating keyboards there might be no inset at all.
        // Only hold the old shelf briefly while asking for the system keyboard.
        val started = withTimeoutOrNull(180L) {
            snapshotFlow { insets.target() > 0 || insets.current() > 0 }.first { it }
        } == true
        if (started) withTimeoutOrNull(520L) {
            snapshotFlow {
                val end = insets.target()
                (end > 0 && insets.current() >= end) || (end == 0 && insets.current() == 0)
            }.first { it }
        }
        latestFinished.value()
    }

    val motionAllowed = rememberThemeMotionAllowed()
    val mounted = open || returningToIme
    val transition = updateTransition(mounted, label = "chat-input-tray")
    val reveal = transition.animateFloat(
        transitionSpec = { tween(if (!motionAllowed) 0 else if (targetState) 280 else 230, easing = DeepMotion.glide) },
        label = "chat-sticker-reveal"
    ) { if (it) 1f else 0f }
    Layout(
        modifier = Modifier.fillMaxWidth().clipToBounds(),
        content = {
            if (mounted || transition.currentState) {
                Box(if (open) Modifier else Modifier.semantics { hideFromAccessibility() }) { content() }
            }
        }
    ) { children, constraints ->
        val panel = children.firstOrNull()?.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val current = insets.current(this)
        val target = insets.target(this)
        val geometry = chatTrayGeometry(current, target, panel?.height ?: 0, reveal.value, open, handoff)
        val height = geometry.height.coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(constraints.maxWidth, height) {
            panel?.placeRelativeWithLayer((constraints.maxWidth - panel.width) / 2, 0) {
                // The keyboard is on top of our window; the grid cannot move a
                // message row merely because its visible fraction changes.
                alpha = geometry.stickerAlpha
            }
        }
    }
}
