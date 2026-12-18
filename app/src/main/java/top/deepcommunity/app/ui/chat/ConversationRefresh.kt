package top.deepcommunity.app.ui.chat

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** One foreground worker for events and low-frequency reconciliation. */
internal suspend fun watchConversationList(
    changes: Flow<Unit>,
    refresh: suspend () -> Unit,
    burstWindowMs: Long = 300,
    minimumGapMs: Long = 3_000,
    fallbackMs: Long = 45_000,
): Unit = coroutineScope {
    val pending = Channel<Unit>(Channel.CONFLATED)
    launch(start = CoroutineStart.UNDISPATCHED) {
        changes.collect { pending.trySend(Unit) }
    }
    launch {
        while (true) {
            delay(fallbackMs)
            pending.trySend(Unit)
        }
    }

    while (true) {
        refresh()
        delay(minimumGapMs)
        pending.receive()
        delay(burstWindowMs)
        // Changes up to this point are covered by the upcoming request.
        // Preserve anything arriving while that request is in flight.
        pending.tryReceive()
    }
}
