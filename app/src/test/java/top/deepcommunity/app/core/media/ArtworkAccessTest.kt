package top.deepcommunity.app.core.media

import kotlinx.coroutines.runBlocking
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.designsystem.component.avatarFrameArtUrl
import top.deepcommunity.app.data.model.OfficialStickerCatalog
import top.deepcommunity.app.data.model.OfficialStickerSeries
import top.deepcommunity.app.data.model.StickerItemDto
import top.deepcommunity.app.data.repository.OfficialStickerCache
import java.util.concurrent.TimeUnit

class ArtworkAccessTest {
    private val origin = Constants.BASE_URL.trimEnd('/')
    private fun catalog(vararg items: StickerItemDto) =
        OfficialStickerCatalog(listOf(OfficialStickerSeries("pack", "Pack", items.toList())))
    private val animated = StickerItemDto("a", "/uploads/stickers/anim.webp",
        "/uploads/stickers/anim-poster.webp", isAnimated = true)
    private fun access(url: String, index: OfficialArtworkIndex = OfficialArtworkIndex(),
        face: Boolean = false, loggedIn: Boolean = true, headers: Boolean = false) =
        artworkAccess(url, headers, face, loggedIn, index)

    @Test fun verifiedCatalogAndRendererAgree_withoutBulkFetchingImages() = runBlocking {
        var calls = 0
        val repo = OfficialStickerCache()
        repeat(2) { repo.load { calls++; Resource.Success(catalog(animated)) } }
        assertEquals(1, calls)
        assertEquals(ArtworkAccess.ANONYMOUS, artworkAccess(animated.finalThumbUrl, false, false, true))
        assertEquals(ArtworkAccess.ANONYMOUS, artworkAccess(animated.finalUrl, false, false, false))
    }

    @Test fun exactUrlAndVersionRequired_andRetiredEntriesExpire() {
        var now = 0L
        val index = OfficialArtworkIndex { now }
        val frame = avatarFrameArtUrl("year_2030", true)!!
        assertEquals(ArtworkAccess.ANONYMOUS, access(frame, index))
        assertEquals(ArtworkAccess.UNCACHED, access(frame.replace("?v=", "?revision="), index))
        assertEquals(ArtworkAccess.UNCACHED, access(animated.finalUrl, index))
        index.replace(catalog(animated))
        listOf(animated.finalUrl, animated.finalThumbUrl).forEach { assertEquals(ArtworkAccess.ANONYMOUS, access(it, index)) }
        listOf(animated.finalUrl + "?sig=personal", animated.finalUrl + "#fragment",
            animated.finalUrl.replace("https:", "http:"), animated.finalUrl.replace("deepcommunity.top", "third.invalid"),
            origin + "/uploads/stickers/personal.png", origin + "/api/chat/groups/1/gallery",
            origin + "/uploads/draw/1.webp", "content://picker/item", "file:///data/local/private.png"
        ).forEach { assertEquals(ArtworkAccess.UNCACHED, access(it, index)) }
        assertEquals(ArtworkAccess.UNCACHED, access(animated.finalUrl, index, headers = true))
        now = TimeUnit.MINUTES.toNanos(5)
        assertEquals(ArtworkAccess.UNCACHED, access(animated.finalUrl, index))
        index.replace(catalog())
        assertEquals(ArtworkAccess.UNCACHED, access(animated.finalThumbUrl, index))
    }

    @Test fun bundledArtAndExplicitSignedInFacesAreSeparateFromChatMedia() {
        val face = origin + "/uploads/face-123.webp"
        assertEquals(ArtworkAccess.SESSION_AVATAR, access(face, face = true))
        assertEquals(ArtworkAccess.UNCACHED, access(face))
        assertEquals(ArtworkAccess.UNCACHED, access(face, face = true, loggedIn = false))
        assertEquals(ArtworkAccess.UNCACHED, access(face + "?key=test", face = true))
        assertEquals(ArtworkAccess.PACKAGED, access("file:///android_asset/identity-cards/amber.svg"))
    }

    @Test fun publicTransportNeverStoresAuthenticatedOrPersonalizedResponse() {
        fun response(vararg headers: Pair<String, String>, code: Int = 200): Response {
            val builder = Response.Builder().request(Request.Builder().url(origin).build())
                .protocol(Protocol.HTTP_1_1).code(code).message("fixture")
                .header("Content-Type", "image/webp")
            headers.forEach { builder.header(it.first, it.second) }
            return builder.build()
        }
        assertTrue(mayShareArtworkResponse(response("Vary" to "Accept-Encoding")))
        for (headers in listOf("Vary" to "Cookie", "Vary" to "*", "Set-Cookie" to "x=1",
            "Cache-Control" to "private", "Cache-Control" to "no-store", "Content-Type" to "text/html"))
            assertFalse(mayShareArtworkResponse(response(headers)))
        assertFalse(mayShareArtworkResponse(response(code = 403)))
        assertFalse(mayShareArtworkResponse(response(code = 302)))
    }

