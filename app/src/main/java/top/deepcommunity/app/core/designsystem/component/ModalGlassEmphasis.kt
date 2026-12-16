package top.deepcommunity.app.core.designsystem.component

internal enum class ModalGlassEmphasis { Standard, Reading }

internal fun liquidDialogFaceOpacity(
    dark: Boolean,
    nativeBlur: Boolean,
    emphasis: ModalGlassEmphasis = ModalGlassEmphasis.Standard
): Float = when {
    emphasis == ModalGlassEmphasis.Reading && !nativeBlur -> if (dark) .98f else .97f
    emphasis == ModalGlassEmphasis.Reading -> if (dark) .94f else .93f
    !nativeBlur -> if (dark) .97f else .96f
    dark -> .79f
    else -> .74f
}
