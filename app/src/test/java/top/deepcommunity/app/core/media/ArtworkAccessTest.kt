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
}
