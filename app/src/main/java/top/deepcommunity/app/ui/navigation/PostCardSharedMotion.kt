package top.deepcommunity.app.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion

@OptIn(ExperimentalSharedTransitionApi::class)
internal data class PostCardMotionScope(
    val shared: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope,
    val capture: (PostHeroPreview) -> Unit = {},
)

internal data class PostHeroPreview(val id: String, val title: String, val cover: String?)

internal val LocalPostCardMotion = staticCompositionLocalOf<PostCardMotionScope?> { null }

/** Both ends keep the same post key. The overlay owns one set of changing
 * bounds rather than remeasuring the article on every motion frame. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.postCardSharedMotion(postId: String, part: String = "surface"): Modifier {
    val motion = LocalPostCardMotion.current ?: return this
    if (postId.isBlank()) return this
    return with(motion.shared) {
        this@postCardSharedMotion.sharedBounds(
            sharedContentState = rememberSharedContentState(key = "home-post-$part:$postId"),
            animatedVisibilityScope = motion.visibility,
            boundsTransform = BoundsTransform { _, _ -> tween(305, easing = DeepMotion.glide) },
            enter = fadeIn(tween(155, delayMillis = 60, easing = DeepMotion.glide)),
            exit = fadeOut(tween(150, easing = DeepMotion.glide)),
            clipInOverlayDuringTransition = OverlayClip(DeepCorners.Card)
        )
    }
}
