package top.deepcommunity.app.ui.auth

internal const val LoginLensWidthDp = 184
internal const val LoginLensHeightDp = 38
internal const val LoginOpticsSettleMs = 110L
internal const val LoginLensBlend = .87f

internal fun loginReadabilityVeil(dark: Boolean): Float = if (dark) .58f else .42f

internal enum class LoginAlternativeLens { None, FirstProvider, WebsiteQr }

internal data class LoginOpticsBudget(
    val emblem: Boolean,
    val primary: Boolean,
    val alternate: LoginAlternativeLens,
    val alternateSampled: Boolean,
) {
    val sampleCount: Int
        get() = (if (emblem) 1 else 0) + (if (primary) 1 else 0) +
            (if (alternateSampled) 1 else 0)
}

/** No filter on software/battery/low-memory fallback or while the viewport moves. */
internal fun loginOpticsBudget(
    sdk: Int,
    hardwareSceneAvailable: Boolean,
    viewportSettled: Boolean,
    hasProvider: Boolean,
    hasWebsiteQr: Boolean,
    alternateEnabled: Boolean
): LoginOpticsBudget {
    val active = sdk >= 33 && hardwareSceneAvailable && viewportSettled
    // Keep the same chosen shoulder in the no-effect version.
    val alternate = when {
        hasWebsiteQr -> LoginAlternativeLens.WebsiteQr
        hasProvider -> LoginAlternativeLens.FirstProvider
        else -> LoginAlternativeLens.None
    }
    return LoginOpticsBudget(active, active, alternate, active && alternateEnabled && alternate != LoginAlternativeLens.None)
}
