package top.deepcommunity.app.ui.navigation

internal enum class PageMotionStyle { Standard, Article, Conversation, Composer, Web }

internal data class PageTravel(
    val durationMillis: Int,
    val frontFraction: Float,
    val backFraction: Float,
    val arrivalAlpha: Float,
    val dissolveOnPop: Boolean,
    val underlyingScale: Float = 1f
)

/** A short slide cannot remove an opaque foreground. Fade that layer on
 * return, so its last visible frame is never followed by a hard cut. */
internal fun pageTravel(style: PageMotionStyle, returning: Boolean): PageTravel = when (style) {
    PageMotionStyle.Conversation -> PageTravel(
        if (returning) 250 else 265, .23f, .055f, .84f, true
    )
    PageMotionStyle.Composer -> PageTravel(
        if (returning) 245 else 285, 1f, 0f, 1f, false
    )
    PageMotionStyle.Article -> PageTravel(
        if (returning) 295 else 310, .16f, .042f, .96f, true, .975f
    )
    PageMotionStyle.Web -> PageTravel(if (returning) 235 else 210, .30f, .08f, 1f, true)
    PageMotionStyle.Standard -> PageTravel(
        if (returning) 245 else 265, .30f, .08f, .94f, true, .986f
    )
}
