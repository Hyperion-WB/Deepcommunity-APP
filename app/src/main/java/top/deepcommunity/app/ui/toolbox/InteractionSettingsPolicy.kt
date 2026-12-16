package top.deepcommunity.app.ui.toolbox

import top.deepcommunity.app.ui.navigation.supportsDestinationBackPreview

internal data class InteractionBackSwitch(val available: Boolean, val checked: Boolean)

/** Old Android versions cannot preview the destination, but do not erase the
 * saved setting (for example, after restoring on a different OS version). */
internal fun interactionBackSwitch(api: Int, saved: Boolean): InteractionBackSwitch {
    val available = supportsDestinationBackPreview(api)
    return InteractionBackSwitch(available, available && saved)
}
