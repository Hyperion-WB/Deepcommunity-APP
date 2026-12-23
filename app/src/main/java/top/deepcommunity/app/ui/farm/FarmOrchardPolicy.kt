package top.deepcommunity.app.ui.farm

import top.deepcommunity.app.data.model.*

/** Verify the exact visible snapshot at submission, not just a recyclable plot index.
 * The server remains authoritative for feed tokens, money and actual tree mutations. */
internal fun FarmSnapshot.validOrchardRequest(request: FarmOrchardRequest): Boolean {
    val orchard = this.orchard ?: return false
    if (request.plotId !in orchard.plots.indices || request.plotId !in 0..7) return false
    val tree = orchard.plots[request.plotId]
    val restricted = jail?.case != null
    return when (request.action) {
        "plant" -> !restricted && tree == null &&
            request.species?.let { orchard.catalog[it]?.price?.let { cost -> cost >= 0 && cost <= state.coins } } == true
        "harvest" -> tree != null && tree.ready > 0
        "prune" -> tree?.canPrune == true
        "remove" -> tree != null
        "fertilize" -> request.itemId?.let { item ->
            tree?.feedingOrder(request.plotId, item, state.barn.consumables, restricted) == request
        } == true
        else -> false
    }
}

/** Refreshed or replaced data always needs a fresh confirmation, even if it looks similar. */
internal fun FarmSnapshot.matchesOrchardConfirmation(
    expected: FarmSnapshot, expectedOwner: String?, actualOwner: String?, request: FarmOrchardRequest,
): Boolean = this === expected && expectedOwner != null && actualOwner == expectedOwner && validOrchardRequest(request)
