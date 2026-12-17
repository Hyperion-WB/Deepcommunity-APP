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
        if (returning) 228 else 250, .13f, .027f, .93f, true
    )
    PageMotionStyle.Composer -> PageTravel(
        if (returning) 245 else 285, 1f, 0f, 1f, false
    )
    PageMotionStyle.Article -> PageTravel(
        if (returning) 265 else 285, .11f, .025f, .97f, true, underlyingScale = .985f
    )
    // A WebView has its own native surface. Don't move the underlying page,
    // including when returning, and avoid capturing a blurred/sized copy.
    PageMotionStyle.Web -> PageTravel(if (returning) 222 else 238, .14f, 0f, .95f, true)
    PageMotionStyle.Session -> PageTravel(205, 0f, 0f, 0f, true, fadeOnly = true)
    PageMotionStyle.Standard -> PageTravel(
        if (returning) 236 else 262, .18f, .045f, .96f, true
    )
}
