package top.deepcommunity.app.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.NavBackStackEntry
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import kotlin.math.roundToInt

// Same clock for both pages. The underlying page stays opaque; there is no
// double crossfade or screen blur. NavHost owns predictive and interrupted Back.
private fun AnimatedContentTransitionScope<NavBackStackEntry>.foregroundStyle(back: Boolean) =
    when ((if (back) initialState else targetState).destination.route) {
        Screen.WebView.route -> PageMotionStyle.Web
        Screen.CreatePost.route -> PageMotionStyle.Composer
        Screen.ChatDetail.route, Screen.ChatHistory.route -> PageMotionStyle.Conversation
        else -> PageMotionStyle.Standard
    }

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.pageEnter(
    back: Boolean = false
): EnterTransition {
    val style = foregroundStyle(back)
    val travel = pageTravel(style, back)
    if (back && (style == PageMotionStyle.Composer || style == PageMotionStyle.Web)) {
        return EnterTransition.None
    }
    val direction = when {
        back -> SlideDirection.End
        style == PageMotionStyle.Composer -> SlideDirection.Up
        else -> SlideDirection.Start
    }
    val slide = slideIntoContainer(direction, tween(travel.durationMillis, easing = DeepMotion.glide)) {
        (it * (if (back) travel.backFraction else travel.frontFraction)).roundToInt()
    }
    return if (!back && travel.arrivalAlpha < 1f) slide + fadeIn(
        animationSpec = tween(travel.durationMillis, easing = DeepMotion.glide),
        initialAlpha = travel.arrivalAlpha
    ) else slide
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.pageExit(
    back: Boolean = false
): ExitTransition {
    val style = foregroundStyle(back)
    val travel = pageTravel(style, back)
    if (!back && (style == PageMotionStyle.Composer || style == PageMotionStyle.Web)) {
        return ExitTransition.None
    }
    val direction = when {
        !back -> SlideDirection.Start
        style == PageMotionStyle.Composer -> SlideDirection.Down
        else -> SlideDirection.End
    }
    val slide = slideOutOfContainer(direction, tween(travel.durationMillis, easing = DeepMotion.glide)) {
        (it * (if (back) travel.frontFraction else travel.backFraction)).roundToInt()
    }
    return if (back && travel.dissolveOnPop) slide + fadeOut(
        animationSpec = tween(travel.durationMillis, easing = DeepMotion.glide),
        targetAlpha = 0f
    ) else slide
}
