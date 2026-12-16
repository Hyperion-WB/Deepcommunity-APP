package top.deepcommunity.app.core.navigation

import java.net.URI
import java.util.Locale

internal class ExternalWebLink(val uri: URI, val authority: String, val origin: String, val https: Boolean) {
    val destination: String get() = uri.toASCIIString()
    override fun toString(): String = "ExternalWebLink([redacted])"
}

internal fun externalWebLink(raw: String, allowBare: Boolean = false): ExternalWebLink? {
    if (raw.length > 4096 || raw.any {
            it.isISOControl() || it == '\\' || Character.getType(it) == Character.FORMAT.toInt()
        }) return null
    val value = raw.trim()
    if (value.isEmpty()) return null
    val bareHost = value.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
    val target = if (allowBare && "://" !in value && '.' in bareHost) "https://$value" else value
    val parsed = runCatching { URI(target) }.getOrNull() ?: return null
    val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return null
    val uri = URI(scheme + target.substring(parsed.scheme.length))
    if (scheme != "https" && scheme != "http") return null
    val host = uri.host?.lowercase(Locale.ROOT) ?: return null
    if (uri.rawUserInfo != null || host.endsWith('.') ||
        (uri.port != -1 && uri.port !in 1..65535)) return null
    val authority = host + if (uri.port != -1) ":${uri.port}" else ""
    if (!authority.equals(uri.rawAuthority, ignoreCase = true)) return null
    return ExternalWebLink(uri, authority, "$scheme://$authority", scheme == "https")
}

internal fun shouldRememberExternalSite(link: ExternalWebLink, checked: Boolean, launched: Boolean): Boolean =
    link.https && checked && launched
