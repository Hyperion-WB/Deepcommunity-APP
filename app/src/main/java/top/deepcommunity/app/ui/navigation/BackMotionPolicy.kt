package top.deepcommunity.app.ui.navigation

internal const val PREDICTIVE_BACK_DEFAULT = false

// Android 13's public callback sees only the committed Back. Android 14
// adds in-progress swipe callbacks, subject to user/system gesture settings.
internal fun supportsDestinationBackPreview(api: Int) = api >= 34

internal fun captureCommittedBack(api: Int, previewEnabled: Boolean, isCurrent: Boolean, hasPrevious: Boolean) =
    supportsDestinationBackPreview(api) && !previewEnabled && isCurrent && hasPrevious
