package top.deepcommunity.app.core.common

import kotlinx.coroutines.flow.onEach
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.State
import android.animation.ValueAnimator
import android.os.Build
import android.os.PowerManager
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.navigation.NavHostController
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal val LocalRouteMoving = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(false) }
internal val LocalFrameVotes = staticCompositionLocalOf<FrameVotes?> { null }

internal suspend inline fun FrameVotes?.duringMotion(block: () -> Unit) {
    this?.begin()
    try {
        block()
    } finally {
        this?.end()
    }
}

internal suspend fun FrameVotes?.watchMotion(active: Flow<Boolean>) {
    active.distinctUntilChanged().collectLatest { moving ->
        if (moving && this@watchMotion != null) duringMotion { awaitCancellation() }
    }
}

/** A short-lived preference on the Compose host view, never a display mode.
 * Keep the previous request, including any app/system default, when idle. */
@Composable
internal fun InteractionFrames(navController: NavHostController, content: @Composable () -> Unit) {
    val view = LocalView.current
    val votes = remember(view) {
        if (Build.VERSION.SDK_INT < 35) null else {
            val power = view.context.getSystemService(PowerManager::class.java)
            var previous: Float? = null
            FrameVotes { active ->
                if (active) {
                    if (view.isShown && power?.isPowerSaveMode == false && ValueAnimator.areAnimatorsEnabled()) {
                        previous = view.requestedFrameRate
                        view.requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
                    }
                } else {
                    previous?.let { view.requestedFrameRate = it }
                    previous = null
                }
            }
        }
    }
    val routeMoving = remember(navController) { mutableStateOf(false) }
    LaunchedEffect(votes, navController) {
        // Only the actual overlap of two navigation destinations gets a vote.
        votes.watchMotion(navController.visibleEntries.map { entries ->
            entries.size > 1 && entries.last().destination !is androidx.navigation.FloatingWindow
        }.onEach { routeMoving.value = it })
    }
    CompositionLocalProvider(
        LocalFrameVotes provides votes, LocalRouteMoving provides routeMoving, content = content
    )
}
