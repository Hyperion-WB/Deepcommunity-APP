package top.deepcommunity.app.ui.geng

import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val MaxRevision = 999_999_999

@Serializable internal data class GengPendingMutation(
    val revision: Int,
    val uuid: String,
    val route: String,
    val payload: JsonObject,
    val beforeDraws: Int? = null,
    val count: Int? = null,
    val mailId: String? = null,
) {
    fun wire(): JsonObject = buildJsonObject {
        payload.forEach { (key, value) -> put(key, value) }
        put("revision", revision)
        put("request_id", uuid)
    }
}

/** Summary is a response projection only. Never rebuild a pending battle or its UUID on restart. */
internal fun GengPendingMutation.isRestorable(): Boolean =
    route in setOf("action", "action_summary", "mail", "redeem", "visibility") &&
        (route != "mail" || runCatching { UUID.fromString(mailId) }.isSuccess) &&
        (route != "action_summary" || payload.value("type") == "battle" && payload.value("mode") == "story") &&
        (count == null || route == "action" && count in setOf(1, 10) && beforeDraws != null) &&
        revision in 0..MaxRevision && runCatching { UUID.fromString(uuid) }.isSuccess

internal fun GengSnapshot.canRecruit(count: Int): Boolean =
    count in setOf(1, 10) && !view.offlineAuto.flag("active") && revision in 0 until MaxRevision && revision == view.revision &&
        view.wallet.tickets >= count && if (count == 1) view.pity.single else view.pity.ten

internal fun GengSnapshot.recruitMutation(count: Int, uuid: String = UUID.randomUUID().toString()): GengPendingMutation? =
    if (!canRecruit(count)) null else GengPendingMutation(
        revision, uuid, "action", buildJsonObject { put("type", "recruit"); put("count", count) },
        beforeDraws = view.pity.draws, count = count,
    )

/** Replayed receipts return the latest view, not necessarily the original draw. */
internal fun GengPendingMutation.ownReceipt(result: GengSnapshot): List<GengRecruitResult>? {
    val quantity = count ?: return null
    val before = beforeDraws ?: return null
    return result.view.recruitResults.takeIf {
        result.revision > revision && result.view.pity.draws.toLong() == before.toLong() + quantity &&
            it.size == quantity
    }
}

internal fun GengSnapshot.validResponse(after: Int? = null): Boolean =
    revision in 0..MaxRevision && view.revision == revision && view.wallet.tickets >= 0 &&
        view.pity.draws >= 0 && (after == null || revision > after)

/** Only gameplay actions have a server-side settlement fence. Mail/redeem/settings use
 * their own idempotent endpoint with the original UUID; never send them as fake actions. */
internal fun GengPendingMutation.canReconcile(): Boolean = route == "action" || route == "action_summary"

internal fun GengSnapshot.validReconciliation(attempt: GengPendingMutation): Boolean =
    attempt.canReconcile() && validResponse() && when (settlement) {
        "settled", "superseded" -> revision > attempt.revision
        "not_settled" -> revision >= attempt.revision
        else -> false
    }

/** The server computes the actual affordable count and all costs. Missing or inconsistent
 * projections disable batch upgrade; no local formula or chain of paid requests. */
internal fun GengHero.affordableUpgradeBatch(wallet: GengWallet): GengUpgradeBatch? =
    upgradeBatch?.takeIf { batch ->
        canUpgrade && level in 1..199 && batch.count in 1..10 &&
            batch.targetLevel == level + batch.count && batch.targetLevel <= 200 &&
            batch.cost.number("coins") in 1..wallet.coins &&
            batch.cost.number("experience") in 1..wallet.experience
    }
