package top.deepcommunity.app.ui.chat

internal fun groupComposerIconOnly(widthDp: Float, fontScale: Float, hasResume: Boolean, hasReference: Boolean): Boolean {
    // Inner width after the strip's two 14dp insets. Include the weighted
    // spacer's two gaps and reserve four characters for each optional chip.
    val scale = fontScale.coerceAtLeast(1f)
    val base = 161f + 125f * scale
    val reference = if (hasReference) 50f + 44f * scale else 0f
    val resume = if (hasResume) 50f + 48f * scale else 0f
    return widthDp < maxOf(296f, base + reference + resume) || scale > if (hasResume || hasReference) 1.12f else 1.32f
}
