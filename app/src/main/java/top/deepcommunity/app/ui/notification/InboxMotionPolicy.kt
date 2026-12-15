package top.deepcommunity.app.ui.notification

// Matches the existing PostApi.getNotificationDetails page size.
private const val FirstDetailPageSize = 6

internal fun inboxDetailSlots(total: Int, loaded: Int, loading: Boolean): Int =
    if (loaded == 0 && loading) total.coerceIn(0, FirstDetailPageSize) else loaded.coerceAtLeast(0)

internal enum class InboxSwipeStage { REST, REVEAL_DELETE, DEEP_DELETE, READ }

/** Hysteresis prevents buzz when a finger wobbles at an already-crossed boundary. */
internal fun inboxSwipeStage(
    drag: Float,
    width: Float,
    reveal: Float,
    was: InboxSwipeStage,
    readAllowed: Boolean
): InboxSwipeStage {
    if (width <= 0f || reveal <= 0f) return InboxSwipeStage.REST
    val hysteresis = reveal * .095f
    val deep = -(width * .68f).coerceAtLeast(reveal * .72f)
    val edge = -reveal / 2f
    val read = reveal * .70f
    return when {
        drag <= deep + (if (was == InboxSwipeStage.DEEP_DELETE) hysteresis else 0f) -> InboxSwipeStage.DEEP_DELETE
        drag <= edge + (if (was == InboxSwipeStage.REVEAL_DELETE || was == InboxSwipeStage.DEEP_DELETE) hysteresis else 0f) ->
            InboxSwipeStage.REVEAL_DELETE
        readAllowed && drag >= read - (if (was == InboxSwipeStage.READ) hysteresis else 0f) ->
            InboxSwipeStage.READ
        else -> InboxSwipeStage.REST
    }
}

/** A slow detail page may have been requested before a visible child was read. */
internal fun <T> mergeInboxDetails(visible: List<T>, received: List<T>, id: (T) -> String): List<T> {
    val known = visible.mapTo(HashSet(), id)
    return visible + received.filter { known.add(id(it)) }
}
