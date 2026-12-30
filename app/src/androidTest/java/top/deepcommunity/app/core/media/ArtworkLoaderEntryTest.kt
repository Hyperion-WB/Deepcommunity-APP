package top.deepcommunity.app.core.media

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import org.junit.Rule
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Handshake
import okhttp3.TlsVersion
import okhttp3.CipherSuite
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.component.avatarFrameArtUrl
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger

/** Real Coil fetch/decode/cache through the same gate as AsyncImage. Both HTTP
 * transports terminate in local synthetic responses; this must never use a live account. */
@RunWith(AndroidJUnit4::class)
class ArtworkLoaderEntryTest {
    @get:Rule val compose = createComposeRule()

    // This fake transport never contacts a server. Coil intentionally rejects
    // cached HTTPS metadata that has no recorded TLS handshake. Provide the
    // synthetic response's handshake metadata just as OkHttp would on HTTPS;
    // do not disable Coil's cache-header or HTTPS validation.
    private val fixtureHandshake = Handshake.get(
        TlsVersion.TLS_1_2, CipherSuite.TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,
        emptyList(), emptyList()
    )
    @Test fun repeatFrameAndAvatarReads_privateAndNewSessionRequestsStayIsolated() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val image = ByteArrayOutputStream().use { out ->
            val b = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            try { b.compress(Bitmap.CompressFormat.PNG, 100, out) } finally { b.recycle() }
            out.toByteArray()
        }
        fun client(calls: AtomicInteger): OkHttpClient = OkHttpClient.Builder().addInterceptor {
            calls.incrementAndGet()
            Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(200).message("fixture")
                .handshake(fixtureHandshake)
                .sentRequestAtMillis(System.currentTimeMillis()).receivedResponseAtMillis(System.currentTimeMillis())
                .header("Cache-Control","public, max-age=3600").header("Content-Type","image/png")
                .body(image.toResponseBody("image/png".toMediaType())).build()
        }.build()
        var current: ArtworkSession? = ArtworkSession("fixture-a", 1L)
        val pub = AtomicInteger()
        val auth = AtomicInteger()
        val dir = java.io.File(ctx.cacheDir, "test-art-" + java.util.UUID.randomUUID())
        val disk = DiskCache.Builder().directory(dir).maxSizeBytes(2L * 1024 * 1024).build()
        val loader = ImageLoader.Builder(ctx)
            .callFactory(routeArtworkCalls(client(auth), client(pub)))
            .components { add(ArtworkCacheInterceptor { current }) }
            .diskCache(disk).memoryCache(MemoryCache.Builder(ctx).maxSizeBytes(2 * 1024 * 1024).build())
            .build()
        suspend fun load(url: String, face: Boolean = false) {
            val r = ImageRequest.Builder(ctx).data(url).size(8).allowHardware(false).apply {
                if (face) tag(AvatarFaceOnly::class.java, AvatarFaceOnly)
            }.build()
            assertTrue(loader.execute(r) is SuccessResult)
        }
        try {
            val frame = avatarFrameArtUrl("sprout")!!
            val privateImage = "https://deepcommunity.top/uploads/media/test.webp"
            val face = "https://deepcommunity.top/uploads/face.webp"
            assertEquals(0, pub.get() + auth.get())
            load(frame); load(frame)
            assertEquals(1, pub.get()); assertEquals(0, auth.get())
            load(privateImage); load(privateImage)
            assertEquals(2, auth.get())
            load(face, true); load(face, true)
            assertEquals(3, auth.get())
            current = ArtworkSession("fixture-b", 2L)
            load(face, true)
            assertEquals(4, auth.get())
            assertNull(disk.openSnapshot(privateImage))
            assertNull(disk.openSnapshot(face))
            assertNotNull(disk.openSnapshot(sessionArtworkKey(current!!, face))?.also { it.close() })
        } finally {
            loader.shutdown()
            disk.clear()
            dir.deleteRecursively()
        }
    }

    @Test fun selectedThumbnailReusesDiskAfterColdOpenAndNeverCrossesAccount() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val bytes = ByteArrayOutputStream().use { out ->
            val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            try { bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) } finally { bitmap.recycle() }
            out.toByteArray()
        }
        val calls = AtomicInteger()
        val transport = OkHttpClient.Builder().addInterceptor {
            calls.incrementAndGet()
            Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(200).message("fixture")
                .handshake(fixtureHandshake)
                .sentRequestAtMillis(System.currentTimeMillis()).receivedResponseAtMillis(System.currentTimeMillis())
                .header("Cache-Control", "private, max-age=3600").header("Content-Type", "image/png")
                .body(bytes.toResponseBody("image/png".toMediaType())).build()
        }.build()
        val dir = java.io.File(ctx.cacheDir, "test-account-art-" + java.util.UUID.randomUUID())
        val scopeA = ArtworkSession("fixture-session-a", 1L)
        val scopeB = ArtworkSession("fixture-session-b", 2L)
        var current: ArtworkSession? = scopeA
        val coldDir = java.io.File(ctx.cacheDir, "test-cold-account-art-" + java.util.UUID.randomUUID())
        fun openDisk(directory: java.io.File = dir) = DiskCache.Builder().directory(directory).maxSizeBytes(2L * 1024 * 1024).build()
        fun openLoader(cache: DiskCache) = ImageLoader.Builder(ctx).callFactory(transport)
            .components { add(ArtworkCacheInterceptor { current }) }
            .diskCache(cache).memoryCache(MemoryCache.Builder(ctx).maxSizeBytes(2 * 1024 * 1024).build()).build()
        var disk = openDisk()
        var loader = openLoader(disk)
        val url = artworkThumbnailUrl("/uploads/fixture/photo.jpg")!!
        fun request(owner: ArtworkSession?, warm: Boolean = false) = ImageRequest.Builder(ctx).data(url)
            .tag(SessionMediaOnly::class.java, SessionMediaOnly)
            .tag(ArtworkRequestOwner::class.java, ArtworkRequestOwner(owner))
            .apply { if (warm) tag(ArtworkWarmup::class.java, ArtworkWarmup) }
            .size(8).allowHardware(false).build()
        try {
            // Same warmup request/key as a visible tile; no second network load.
            assertTrue(loader.execute(request(scopeA, true)) is SuccessResult)
            assertTrue(loader.execute(request(scopeA)) is SuccessResult)
            loader.memoryCache?.clear()
            assertTrue(loader.execute(request(scopeA)) is SuccessResult)
            assertEquals(1, calls.get())
            assertNotNull(disk.openSnapshot(sessionArtworkKey(scopeA, url))?.also { it.close() })
            // Coil 2.7 exposes no disk shutdown. Simulate a cold process by copying
            // the completed journal/data to a fresh physical directory, then opening
            // a wholly new DiskCache and loader (no old memory or journal object).
            loader.shutdown()
            assertTrue(dir.copyRecursively(coldDir, overwrite = true))
            val previousDisk = disk
            disk = openDisk(coldDir)
            previousDisk.clear()
            loader = openLoader(disk)
            current = scopeA.copy(generation = 0)
            assertTrue(loader.execute(request(current)) is SuccessResult)
            assertEquals(1, calls.get())
            current = scopeB
            assertTrue(loader.execute(request(scopeA)) is coil.request.ErrorResult)
            assertEquals(1, calls.get())
            assertTrue(loader.execute(request(scopeB)) is SuccessResult)
            assertEquals(2, calls.get())
            // Explicit clear-cache should invalidate both disk and decoded copies.
            loader.memoryCache?.clear()
            disk.clear()
            assertTrue(loader.execute(request(scopeB)) is SuccessResult)
            assertEquals(3, calls.get())
            current = null
            assertTrue(loader.execute(request(scopeB)) is coil.request.ErrorResult)
            assertEquals(3, calls.get())
        } finally {
            loader.shutdown()
            disk.clear()
            dir.deleteRecursively()
            coldDir.deleteRecursively()
        }
    }

    @Test fun actualScrollWarmsOnlyNearbyDerivativesAndDoesNotFetchOriginals() {
        val calls = java.util.Collections.synchronizedList(mutableListOf<String>())
        val urls = (0..59).map { artworkThumbnailUrl("/uploads/fixture/photo_$it.jpg")!! }
        compose.setContent {
            val list = rememberLazyListState()
            WarmNearbyArtwork(rows = urls, visibleIndices = { list.layoutInfo.visibleItemsInfo.map { it.index } },
                photos = { listOf(it) }, budget = { 6 }, warmer = { _, url -> calls.add(url); true })
            LazyColumn(state = list, modifier = Modifier.height(180.dp).testTag("artwork-list")) {
                items(urls, key = { it }) { Box(Modifier.fillMaxWidth().height(64.dp)) }
            }
        }
        fun observed() = synchronized(calls) { calls.toList() }
        compose.waitUntil(timeoutMillis = 5_000) { observed().size >= 4 }
        assertTrue(observed().all { it in urls.take(10) && it.endsWith("&private=true") })
        compose.onNodeWithTag("artwork-list").performTouchInput { swipeUp(durationMillis = 480) }
        compose.onNodeWithTag("artwork-list").performScrollToIndex(20)
        compose.waitUntil(timeoutMillis = 5_000) { observed().any { it in urls.subList(21, 37) } }
        compose.onNodeWithTag("artwork-list").performScrollToIndex(0)
        compose.waitForIdle()
        val snapshot = observed()
        assertEquals(snapshot.distinct().size, snapshot.size)
        assertTrue(snapshot.none { it in urls.subList(40, 60) })
        assertTrue(snapshot.all { it.contains("/api/users/avatar?path=") })
    }

    @Test fun realScopedTransportRefusesNoStoreAndUnauthorizedAndRejectsInFlightOldSession() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val bytes = ByteArrayOutputStream().use { out ->
            val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            try { bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) } finally { bitmap.recycle() }
            out.toByteArray()
        }
        val calls = AtomicInteger()
        val inFlight = CountDownLatch(1)
        val release = CountDownLatch(1)
        val a = ArtworkSession("gate-a", 1L)
        val b = ArtworkSession("gate-b", 2L)
        val current = AtomicReference<ArtworkSession?>(a)
        val http = OkHttpClient.Builder().addInterceptor {
            calls.incrementAndGet()
            val url = it.request().url.toString()
            val status = when {
                "denied_401" in url -> 401
                "denied_403" in url -> 403
                else -> 200
            }
            if ("delayed" in url && it.request().tag(ArtworkEpoch::class.java)?.session == a) {
                inFlight.countDown()
                check(release.await(5, TimeUnit.SECONDS))
            }
            Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(status).message("fixture")
                .handshake(fixtureHandshake)
                .sentRequestAtMillis(System.currentTimeMillis()).receivedResponseAtMillis(System.currentTimeMillis())
                .header("Cache-Control", if ("nostore" in url) "private, no-store" else "private, max-age=3600")
                .header("Content-Type", "image/png").body(bytes.toResponseBody("image/png".toMediaType())).build()
        }.build()
        val dir = java.io.File(ctx.cacheDir, "gate-art-" + java.util.UUID.randomUUID())
        val disk = DiskCache.Builder().directory(dir).maxSizeBytes(2L * 1024 * 1024).build()
        val loader = ImageLoader.Builder(ctx).callFactory(artworkCalls(http))
            .components { add(ArtworkCacheInterceptor { current.get() }) }
            .diskCache(disk).memoryCache(MemoryCache.Builder(ctx).maxSizeBytes(2 * 1024 * 1024).build()).build()
        fun url(name: String) = artworkThumbnailUrl("/uploads/fixture/$name.jpg")!!
        fun request(name: String, owner: ArtworkSession) = ImageRequest.Builder(ctx).data(url(name))
            .tag(SessionMediaOnly::class.java, SessionMediaOnly)
            .tag(ArtworkRequestOwner::class.java, ArtworkRequestOwner(owner)).size(8).allowHardware(false).build()
        try {
            assertTrue(loader.execute(request("nostore", a)) is SuccessResult)
            assertNull(disk.openSnapshot(sessionArtworkKey(a, url("nostore"))))
            val first = calls.get()
            assertTrue(loader.execute(request("nostore", a)) is SuccessResult)
            assertEquals(first + 1, calls.get()) // no double-fetch once policy is known
            for (name in listOf("denied_401", "denied_403")) {
                assertTrue(loader.execute(request(name, a)) is coil.request.ErrorResult)
                assertNull(disk.openSnapshot(sessionArtworkKey(a, url(name))))
            }
            val old = async(Dispatchers.Default) { loader.execute(request("delayed", a)) }
            assertTrue(withContext(Dispatchers.IO) { inFlight.await(5, TimeUnit.SECONDS) })
            current.set(b)
            release.countDown()
            assertTrue(old.await() is coil.request.ErrorResult)
            val count = calls.get()
            assertTrue(loader.execute(request("delayed", b)) is SuccessResult)
            assertEquals(count + 1, calls.get())
            assertNotNull(disk.openSnapshot(sessionArtworkKey(b, url("delayed")))?.also { it.close() })
        } finally {
            release.countDown()
            loader.shutdown()
            disk.clear()
            dir.deleteRecursively()
        }
    }

    @Test fun publicTravelPreviewDiskWorksWithoutAccountButOriginalStaysUncached() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val bytes = ByteArrayOutputStream().use { out ->
            val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            try { bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) } finally { bitmap.recycle() }
            out.toByteArray()
        }
        val pub = AtomicInteger()
        val auth = AtomicInteger()
        fun transport(calls: AtomicInteger) = OkHttpClient.Builder().addInterceptor {
            calls.incrementAndGet()
            Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(200).message("fixture")
                .handshake(fixtureHandshake)
                .sentRequestAtMillis(System.currentTimeMillis()).receivedResponseAtMillis(System.currentTimeMillis())
                .header("Cache-Control", "public, max-age=86400, must-revalidate")
                .header("Content-Type", "image/png")
                .body(bytes.toResponseBody("image/png".toMediaType())).build()
        }.build()
        val dir = java.io.File(ctx.cacheDir, "travel-preview-test-" + java.util.UUID.randomUUID())
        val disk = DiskCache.Builder().directory(dir).maxSizeBytes(2L * 1024 * 1024).build()
        val loader = ImageLoader.Builder(ctx).callFactory(routeArtworkCalls(transport(auth), transport(pub)))
            .components { add(ArtworkCacheInterceptor { null }) }
            .diskCache(disk).memoryCache(MemoryCache.Builder(ctx).maxSizeBytes(2 * 1024 * 1024).build()).build()
        suspend fun load(url: String) = loader.execute(ImageRequest.Builder(ctx).data(url).size(8).allowHardware(false).build())
        try {
            val preview = "https://deepcommunity.top/assets/travel/beijing-return-preview.webp"
            assertTrue(load(preview) is SuccessResult)
            loader.memoryCache?.clear()
            assertTrue(load(preview) is SuccessResult)
            assertEquals(1, pub.get())
            assertEquals(0, auth.get())
            assertNotNull(disk.openSnapshot("public-art-v1:" + preview)?.also { it.close() })
            val original = "https://deepcommunity.top/assets/travel/beijing.webp"
            repeat(2) { assertTrue(load(original) is SuccessResult) }
            assertEquals(1, pub.get())
            assertEquals(2, auth.get())
            assertNull(disk.openSnapshot(original))
            assertNull(disk.openSnapshot("public-art-v1:" + original))
        } finally {
            loader.shutdown()
            disk.clear()
            dir.deleteRecursively()
        }
    }
}
