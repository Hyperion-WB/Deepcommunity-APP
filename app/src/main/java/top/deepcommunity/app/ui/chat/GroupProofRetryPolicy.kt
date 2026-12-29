package top.deepcommunity.app.ui.chat

/** Only one bounded retry of a read-only membership proof. Authorization
 * denials, quota errors and a successful response without membership are
 * definitive and must not be retried as transient transport failures. */
internal fun retryTransientGroupProof(code: Int?): Boolean =
    code == null || code in setOf(408, 425, 502, 503, 504)
