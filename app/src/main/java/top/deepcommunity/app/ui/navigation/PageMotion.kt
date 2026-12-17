package top.deepcommunity.app.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.navigation.NavBackStackEntry
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import kotlin.math.roundToInt

// Same clock for both pages. The underlying page stays opaque; there is no
// double crossfade or screen blur. NavHost owns predictive and interrupted Back.
private val opacityEase = CubicBezierEasing(.37f, .08f, .38f, 1f)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.foregroundStyle(back: Boolean): PageMotionStyle {
    if (initialState.destination.route == Screen.Login.route || targetState.destination.route == Screen.Login.route) {
        return PageMotionStyle.Session
    }
    return when ((if (back) initialState else targetState).destination.route) {
        Screen.WebView.route -> PageMotionStyle.Web
        Screen.CreatePost.route, Screen.CreateWork.route -> PageMotionStyle.Composer
        Screen.PostDetail.route -> PageMotionStyle.Article
        Screen.ChatDetail.route, Screen.ChatHistory.route -> PageMotionStyle.Conversation
        else -> PageMotionStyle.Standard
    }
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.pageEnter(
    back: Boolean = false
): EnterTransition {
    val style = foregroundStyle(back)
    val travel = pageTravel(style, back)
    if (travel.fadeOnly) {
        // The new session layer fades in on top of an opaque old layer.
        return if (back) EnterTransition.None else fadeIn(tween(travel.durationMillis, easing = opacityEase))
    }
    if (back && travel.backFraction == 0f) return EnterTransition.None
    val direction = when {
        back -> SlideDirection.End
        style == PageMotionStyle.Composer -> SlideDirection.Up
        else -> SlideDirection.Start
    }
    val clock = tween<Float>(travel.durationMillis, easing = DeepMotion.glide)
    val slide = slideIntoContainer(direction, tween(travel.durationMillis, easing = DeepMotion.glide)) {
        (it * (if (back) travel.backFraction else travel.frontFraction)).roundToInt()
    }
    if (back && travel.underlyingScale < 1f) return slide + scaleIn(clock, initialScale = travel.underlyingScale)
    return if (!back && travel.arrivalAlpha < 1f) slide + fadeIn(
        animationSpec = tween(travel.durationMillis, easing = opacityEase),
        initialAlpha = travel.arrivalAlpha
    ) else slide
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.pageExit(
    back: Boolean = false
): ExitTransition {
    val style = foregroundStyle(back)
    val travel = pageTravel(style, back)
    if (travel.fadeOnly) {
        return if (back) fadeOut(tween(travel.durationMillis, easing = opacityEase)) else ExitTransition.None
    }
    if (!back && travel.backFraction == 0f) return ExitTransition.None
    val direction = when {
        !back -> SlideDirection.Start
        style == PageMotionStyle.Composer -> SlideDirection.Down
        else -> SlideDirection.End
    }
    val slide = slideOutOfContainer(direction, tween(travel.durationMillis, easing = DeepMotion.glide)) {
        (it * (if (back) travel.frontFraction else travel.backFraction)).roundToInt()
    }
    if (!back && travel.underlyingScale < 1f) return slide + scaleOut(
        tween(travel.durationMillis, easing = DeepMotion.glide), targetScale = travel.underlyingScale
    )
    return if (back && travel.dissolveOnPop) slide + fadeOut(
        animationSpec = tween(travel.durationMillis, easing = opacityEase),
        targetAlpha = 0f
    ) else slide
}
