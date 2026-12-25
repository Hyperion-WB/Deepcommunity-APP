package top.deepcommunity.app.core.common

/** Compare measured space with scaled labels plus non-scaling touch/icon chrome.
 * Never override system font scale to make a row fit. */
internal fun adaptiveInlineFits(widthDp: Float, fontScale: Float, labelDp: Float, fixedDp: Float = 0f): Boolean =
    widthDp.isFinite() && widthDp >= fixedDp.coerceAtLeast(0f) +
        labelDp.coerceAtLeast(0f) * (fontScale.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f)

/** Two cards fit only when both their icons/padding and actual label budget fit. */
internal fun adaptiveCardColumns(widthDp: Float, fontScale: Float, perCardLabelDp: Float = 88f,
    perCardChromeDp: Float = 64f, gapDp: Float = 10f): Int =
    if (adaptiveInlineFits(widthDp, fontScale, perCardLabelDp * 2f, perCardChromeDp * 2f + gapDp)) 2 else 1

internal data class AdaptiveDialogSpacing(val edgeDp: Float, val panelDp: Float)

internal fun adaptiveDialogSpacing(widthDp: Float, fontScale: Float): AdaptiveDialogSpacing =
    if (widthDp < 360f || fontScale >= 1.3f) AdaptiveDialogSpacing(12f, 14f)
    else AdaptiveDialogSpacing(24f, 20f)

internal fun adaptiveDialogScrollAll(heightDp: Float, fontScale: Float): Boolean =
    heightDp < 340f + 78f * fontScale.coerceAtLeast(1f)

/** Compact grouped notices reserve one additional text line on tight/large-font layouts. */
internal fun adaptiveNoticeLines(widthDp: Float, fontScale: Float): Int =
    if (adaptiveInlineFits(widthDp, fontScale, 190f, 140f)) 2 else 3
