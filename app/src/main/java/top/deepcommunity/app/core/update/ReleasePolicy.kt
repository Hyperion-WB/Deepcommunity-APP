package top.deepcommunity.app.core.update

import java.net.URI
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val APP_ID = "top.deepcommunity.app"
internal const val REPOSITORY = "Hyperion-WB/Deepcommunity-APP"
internal const val APK_NAME = "DeepCommunity.apk"
internal const val RELEASE_CERT = "be01f1d03b93571a4287d7713ff43144c18039b46134ea8586fa7fe4237866d5"
internal const val CHECK_INTERVAL = 86_400_000L
internal const val RELEASES_PAGE = "https://github.com/$REPOSITORY/releases/latest"
private val cdnPath = Regex("/github-production-release-asset/1449288900/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
private val versionPattern = Regex("""(?:0|[1-9][0-9]{0,8})(?:\.(?:0|[1-9][0-9]{0,8})){2}""")
private val digestPattern = Regex("sha256:[0-9a-f]{64}")
private val json = Json { ignoreUnknownKeys = true }

internal data class Release(val version: String, val bytes: Long, val sha256: String) {
    val url get() = downloadUrl(version)
    fun matchesDownload(received: Long, digest: String) = received == bytes && digest == sha256
}

internal fun downloadUrl(version: String) =
    "https://github.com/$REPOSITORY/releases/download/v$version/$APK_NAME"

@Serializable
private data class GitHubRelease(
    val tag_name: String, val prerelease: Boolean, val draft: Boolean,
    val assets: List<GitHubAsset>
)

@Serializable
private data class GitHubAsset(
    val name: String, val state: String, val size: Long,
    val browser_download_url: String, val digest: String? = null
)

internal fun isNewer(version: String, installed: String): Boolean {
    if (!versionPattern.matches(version) || !versionPattern.matches(installed)) return false
    for ((next, current) in version.split('.').zip(installed.split('.'))) {
        if (next != current) return next.toInt() > current.toInt()
    }
    return false
}

internal fun selectRelease(payload: String, installed: String): Release? {
    val release = json.decodeFromString<GitHubRelease>(payload)
    if (release.draft || release.prerelease || !release.tag_name.startsWith("v")) return null
    val version = release.tag_name.drop(1)
    if (!isNewer(version, installed)) return null
    val asset = requireNotNull(release.assets.singleOrNull { it.name == APK_NAME })
    require(asset.state == "uploaded" && validAssetSize(asset.size))
    require(asset.browser_download_url == downloadUrl(version))
    val digest = requireNotNull(asset.digest)
    require(digestPattern.matches(digest))
    return Release(version, asset.size, digest.removePrefix("sha256:"))
}

// Only the official GitHub latest page can identify a stable tag. The APK path
// is then constructed locally, never from an HTML form or a supplied link.
internal fun latestRedirectVersion(location: String): String? = runCatching {
    val uri = URI(location)
    val prefix = "/$REPOSITORY/releases/tag/v"
    require(uri.scheme == "https" && uri.rawAuthority == "github.com" &&
        uri.rawQuery == null && uri.rawFragment == null && uri.rawPath.startsWith(prefix))
    uri.rawPath.removePrefix(prefix).takeIf(versionPattern::matches)
}.getOrNull()

internal fun releaseChecksumSidecar(body: String): String? =
    Regex("""([0-9a-f]{64})[ 	]+\*?DeepCommunity[.]apk""")
        .matchEntire(body.trim())?.groupValues?.get(1)

internal fun validAssetSize(bytes: Long) = bytes in 1..(200L * 1024 * 1024)

internal fun recentManualResult(now: Long, resolvedAt: Long) =
    resolvedAt > 0 && now - resolvedAt in 0L until 30_000L

internal fun trustedCdn(url: String): Boolean = runCatching {
    val uri = URI(url)
    uri.scheme == "https" && uri.rawAuthority == "release-assets.githubusercontent.com" &&
        uri.rawFragment == null && cdnPath.matches(uri.rawPath)
}.getOrDefault(false)

internal fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
internal fun ByteArray.sha256() = MessageDigest.getInstance("SHA-256").digest(this).hex()

internal fun freshCheck(now: Long, checked: Long): Boolean =
    checked > 0L && now - checked in 0L until CHECK_INTERVAL

internal fun validUpgrade(
    release: Release, installed: String, oldCode: Long, oldCert: String?,
    packageName: String, version: String?, code: Long, cert: String?
): Boolean = packageName == APP_ID && version != null && version == release.version && isNewer(version, installed) &&
    code > oldCode && oldCert == RELEASE_CERT && cert == oldCert
