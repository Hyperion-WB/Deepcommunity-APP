package top.deepcommunity.app.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/**
 * 社区动效物理规范
 * 彻底告别生硬线性，全面采用物理手感弹簧（Spring）
 */
object DeepMotion {
    internal val glide = CubicBezierEasing(.24f, .57f, .26f, 1f)
    internal val sceneReveal = CubicBezierEasing(.32f, .04f, .24f, 1f)
    // A continuous arrival, rather than a dark frame flashing before the content.
    internal const val tabTravelMillis = 310
    internal const val tabArrivalAlpha = .46f
    // Modal lifting has a soft takeoff, then a long decelerating tail.
    internal val modalLift = CubicBezierEasing(.23f, .49f, .22f, 1f)
    internal val modalSettle = CubicBezierEasing(.25f, .48f, .28f, 1f)
    internal const val peekInMillis = 420
    internal const val peekOutMillis = 285

    // A critical-damping rail-to-orb morph does not overshoot the clipped
    // silhouette. Reversing a scroll reseeds the same spring with its live
    // velocity rather than starting a new crossfade.
    fun dockSettle(collapsing: Boolean): SpringSpec<Float> = spring(
        dampingRatio = 1f,
        stiffness = if (collapsing) 205f else 235f,
        visibilityThreshold = .001f
    )

    // Article keyboard/scroll chrome follows the same decelerating family.
    fun scrollChrome(hiding: Boolean): SpringSpec<Float> = spring(
        dampingRatio = 1f,
        stiffness = if (hiding) 320f else 285f,
        visibilityThreshold = .001f
    )

    internal const val pagerTravelMillis = 270

    // A tight press and a softer release. Use graphicsLayer so touch bounds stay fixed.
    fun press(pressed: Boolean): SpringSpec<Float> = spring(
        dampingRatio = if (pressed) 0.95f else 0.86f,
        stiffness = if (pressed) 1160f else 480f,
        visibilityThreshold = 0.001f
    )

    // 温和弹簧：适合页面滑入、底部抽屉展开
    fun <T> gentle(): SpringSpec<T> = spring(
        dampingRatio = 0.8f,
        stiffness = 250f
    )

    // 弹性果冻弹簧：适合图标点击、按钮回弹、点赞跳跃
    fun <T> bouncy(): SpringSpec<T> = spring(
        dampingRatio = 0.6f,
        stiffness = Spring.StiffnessMedium
    )

    // 迅速清脆弹簧：适合 Tab 切换、小圆点位移
    fun <T> snappy(): SpringSpec<T> = spring(
        dampingRatio = 0.75f,
        stiffness = 600f
    )

    // 抖动摇晃弹簧：适合校验失败、长按微振反馈
    fun <T> wobble(): SpringSpec<T> = spring(
        dampingRatio = 0.35f,
        stiffness = 150f
    )
}
