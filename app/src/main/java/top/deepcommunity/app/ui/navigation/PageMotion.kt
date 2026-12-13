package top.deepcommunity.app.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.NavBackStackEntry

// Keep the back plane opaque. Only the foreground page needs a short alpha
// transition. Navigation Compose owns progress, interruption and back gestures.
private val pageCurve = CubicBezierEasing(0.2f, 0.78f, 0.25f, 1f)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.hasOwnTransition(): Boolean {
    val from = initialState.destination.route
    val to = targetState.destination.route
    return from == Screen.WebView.route || to == Screen.WebView.route ||
        from == Screen.CreatePost.route || to == Screen.CreatePost.route
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.pageEnter(
    back: Boolean = false
): EnterTransition {
    if (hasOwnTransition()) return EnterTransition.None
    return if (back) {
        slideIntoContainer(SlideDirection.End, tween(215, easing = pageCurve)) { it / 22 }
    } else {
        slideIntoContainer(SlideDirection.Start, tween(235, easing = pageCurve)) { it / 6 } +
            fadeIn(tween(125), initialAlpha = 0.26f)
    }
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.pageExit(
    back: Boolean = false
): ExitTransition {
    if (hasOwnTransition()) return ExitTransition.None
    return if (back) {
        slideOutOfContainer(SlideDirection.End, tween(215, easing = pageCurve)) { it / 6 } +
            fadeOut(tween(155, delayMillis = 20))
    } else {
        slideOutOfContainer(SlideDirection.Start, tween(235, easing = pageCurve)) { it / 22 }
    }
}
