package top.deepcommunity.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.data.model.BookDetailDto
import top.deepcommunity.app.data.model.BookResumeDto
import top.deepcommunity.app.ui.toolbox.*

class NovelCloudPositionTest {
    private val owner = "11111111-1111-4111-8111-111111111111"
    private val chapter = "22222222-2222-4222-8222-222222222222"
    private val series = "33333333-3333-4333-8333-333333333333"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private fun point(n: Int, postId: String = chapter, fraction: Int = 531) =
        CloudNovelPosition(postId, CloudNovelAnchor(n, fraction, webNovelFingerprint("第 $n 段")))

    @Test fun realWireUsesOwnerRevisionAndWebParagraphFieldsWithoutProse() = runBlocking {
        val contentType = "application/json".toMediaType()
        var failure = false
        val http = OkHttpClient.Builder().addInterceptor { call ->
            val request = call.request()
            assertEquals("PUT", request.method)
            assertEquals("/api/books/$series/position", request.url.encodedPath)
            val payload = json.parseToJsonElement(Buffer().also { request.body!!.writeTo(it) }.readUtf8()).jsonObject
            assertEquals(setOf("owner_id", "post_id", "paragraph", "fraction", "fingerprint", "revision"), payload.keys)
            assertEquals(owner, payload.getValue("owner_id").jsonPrimitive.content)
            assertEquals(chapter, payload.getValue("post_id").jsonPrimitive.content)
            assertEquals("18", payload.getValue("revision").jsonPrimitive.content)
            assertEquals("3", payload.getValue("paragraph").jsonPrimitive.content)
            assertEquals("531", payload.getValue("fraction").jsonPrimitive.content)
            assertEquals("4f9f2cab", payload.getValue("fingerprint").jsonPrimitive.content)
            val code = if (failure) 409 else 200
            val message = if (failure) """{"detail":"阅读进度已有更新，请刷新"}""" else """{"revision":19}"""
            okhttp3.Response.Builder().request(request).code(code).message("fixture").protocol(Protocol.HTTP_1_1)
                .body(message.toResponseBody(contentType)).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid").client(http)
            .addConverterFactory(json.asConverterFactory(contentType)).build().create(NovelPositionApi::class.java)
        val request = NovelPositionRequest(owner, chapter, 3, 531, "4f9f2cab", 18)
        assertEquals(NovelPositionResult.Saved(19), novelPositionResult(api.put(series, request)))
        failure = true
        assertEquals(NovelPositionResult.Conflict, novelPositionResult(api.put(series, request)))
        val detail = json.decodeFromString<BookDetailDto>("""{
          "id":"$series","kind":"long","position_revision":19,
          "position":{"post_id":"$chapter","number":8,"paragraph":3,"fraction":531,"fingerprint":"4f9f2cab"}
        }""")
        assertEquals(19, detail.positionRevision)
        assertEquals(CloudNovelAnchor(3, 531, "4f9f2cab"), CloudNovelAnchor.from(detail.position))
        assertNull(CloudNovelAnchor.from(BookResumeDto(chapter, 8)))
    }

    @Test fun coalescesRapidScrollSerializesWritesAndUsesReturnedRevision() = runBlocking {
        val sent = mutableListOf<NovelPositionRequest>()
        val firstAck = CompletableDeferred<NovelPositionResult>()
        val sync = NovelPositionSync(this, owner, 14, { true }, { request ->
            sent += request
            if (sent.size == 1) firstAck.await() else NovelPositionResult.Saved(request.revision + 1)
        })
        repeat(20) { sync.offer(point(it)) }
        sync.flush()
        withTimeout(1_500) { while (sent.isEmpty()) delay(1) }
        assertEquals(listOf(19), sent.map { it.paragraph })
        sync.offer(point(20))
        sync.offer(point(21))
        sync.flush() // cannot send while first is in flight
        assertEquals(1, sent.size)
        firstAck.complete(NovelPositionResult.Saved(15))
        withTimeout(1_500) { while (sent.size < 2 || sync.status.value != NovelPositionStatus.Saved) delay(1) }
        assertEquals(listOf(14, 15), sent.map { it.revision })
        assertEquals(listOf(19, 21), sent.map { it.paragraph })
        sync.offer(point(21, fraction = 543))
        sync.flush()
        assertEquals(2, sent.size) // tiny movement is local only
    }

    @Test fun returningToPreviouslySyncedPointWhileWriteIsInFlightKeepsLatestIntent() = runBlocking {
        val sent = mutableListOf<Int>()
        val middle = CompletableDeferred<Unit>()
        val sync = NovelPositionSync(this, owner, 2, { true }, { request ->
            sent += request.paragraph
            if (sent.size == 2) middle.await()
            NovelPositionResult.Saved(request.revision + 1)
        })
        sync.offer(point(2)); sync.flush()
        withTimeout(1_500) { while (sync.status.value != NovelPositionStatus.Saved) delay(1) }
        sync.offer(point(3)); sync.flush()
        withTimeout(1_500) { while (sent.size != 2) delay(1) }
        sync.offer(point(2)); sync.flush()
        middle.complete(Unit)
        withTimeout(1_500) { while (sent.size != 3) delay(1) }
        assertEquals(listOf(2, 3, 2), sent)
    }

    @Test fun conflictAndUnknownReceiptDoNotRetryOrOverwriteNewerRemote() = runBlocking {
        for ((failure, expected) in listOf(
            NovelPositionResult.Conflict to NovelPositionStatus.Conflict,
            NovelPositionResult.Unavailable to NovelPositionStatus.Unavailable,
            NovelPositionResult.LocalOnly to NovelPositionStatus.LocalOnly,
            NovelPositionResult.Saved(999) to NovelPositionStatus.LocalOnly,
        )) {
            val gate = CompletableDeferred<Unit>()
            val sent = mutableListOf<NovelPositionRequest>()
            var current = true
            val sync = NovelPositionSync(this, owner, 10, { current }, { request -> sent += request; gate.await(); failure })
            sync.offer(point(1)); sync.flush()
            withTimeout(1_500) { while (sent.isEmpty()) delay(1) }
            sync.offer(point(2)); sync.flush()
            gate.complete(Unit)
            withTimeout(1_500) { while (sync.status.value != expected) delay(1) }
            sync.offer(point(3)); sync.flush()
            current = false; sync.offer(point(4)); sync.flush()
            assertEquals(listOf(10), sent.map { it.revision })
        }
    }

    @Test fun accountChangeOrNextVisitDiscardsPendingAndDoesNotApplyLateReceipt() = runBlocking {
        var valid = true
        var sent = 0
        val gate = CompletableDeferred<Unit>()
        val sync = NovelPositionSync(this, owner, 0, { valid }, {
            sent++; gate.await(); NovelPositionResult.Saved(1)
        })
        sync.offer(point(1)); sync.flush()
        withTimeout(1_500) { while (sent == 0) delay(1) }
        sync.offer(point(2))
        valid = false
        gate.complete(Unit)
        sync.flush()
        delay(10)
        assertEquals(1, sent)
        assertNotEquals(NovelPositionStatus.Saved, sync.status.value)
        val old = NovelPositionSync(this, owner, 1, { true }, { sent++; NovelPositionResult.Saved(2) })
        old.offer(point(4))
        old.supersede()
        old.flush()
        assertEquals(1, sent)
    }

    @Test fun markdownProjectionSkipsHeadingAndFindsShiftedFingerprints() {
        val web = listOf("校订后新段", "hello", "同一段").map(::webNovelFingerprint)
        val local = listOf("chapter", "one", "two", "three").map(NovelReaderPolicy::signature)
        val project = NovelCloudProjection.rich(local, web)
        assertEquals("4f9f2cab", webNovelFingerprint("\ufeffhello\u00A0"))
        assertEquals(webNovelFingerprint("甲 😀 乙"), webNovelFingerprint("甲\u00A0😀\n乙"))
        assertNull(project.capture(NovelAnchor(0, 200, local[0])))
        assertEquals(CloudNovelAnchor(1, 380, web[1]), project.capture(NovelAnchor(2, 380, local[2])))
        val moved = project.restore(CloudNovelAnchor(0, 311, web[1]))!!
        assertTrue(moved.exactText)
        assertEquals(NovelAnchor(2, 311, local[2]), moved.local)
        val replaced = project.restore(CloudNovelAnchor(12, 699, "12345678"))!!
        assertFalse(replaced.exactText)
        assertEquals(NovelAnchor(3, 0, local[3]), replaced.local)
    }

    @Test fun plainProjectionUsesWebsiteLineNumbersWithoutChangingNativeCheckpointFormat() {
        val text = "甲甲\r\n\r\n第二长段\n尾"
        val rows = text.chunked(7)
        val local = (listOf("heading") + rows).map(NovelReaderPolicy::signature)
        val project = NovelCloudProjection.plain(local, text, rows.map(String::length))!!
        val restored = project.restore(CloudNovelAnchor(2, 750, webNovelFingerprint("第二长段")))!!
        assertTrue(restored.exactText)
        assertEquals(2, restored.local.index)
        val recovered = project.capture(restored.local)!!
        assertEquals(2, recovered.paragraph)
        assertEquals(webNovelFingerprint("第二长段"), recovered.fingerprint)
        val old = NovelCheckpoint(chapter, restored.local)
        assertEquals(old, NovelReaderPolicy.decode(NovelReaderPolicy.encode(old)))
    }
}
