package top.deepcommunity.app.ui.common

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import top.deepcommunity.app.core.common.Constants
import java.util.Locale

/** Only this first-party origin receives the in-app session. */
internal object WebFallbackPolicy {
    private val origin = requireNotNull(Constants.BASE_URL.toHttpUrlOrNull())
    private val privateKeys = setOf("access_token", "refresh_token", "token", "id_token", "session_token")
    const val bootstrapPath = "/__deepcommunity_app_session__"
    val bootstrapUrl = origin.newBuilder().encodedPath(bootstrapPath).build().toString()

    private fun httpsUrl(raw: String): HttpUrl? = raw.toHttpUrlOrNull()?.takeIf { url ->
        url.isHttps && url.username.isEmpty() && url.password.isEmpty() &&
            url.queryParameterNames.none { it.lowercase(Locale.ROOT) in privateKeys } &&
            !url.fragment.orEmpty().contains(Regex("(?i)(^|[?&#])(access_token|refresh_token|id_token|session_token|token)="))
    }

    fun firstParty(raw: String): HttpUrl? = httpsUrl(raw)?.takeIf {
        it.host == origin.host && it.port == origin.port && it.encodedPath != bootstrapPath
    }

    fun external(raw: String): HttpUrl? = httpsUrl(raw)?.takeIf { it.encodedPath != bootstrapPath }

    fun isShortSession(value: String): Boolean = value.length in 20..8192 &&
        Regex("[A-Za-z0-9_-]+[.][A-Za-z0-9_-]+[.][A-Za-z0-9_-]+").matches(value)
}
