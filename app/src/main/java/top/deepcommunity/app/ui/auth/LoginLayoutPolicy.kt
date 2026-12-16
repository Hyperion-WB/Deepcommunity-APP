package top.deepcommunity.app.ui.auth

internal data class LoginLayout(
    val edgeDp: Int,
    val paneDp: Int,
    val gapDp: Int,
    val compact: Boolean,
    val stackBrand: Boolean,
    val providerRow: Boolean
)

/** Keyboard insets are removed before supplying the viewport height. Never reduce font size. */
internal fun loginLayout(widthDp: Float, heightDp: Float, fontScale: Float): LoginLayout {
    val wideEnough = minOf(widthDp, 460f)
    val compact = wideEnough < 350f || heightDp < 630f || fontScale >= 1.25f
    return LoginLayout(
        edgeDp = if (wideEnough < 330f) 14 else 22,
        paneDp = if (compact) 14 else 20,
        gapDp = if (compact) 12 else 17,
        compact = compact,
        stackBrand = wideEnough < 286f || (fontScale >= 1.55f && wideEnough < 390f),
        providerRow = wideEnough >= 365f && fontScale <= 1.2f
    )
}
