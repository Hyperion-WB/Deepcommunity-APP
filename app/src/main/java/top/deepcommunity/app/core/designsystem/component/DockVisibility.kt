package top.deepcommunity.app.core.designsystem.component

import android.os.SystemClock
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import kotlin.math.abs

internal class DockVisibility(
    private val density: Float,
    private val accessibility: AccessibilityManager?,
    private val imeVisible: Boolean,
    val compactNavigation: Boolean = false
) : NestedScrollConnection {
    private val travel = DockTravel()
    var touched by mutableStateOf(false)
        private set
    private var focused = false
    var hidden by mutableStateOf(false)
        private set
    var lastMotion = 0L
        private set

    fun touch(active: Boolean) {
        touched = active
        // The ball owns its own expand-only action. A canceled scrub should
        // never count as a tap, but should reset the hide threshold.
        if (compactNavigation != active) reveal()
    }

    fun focus(active: Boolean) {
        focused = active
        if (active && !touched) reveal()
    }

    fun reveal() {
        travel.show()
        hidden = false
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val ball = compactNavigation && hidden
        val delta = dockScrollDelta(consumed.y, available.y, ball)
        val horizontal = if (ball) abs(consumed.x) + abs(available.x) else abs(consumed.x)
        if ((compactNavigation && touched) || abs(delta) <= horizontal) return Offset.Zero
        lastMotion = SystemClock.uptimeMillis()
        val pinned = touched || focused || imeVisible || accessibility?.isTouchExplorationEnabled == true
        travel.update(delta / density, lastMotion, source == NestedScrollSource.UserInput, pinned)
        if (hidden != travel.hidden) hidden = travel.hidden
        return Offset.Zero
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun rememberDockVisibility(tab: MainTab): DockVisibility {
    val density = LocalDensity.current.density
    val context = LocalContext.current
    val ime = WindowInsets.isImeVisible
    return remember(tab, density, context, ime) {
        DockVisibility(density, context.getSystemService(AccessibilityManager::class.java), ime,
            compactNavigation = true)
    }
}

/** A sibling overlay: collapsing the dock never changes list constraints or insets. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DockVisibilityFrame(
    state: DockVisibility,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    if (state.compactNavigation) {
        // Only the main navigation has a compact mode. It stays reachable
        // until an upward scroll, a ball tap or keyboard focus expands it.
        Box(modifier.onFocusChanged { state.focus(it.hasFocus) }.focusGroup()) { content() }
        return
    }
    // The article composer continues to slide away and return after idle.
    val hidden = state.hidden
    val motionAllowed = rememberThemeMotionAllowed()
    val shift by animateFloatAsState(
        if (hidden) 1f else 0f,
        animationSpec = if (motionAllowed) DeepMotion.scrollChrome(hidden) else snap(),
        label = "dock-visibility"
    )
    if (hidden) {
        LaunchedEffect(state) {
            do {
                val remaining = 900L - (SystemClock.uptimeMillis() - state.lastMotion)
                if (remaining <= 0L) break
                delay(remaining)
            } while (true)
            state.reveal()
        }
    }
    Box(modifier.clipToBounds()) {
        Box(Modifier.graphicsLayer { translationY = size.height * shift.coerceIn(0f, 1f) }
            .onFocusChanged { state.focus(it.hasFocus) }.focusGroup()) {
            content()
        }
    }
}
