package top.deepcommunity.app.ui.toolbox

/** Break into full-width capsules rather than squeezing text below the 48dp target. */
internal fun noticeTimesInline(contentWidthDp: Float, fontScale: Float): Boolean =
    contentWidthDp.isFinite() && fontScale.isFinite() && fontScale > 0f &&
        contentWidthDp >= 236f * fontScale.coerceAtLeast(1f)
