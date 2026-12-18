package top.deepcommunity.app.ui.chat

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationRefreshTest {
    @Test
    fun initialLoadAndLiveBurstDoNotRequireOpeningTheChatTab() = runBlocking {
        withTimeout(4_000) {
            val changes = Channel<Unit>(Channel.UNLIMITED)
            val requests = Channel<Int>(Channel.UNLIMITED)
            var count = 0
            val refresh = launch {
                watchConversationList(changes.receiveAsFlow(),
                    refresh = { requests.send(++count) },
                    burstWindowMs = 15, minimumGapMs = 20, fallbackMs = 60_000)
            }
            assertEquals(1, requests.receive())
            repeat(120) { assertTrue(changes.trySend(Unit).isSuccess) }
            assertEquals(2, requests.receive())
            // No stale backlog of fetches; a later independent change gets one pass.
            assertTrue(changes.trySend(Unit).isSuccess)
            assertEquals(3, requests.receive())
            refresh.cancelAndJoin()
            assertFalse(requests.tryReceive().isSuccess)
        }
    }

    @Test
    fun changeDuringInFlightFetchIsReconciledWithoutParallelRequests() = runBlocking {
        withTimeout(4_000) {
            val changes = Channel<Unit>(Channel.UNLIMITED)
            val requests = Channel<Int>(Channel.UNLIMITED)
            val releaseFirst = CompletableDeferred<Unit>()
            var count = 0
            val refresh = launch {
                watchConversationList(changes.receiveAsFlow(), refresh = {
                    val attempt = ++count
                    requests.send(attempt)
                    if (attempt == 1) releaseFirst.await()
                }, burstWindowMs = 1, minimumGapMs = 1, fallbackMs = 60_000)
            }
            assertEquals(1, requests.receive())
            repeat(40) { changes.send(Unit) }
            assertFalse(requests.tryReceive().isSuccess)
            releaseFirst.complete(Unit)
            assertEquals(2, requests.receive())
            refresh.cancelAndJoin()
        }
    }

    @Test
    fun fallbackRefreshesSilentSocketAndForegroundExitCancelsRequest() = runBlocking {
        withTimeout(4_000) {
            val requests = Channel<Int>(Channel.UNLIMITED)
            val stopped = CompletableDeferred<Unit>()
            var count = 0
            val refresh = launch {
                watchConversationList(emptyFlow(), refresh = {
                    val attempt = ++count
                    requests.send(attempt)
                    if (attempt == 2) {
                        try {
                            CompletableDeferred<Unit>().await()
                        } finally {
                            stopped.complete(Unit)
                        }
                    }
                }, burstWindowMs = 1, minimumGapMs = 1, fallbackMs = 25)
            }
            assertEquals(1, requests.receive())
            assertEquals(2, requests.receive())
            refresh.cancelAndJoin()
            assertTrue(stopped.isCompleted)
            assertFalse(requests.tryReceive().isSuccess)
        }
    }
}
