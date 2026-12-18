package top.deepcommunity.app.ui.chat

/** This API returns both timestamps in epoch milliseconds; only their difference matters. */
internal fun validDrawGuessRemainingMillis(endsAtMs: Long, serverNowMs: Long): Long {
    if (endsAtMs <= serverNowMs || serverNowMs <= 0L) return 0L
    return (endsAtMs - serverNowMs).takeIf { it <= 3_600_000L } ?: 0L
}
