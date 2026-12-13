package top.deepcommunity.app.core.update

import org.junit.Assert.*
import org.junit.Test

class ReleasePolicyTest {
    private val sha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val payload = """{
      "tag_name":"v2.10.0","draft":false,"prerelease":false,
      "assets":[{"name":"DeepCommunity.apk","size":3,"state":"uploaded","digest":"sha256:$sha",
      "browser_download_url":"https://github.com/Hyperion-WB/Deepcommunity-APP/releases/download/v2.10.0/DeepCommunity.apk"}]
    }"""

    @Test fun onlyHigherStableVersions() {
        assertTrue(isNewer("2.10.0", "2.9.9"))
        assertTrue(isNewer("3.0.0", "2.10.0"))
        for (tag in listOf("2.9.9", "2.9.8", "2.10", "3.0.0-preview", "3.00.0", "3.0.0+1", "99999999999.0.0")) {
            assertFalse(isNewer(tag, "2.9.9"))
        }
        assertFalse(isNewer("3.0.0", "2.0.0-preview"))
        assertNull(selectRelease(payload, "2.10.0"))
        assertNull(selectRelease(payload.replace("\"draft\":false", "\"draft\":true"), "2.0.0"))
        assertNull(selectRelease(payload.replace("\"prerelease\":false", "\"prerelease\":true"), "2.0.0"))
    }

    @Test fun onlyOfficialAssetAndSingleTrustedCdn() {
        assertNotNull(selectRelease(payload, "2.0.0"))
        for (invalid in listOf(
            payload.replace("DeepCommunity.apk", "Other.apk"),
            payload.replace("github.com", "github.com.invalid"),
            payload.replace("https:", "http:"),
            payload.replace("/v2.10.0/", "/v2.9.0/"),
            payload.replace(sha, "bad"),
            payload.replace("\"size\":3", "\"size\":300000000")
        )) assertThrows(IllegalArgumentException::class.java) { selectRelease(invalid, "2.0.0") }
        val url = "https://release-assets.githubusercontent.com/github-production-release-asset/1449288900/b7e9a643-2823-4a8b-9624-551e28a37e68?sig=signed"
        assertTrue(trustedCdn(url))
        for (bad in listOf(
            url.replace("https", "http"), url.replace(".com/", ".com.invalid/"),
            url.replace(".com/", ".com@evil.org/"), url.replace(".com/", ".com:444/"),
            url.replace("/1449288900/", "/123/"), url.replace("/1449288900/", "/../"), url + "#fragment"
        )) assertFalse(trustedCdn(bad))
    }

    @Test fun exactDigestLengthAndUpgradeIdentity() {
        val release = requireNotNull(selectRelease(payload, "2.0.0"))
        assertTrue(release.matchesDownload(3, "abc".toByteArray().sha256()))
        assertFalse(release.matchesDownload(2, sha))
        assertFalse(release.matchesDownload(3, "abd".toByteArray().sha256()))
        fun valid(pkg: String = APP_ID, version: String = "2.10.0", code: Long = 9,
                  old: String? = RELEASE_CERT, new: String? = RELEASE_CERT) =
            validUpgrade(release, "2.0.0", 8, old, pkg, version, code, new)
        assertTrue(valid())
        assertFalse(valid(code = 8))
        assertFalse(valid(pkg = "$APP_ID.preview"))
        assertFalse(valid(version = "2.10.1"))
        assertFalse(valid(old = null))
        assertFalse(valid(new = sha))
        assertFalse(valid(old = sha, new = sha))
    }

    @Test fun throttleExpiresAfterFullDay() {
        assertFalse(freshCheck(100, 0))
        assertFalse(freshCheck(99, 100))
        assertTrue(freshCheck(CHECK_INTERVAL + 99, 100))
        assertFalse(freshCheck(CHECK_INTERVAL + 100, 100))
    }

    @Test fun manualChecksDoNotUseTheFullDayThrottle() {
        assertTrue(recentManualResult(31_000, 2_000))
        assertFalse(recentManualResult(32_000, 2_000))
        assertFalse(recentManualResult(1_999, 2_000))
        assertFalse(recentManualResult(1_000, 0))
        assertTrue(freshCheck(32_000, 2_000))
    }

    @Test fun fallbackAcceptsOnlyOfficialLatestRedirect() {
        val latest = "https://github.com/$REPOSITORY/releases/tag/v2.10.0"
        assertEquals("2.10.0", latestRedirectVersion(latest))
        for (invalid in listOf(latest.replace("https:", "http:"), latest.replace("github.com", "github.com.attacker.invalid"),
            latest.replace(REPOSITORY, "Elsewhere/App"), latest + "#fragment", latest + "?other=1",
            latest + "-preview", latest + "/extra", latest.replace("v2.10.0", "v02.10.0"))) {
            assertNull(latestRedirectVersion(invalid))
        }
    }

    @Test fun fallbackChecksOnlyOneExactApkDigestAndABoundedFile() {
        assertEquals(sha, releaseChecksumSidecar("$sha  DeepCommunity.apk\n"))
        assertEquals(sha, releaseChecksumSidecar("$sha *DeepCommunity.apk\r\n"))
        assertNull(releaseChecksumSidecar("$sha  other.apk"))
        assertNull(releaseChecksumSidecar("$sha  DeepCommunity.apk\n$sha  DeepCommunity.apk"))
        assertNull(releaseChecksumSidecar("$sha  ../DeepCommunity.apk"))
        assertFalse(validAssetSize(0))
        assertFalse(validAssetSize(200L * 1024 * 1024 + 1))
        assertTrue(validAssetSize(4_700_000))
    }

}
