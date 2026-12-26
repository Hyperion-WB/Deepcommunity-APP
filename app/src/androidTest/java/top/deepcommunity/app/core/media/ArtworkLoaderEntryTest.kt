package top.deepcommunity.app.core.media

import android.graphics.Bitmap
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
                .header("Cache-Control","public, max-age=3600").header("Content-Type","image/png")
                .body(image.toResponseBody("image/png".toMediaType())).build()
        }.build()
        var epoch = 1L
        val pub = AtomicInteger()
        val auth = AtomicInteger()
        val dir = java.io.File(ctx.cacheDir, "test-art-" + java.util.UUID.randomUUID())
        val disk = DiskCache.Builder().directory(dir).maxSizeBytes(2L * 1024 * 1024).build()
        val loader = ImageLoader.Builder(ctx)
            .callFactory(routeArtworkCalls(client(auth), client(pub)))
            .components { add(ArtworkCacheInterceptor({ true }, { epoch })) }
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
            epoch++
            load(face, true)
            assertEquals(4, auth.get())
            assertNull(disk.openSnapshot(privateImage))
            assertNull(disk.openSnapshot(face))
        } finally {
            loader.shutdown()
            disk.clear()
            dir.deleteRecursively()
        }
    }
}
