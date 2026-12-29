package top.deepcommunity.app.core.network

// Only the generation, never credentials, is put in an OkHttp request tag.
internal data class RequestEpoch(val value: Long)
internal data class SessionStamp(val generation: Long, val token: String) {
    override fun toString() = "SessionStamp(redacted)"
}
internal enum class Retry401 { STOP, USE_ROTATED_TOKEN, REFRESH }
internal fun retry401(epoch: RequestEpoch?, bearer: String?, session: SessionStamp?, alreadyRetried: Boolean): Retry401 {
    if (alreadyRetried || session == null || epoch?.value != session.generation || bearer.isNullOrBlank()) return Retry401.STOP
    if (!bearer.startsWith("Bearer ") || bearer.length <= "Bearer ".length) return Retry401.STOP
    return if (bearer == "Bearer " + session.token) Retry401.REFRESH else Retry401.USE_ROTATED_TOKEN
}
internal fun refreshDefinitivelyDenied(code: Int): Boolean = code == 401 || code == 403

// A chat read can be queued behind a concurrent token rotation. Only accept
// credentials issued to this same login, never transplant a different caller.
internal fun chatReadStamp(method: String, bearer: String?, current: SessionStamp?, prior: String?): SessionStamp? {
    if (method != "GET" || current == null || bearer == null) return null
    return current.takeIf { bearer == "Bearer " + it.token || (prior != null && bearer == "Bearer " + prior) }
}
