package top.deepcommunity.app.ui.navigation

internal enum class PageMotionStyle { Standard, Article, Conversation, Composer, Web, Session }

internal data class PageTravel(
    val durationMillis: Int,
    val frontFraction: Float,
    val backFraction: Float,
    val arrivalAlpha: Float,
    val dissolveOnPop: Boolean,
    val fadeOnly: Boolean = false,
    val underlyingScale: Float = 1f
)

/** A short slide cannot remove an opaque foreground. Fade that layer on
 * return, so its last visible frame is never followed by a hard cut. */
internal fun pageTravel(style: PageMotionStyle, returning: Boolean): PageTravel = when (style) {
    PageMotionStyle.Conversation -> PageTravel(
        if (returning) 235 else 282, .086f, .018f, .42f, true
    )
    PageMotionStyle.Composer -> PageTravel(
        if (returning) 245 else 285, 1f, 0f, 1f, false
    )
    PageMotionStyle.Article -> PageTravel(
        if (returning) 246 else 284, .10f, .022f, .46f, true, underlyingScale = .99f
    )
    // A WebView has its own native surface. Don't move the underlying page,
    // including when returning, and avoid capturing a blurred/sized copy.
    PageMotionStyle.Web -> PageTravel(if (returning) 222 else 238, .14f, 0f, .95f, true)
    PageMotionStyle.Session -> PageTravel(205, 0f, 0f, 0f, true, fadeOnly = true)
    PageMotionStyle.Standard -> PageTravel(
        if (returning) 238 else 282, .12f, .033f, .42f, true
    )
}
