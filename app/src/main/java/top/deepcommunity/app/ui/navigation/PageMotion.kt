package top.deepcommunity.app.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.navigation.NavBackStackEntry
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import kotlin.math.roundToInt

// One clock for both planes, no crossfade, blur or translucent full-page layer.
// Navigation Compose drives interruptions, system duration scale and back progress.


private fun AnimatedContentTransitionScope<NavBackStackEntry>.foreground(back: Boolean) =
    (if (back) initialState else targetState).destination.route

private fun duration(route: String?, back: Boolean) = when (route) {
    Screen.WebView.route -> 210
    Screen.CreatePost.route -> if (back) 245 else 285
    else -> if (back) 235 else 265
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.pageEnter(
    back: Boolean = false
): EnterTransition {
    val front = foreground(back)
    val modal = front == Screen.CreatePost.route
    if (back && (modal || front == Screen.WebView.route)) return EnterTransition.None
    val direction = when {
        back -> SlideDirection.End
        modal -> SlideDirection.Up
        else -> SlideDirection.Start
    }
    return slideIntoContainer(direction, tween(duration(front, back), easing = DeepMotion.glide)) {
        if (modal) it else (it * (if (back) .08f else .32f)).roundToInt()
    }
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.pageExit(
    back: Boolean = false
): ExitTransition {
    val front = foreground(back)
    val modal = front == Screen.CreatePost.route
    if (!back && (modal || front == Screen.WebView.route)) return ExitTransition.None
    val direction = when {
        !back -> SlideDirection.Start
        modal -> SlideDirection.Down
        else -> SlideDirection.End
    }
    return slideOutOfContainer(direction, tween(duration(front, back), easing = DeepMotion.glide)) {
        if (modal) it else (it * (if (back) .32f else .08f)).roundToInt()
    }
}
