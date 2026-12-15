package top.deepcommunity.app.core.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import top.deepcommunity.app.core.common.Constants

private val communityOrigin = Constants.BASE_URL.toHttpUrl()

/** Only the configured HTTPS origin may receive or refresh the app session.
 * This also applies to image loaders and to auth retries after redirects. */
internal fun HttpUrl.isCommunityOrigin(): Boolean =
    scheme == "https" && scheme == communityOrigin.scheme && host == communityOrigin.host &&
        port == communityOrigin.port && username.isEmpty() && password.isEmpty()