    @Test fun onlyExplicitFirstPartyImagesAndExactDerivativesHaveSessionCacheAccess() {
        val raw = origin + "/uploads/chat/example.jpg"
        val derivative = artworkThumbnailUrl(raw)!!
        assertEquals(top.deepcommunity.app.ui.chat.galleryThumbnail("/uploads/chat/example.jpg"), derivative)
        assertEquals(320, artworkDerivativePixels(319))
        assertEquals(640, artworkDerivativePixels(480))
        assertEquals(960, artworkDerivativePixels(900))
        assertTrue(sessionMediaUrl(artworkThumbnailUrl(raw, 640)!!))
        assertTrue(sessionMediaUrl(artworkThumbnailUrl(raw, 960)!!))
        assertNull(artworkThumbnailUrl(raw, 1000))
        assertEquals(ArtworkAccess.SESSION_MEDIA, artworkAccess(raw, false, false, true, sessionMedia = true))
        assertEquals(ArtworkAccess.SESSION_MEDIA, artworkAccess(derivative, false, false, true, sessionMedia = true))
        assertEquals(ArtworkAccess.UNCACHED, artworkAccess(derivative, false, false, false, sessionMedia = true))
        for (url in listOf(raw + "?signed=1", derivative + "&private=1", derivative.replace("w=320", "w=1000"),
            origin + "/uploads/../secret.jpg", origin + "/uploads/draw/private.jpg", "https://other.example/uploads/example.jpg"))
            assertEquals(ArtworkAccess.UNCACHED, artworkAccess(url, false, false, true, sessionMedia = true))
        assertNull(artworkThumbnailUrl(origin + "/uploads/abc.gif"))
        assertNull(artworkThumbnailUrl(origin + "/uploads/stickers/abc.webp"))
        assertEquals(listOf(5, 1, 6, 0, 7, 8), nearbyArtworkRows(listOf(2, 3, 4), 9, 4))
        assertTrue(nearbyArtworkRows(emptyList(), 100).isEmpty())
        assertNotEquals(sessionArtworkKey(ArtworkSession("a", 0), raw), sessionArtworkKey(ArtworkSession("b", 0), raw))
        assertEquals(sessionArtworkKey(ArtworkSession("a", 9), raw), sessionArtworkKey(ArtworkSession("a", 0), raw))
    }

    @Test fun localCacheHonorsServerFreshnessAndNeverPersistsNoStore() {
        fun response(cache: String, type: String = "image/webp", vary: String = "Accept-Encoding") =
            Response.Builder().request(Request.Builder().url(origin).build())
                .protocol(Protocol.HTTP_1_1).code(200).message("fixture")
                .header("Cache-Control", cache).header("Content-Type", type).header("Vary", vary).build()
        assertTrue(mayStoreSessionArtworkResponse(response("private, max-age=120")))
        assertTrue(mayStoreSessionArtworkResponse(response("public, max-age=3600")))
        assertFalse(mayStoreSessionArtworkResponse(response("private, no-store")))
        assertFalse(mayStoreSessionArtworkResponse(response("private, no-cache, max-age=120")))
        assertFalse(mayStoreSessionArtworkResponse(response("private, max-age=0")))
        assertFalse(mayStoreSessionArtworkResponse(response("private, max-age=120", "text/html")))
        assertFalse(mayStoreSessionArtworkResponse(response("private, max-age=120", vary = "Cookie")))
    }

    @Test fun sharedAvatarRendererCachesUuidPathsButNewAvatarNeverReusesOldKey() {
        val old = origin + "/uploads/2026/12/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa.webp"
        val new = origin + "/uploads/2026/12/bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb.webp"
        val owner = ArtworkSession("actual-logged-in-owner", 0)
        assertEquals(ArtworkAccess.SESSION_AVATAR, access(old, face = true))
        assertEquals(ArtworkAccess.SESSION_AVATAR, access(new, face = true))
        assertNotEquals(sessionArtworkKey(owner, old), sessionArtworkKey(owner, new))
        assertEquals(ArtworkAccess.UNCACHED, access(new + "?token=private", face = true))
        assertEquals(ArtworkAccess.UNCACHED, access("https://external.invalid/uploads/face.webp", face = true))
    }

    @Test fun onlyExplicitPublicTravelThumbnailsAndPreviewsAreAnonymous() {
        for (path in listOf("/assets/travel/beijing-sm.webp", "/assets/travel/beijing-return-preview.webp"))
            assertEquals(ArtworkAccess.ANONYMOUS, access(origin + path, loggedIn = false))
        for (path in listOf("/assets/travel/beijing.webp", "/api/travel/original/beijing",
            "/assets/travel/beijing-preview.webp?token=secret", "/assets/travel/../beijing-preview.webp",
            "/assets/travel/other.png", "/assets/travel/private/beijing-sm.webp"))
            assertEquals(ArtworkAccess.UNCACHED, access(origin + path))
        assertEquals(ArtworkAccess.UNCACHED, access(origin + "/assets/travel/beijing-sm.webp", headers = true))
    }

    @Test fun artistOrUnknownMessageTypesNeverOptIntoSessionPhotoScope() {
        val sameUploadPath = origin + "/uploads/2026/12/example.webp"
        for (type in listOf("text", "image")) {
            assertTrue(cacheableChatPhoto(type))
            assertEquals(ArtworkAccess.SESSION_MEDIA,
                artworkAccess(sameUploadPath, false, false, true, sessionMedia = cacheableChatPhoto(type)))
        }
        for (type in listOf("bot_artist", "sticker", "artist", "unknown", null)) {
            assertFalse(cacheableChatPhoto(type))
            assertEquals(ArtworkAccess.UNCACHED,
                artworkAccess(sameUploadPath, false, false, true, sessionMedia = cacheableChatPhoto(type)))
        }
        assertTrue(cacheableGalleryPhoto("chat"))
        assertFalse(cacheableGalleryPhoto("artist"))
        assertFalse(cacheableGalleryPhoto("unknown"))
    }
}
