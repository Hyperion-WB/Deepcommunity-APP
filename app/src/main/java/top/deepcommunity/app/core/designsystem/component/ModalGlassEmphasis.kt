package top.deepcommunity.app.core.designsystem.component

internal enum class ModalGlassEmphasis { Standard, Reading }

internal fun liquidDialogFaceOpacity(
    dark: Boolean,
    nativeBlur: Boolean,
    emphasis: ModalGlassEmphasis = ModalGlassEmphasis.Standard
): Float = when {
    emphasis == ModalGlassEmphasis.Reading && !nativeBlur -> if (dark) .99f else .985f
    emphasis == ModalGlassEmphasis.Reading -> if (dark) .96f else .955f
    !nativeBlur -> if (dark) .97f else .96f
    dark -> .93f
    else -> .92f
}

/** Dense sheets are unblurred: opt in without changing the other sheets or underlying chrome. */
internal fun sheetFaceOpacity(dark: Boolean, base: Float, emphasis: ModalGlassEmphasis): Float =
    if (emphasis == ModalGlassEmphasis.Reading) maxOf(base, liquidDialogFaceOpacity(dark, false, emphasis))
    else base
