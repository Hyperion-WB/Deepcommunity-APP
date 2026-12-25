package top.deepcommunity.app.ui.chat

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class GalleryRealtimeChangesTest {
    @Test fun ordinaryPhotosOnly() {
        assertTrue(isGalleryPhotoMessage("image", "/uploads/chat/photo.webp"))
        assertTrue(isGalleryPhotoMessage("text", "照片如下\nhttps://deepcommunity.top/uploads/chat/photo.png"))
        assertFalse(isGalleryPhotoMessage("text", "今天好冷"))
        assertFalse(isGalleryPhotoMessage("sticker", "/uploads/chat/photo.webp"))
        assertFalse(isGalleryPhotoMessage("text", "/uploads/STICKERS/official.webp"))
        assertFalse(isGalleryPhotoMessage("text", "https://outside.example/uploads/chat/photo.webp"))
        assertFalse(isGalleryPhotoMessage("text", "/uploads/chat/../photo.webp"))
        assertFalse(isGalleryPhotoMessage("post_share", "/uploads/chat/photo.webp"))
    }

    @Test fun separateArtistResultAndRecallInvalidateOnce() {
        val changes = GalleryRealtimeChanges()
        assertTrue(changes.observeArtist("progress", """{"status":"running","revision":2}"""))
        assertFalse(changes.observeArtist("progress", """{"status":"running","revision":2}"""))
        assertTrue(changes.observeArtist("progress", """{"status":"done","revision":3}"""))
        assertTrue(changes.observeArtist("result", """{"status":"done","revision":1,"image_url":"/uploads/chat/art.webp"}"""))
        assertFalse(changes.observeArtist("progress", """{"status":"queued","revision":1}"""))
        assertTrue(changes.observeRecall("source"))
        assertFalse(changes.observeRecall("source"))
        assertTrue(changes.observeRecall("result"))
        assertFalse(changes.observeArtist("result", """{"status":"done","revision":2}"""))
        changes.clear()
        assertTrue(changes.observeArtist("result", """{"status":"done","revision":1}"""))
    }

    @Test fun burstDoesNotCancelFetchAndProducesOneTrailingRead() = runBlocking {
        val sendBurst = CompletableDeferred<Unit>()
        val burstSubmitted = CompletableDeferred<Unit>()
        val events = flow {
            emit(0)
            sendBurst.await()
            repeat(20) { emit(it + 1) }
            burstSubmitted.complete(Unit)
        }
        val began = Channel<Unit>(Channel.UNLIMITED)
        val finish = Channel<Unit>(Channel.UNLIMITED)
        val settled = Channel<Unit>(Channel.UNLIMITED)
        val collector = launch {
            events.collectGalleryRefreshes(waitMillis = 0) {
                began.send(Unit)
                finish.receive()
                settled.send(Unit)
            }
        }
        try {
            withTimeout(3000) {
                began.receive()
                sendBurst.complete(Unit)
                burstSubmitted.await()
                assertTrue(began.tryReceive().isFailure)
                finish.send(Unit)
                settled.receive()
                began.receive()
                finish.send(Unit)
                settled.receive()
                collector.join()
                assertTrue(began.tryReceive().isFailure)
            }
        } finally { collector.cancel() }
    }

    @Test fun backgroundNeverStartsBridgeEvenWhenRetryIsPermitted() {
        ChatRealtimeSync.entries.forEach { status ->
            assertFalse(chatBridgeCanRun(false, false, status, true))
            assertFalse(chatBridgeCanRun(true, true, status, true))
        }
        assertTrue(chatBridgeCanRun(true, false, ChatRealtimeSync.Idle, false))
        assertFalse(chatBridgeCanRun(true, false, ChatRealtimeSync.Retry, false))
        assertTrue(chatBridgeCanRun(true, false, ChatRealtimeSync.Retry, true))
        assertFalse(chatBridgeCanRun(true, false, ChatRealtimeSync.Reload, true))
    }
}
