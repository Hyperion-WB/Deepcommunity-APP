package top.deepcommunity.app.ui.chat

import kotlin.math.abs
import top.deepcommunity.app.data.model.IdiomFairPlayDto

private const val MAX_IDIOM_COOLDOWN_SECONDS = 15

/**
 * Server seconds are rounded up, so a poll can shift the implied deadline
 * by a fraction of a second. Keep an existing deadline when it is the same
 * guard rather than restarting the clock on every refresh. Use elapsed time
 * rather than wall-clock time.
 */
internal data class IdiomCooldown(
    val gameId: String,
    val deadlineMs: Long,
    val totalSeconds: Int,
    val serverGuard: Boolean,
    val challengeId: String? = null,
    val challengeDeadlineMs: Long = 0
) {
    fun remainingMs(nowMs: Long): Long = (deadlineMs - nowMs).coerceAtLeast(0)
    fun active(nowMs: Long): Boolean = remainingMs(nowMs) > 0
    fun validChallenge(nowMs: Long): String? =
        challengeId?.takeIf { nowMs < challengeDeadlineMs && active(nowMs) }
}

internal fun applyIdiomRetryAfter(
    current: IdiomCooldown?,
    gameId: String?,
    retrySeconds: Int?,
    nowMs: Long
): IdiomCooldown? {
    if (gameId.isNullOrBlank()) return null
    val previous = current?.takeIf { it.gameId == gameId && it.active(nowMs) }
    val wait = (retrySeconds ?: 5).coerceIn(1, MAX_IDIOM_COOLDOWN_SECONDS)
    val deadline = nowMs + wait * 1000L
    if (previous != null && (previous.serverGuard || abs(previous.deadlineMs - deadline) < 1500L)) {
        return previous
    }
    return IdiomCooldown(gameId, deadline, wait, serverGuard = false)
}

internal fun applyIdiomFairPlay(
    current: IdiomCooldown?,
    gameId: String?,
    feedback: IdiomFairPlayDto?,
    nowMs: Long
): IdiomCooldown? {
    if (gameId.isNullOrBlank()) return null
    val previous = current?.takeIf { it.gameId == gameId && it.active(nowMs) }
    // An older server may not have fair_play at all. Honor a Retry-After
    // already observed, rather than enabling the button prematurely.
    if (feedback == null) return previous
    val wait = feedback.cooldownSeconds.coerceIn(0, MAX_IDIOM_COOLDOWN_SECONDS)
    if (wait == 0) return previous?.takeUnless { it.serverGuard }
    val candidate = nowMs + wait * 1000L
    val challenge = feedback.challengeId?.takeIf {
        feedback.challengeKind == "local" && feedback.challengeSeconds > 0 &&
            it.length in 8..64 && it.all { c -> c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '-' || c == '_' }
    }
    // If the challenge vanishes after two failed attempts it must not
    // restart the timer. A different challenge really is a new guard.
    val sameWindow = previous != null &&
        (previous.challengeId == challenge || previous.challengeId == null || challenge == null) &&
        abs(previous.deadlineMs - candidate) < 1500L
    val deadline = if (sameWindow) previous!!.deadlineMs else candidate
    val total = feedback.cooldownTotal.coerceIn(1, MAX_IDIOM_COOLDOWN_SECONDS).coerceAtLeast(wait)
    val challengeDeadline = if (challenge != null) {
        val proposed = nowMs + feedback.challengeSeconds.coerceIn(1, MAX_IDIOM_COOLDOWN_SECONDS) * 1000L
        minOf(deadline, proposed, previous?.takeIf {
            it.challengeId == challenge && it.challengeDeadlineMs > nowMs
        }?.challengeDeadlineMs ?: Long.MAX_VALUE)
    } else 0L
    return IdiomCooldown(gameId, deadline, total, serverGuard = true, challengeId = challenge, challengeDeadlineMs = challengeDeadline)
}

internal fun normalizeIdiomChallengeAnswer(value: String): String =
    value.uppercase(java.util.Locale.ROOT)
        .filter { it in 'A'..'Z' || it in '0'..'9' }
        .take(5)

internal fun applyIdiomVerified(
    current: IdiomCooldown?,
    gameId: String?,
    passed: Boolean,
    feedback: IdiomFairPlayDto?,
    nowMs: Long
): IdiomCooldown? =
    if (passed && (feedback?.cooldownSeconds ?: 0) <= 0) null
    else applyIdiomFairPlay(current, gameId, feedback, nowMs)
