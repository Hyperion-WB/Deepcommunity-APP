package top.deepcommunity.app.ui.chat

enum class GroupGameResumeKind { Undercover, DrawGuess }

data class GroupGameResumePoint(
    val kind: GroupGameResumeKind,
    val gameId: String,
    val roundKey: String,
    val draft: String = "",
) {
    fun safeDraft(currentRoundKey: String, mayWrite: Boolean): String =
        draft.takeIf { mayWrite && roundKey == currentRoundKey }.orEmpty()
}

internal data class ScopedGroupGameResume(
    val accountId: String,
    val roomId: String,
    val point: GroupGameResumePoint,
) {
    fun belongsTo(viewer: String?, room: String, isGroup: Boolean): Boolean =
        isGroup && accountId.isNotBlank() && accountId == viewer && roomId.isNotBlank() && roomId == room
}

internal fun scopedGroupGameResume(
    viewer: String?, roomId: String, point: GroupGameResumePoint,
): ScopedGroupGameResume? {
    if (viewer.isNullOrBlank() || roomId.isBlank() || point.gameId.isBlank() || point.roundKey.isBlank()) return null
    val limit = if (point.kind == GroupGameResumeKind.Undercover) 100 else 64
    val safe = point.draft.takeIf { it.codePointCount(0, it.length) <= limit }.orEmpty()
    return ScopedGroupGameResume(viewer, roomId, point.copy(draft = safe))
}

internal fun String.isUndercoverResumablePhase(): Boolean =
    this in setOf("lobby", "speaking", "tie_speaking", "voting", "tie_voting")

internal fun groupGameResumeDefinitelyUnavailable(code: Int?): Boolean =
    code in setOf(403, 404, 410)

internal fun matchesResumeGame(expectedId: String, liveId: String?): Boolean =
    expectedId.isNotBlank() && liveId != null && expectedId == liveId
