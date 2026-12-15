package top.deepcommunity.app.ui.toolbox

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.PUT
import retrofit2.http.Path

internal interface NovelPositionApi {
    @PUT("api/books/{book_id}/position")
    suspend fun put(
        @Path("book_id") bookId: String,
        @Body update: NovelPositionRequest,
    ): Response<NovelPositionReceipt>
}

internal enum class NovelPositionStatus { Idle, Pending, Saved, Conflict, Unavailable, LocalOnly }
internal sealed interface NovelPositionResult {
    data class Saved(val revision: Int) : NovelPositionResult
    data object Conflict : NovelPositionResult
    data object Unavailable : NovelPositionResult
    data object LocalOnly : NovelPositionResult
}

internal fun novelPositionResult(response: Response<NovelPositionReceipt>): NovelPositionResult {
    val body = response.body()
    response.errorBody()?.close()
    return when {
        response.isSuccessful && body != null -> NovelPositionResult.Saved(body.revision)
        response.code() == 409 -> NovelPositionResult.Conflict  // server rejects account or revision change
        response.code() == 404 -> NovelPositionResult.Unavailable
        else -> NovelPositionResult.LocalOnly
    }
}

/** One reader visit, one revision chain. Methods run on the owning ViewModel's main scope. */
internal class NovelPositionSync(
    private val scope: CoroutineScope,
    private val owner: String,
    initialRevision: Int,
    private val isCurrent: () -> Boolean,
    private val send: suspend (NovelPositionRequest) -> NovelPositionResult,
    private val minimumDelay: Long = 4_000L,
) {
    private val _status = MutableStateFlow(NovelPositionStatus.Idle)
    val status = _status.asStateFlow()
    private var revision = initialRevision
    private var pending: CloudNovelPosition? = null
    private var confirmed: CloudNovelPosition? = null
    private var writing = false
    private var flushAfterWrite = false
    private var stopped = false
    private var timer: Job? = null
    private var request: Job? = null

    fun offer(point: CloudNovelPosition) {
        if (!allowed() || !point.anchor.valid() || point.chapterId.isBlank()) return
        // Keep the newest actual viewport; queued positions are not a series of requests.
        pending = point.takeIf { writing || it.materiallyDiffersFrom(confirmed) }
        if (pending == null && !writing) {
            timer?.cancel()
            timer = null
            _status.value = if (confirmed == null) NovelPositionStatus.Idle else NovelPositionStatus.Saved
        } else {
            _status.value = NovelPositionStatus.Pending
            schedule()
        }
    }

    private fun allowed() = !stopped && isCurrent() && revision in 0 until Int.MAX_VALUE

    private fun schedule() {
        if (timer != null || writing || pending == null || !allowed()) return
        timer = scope.launch {
            delay(minimumDelay)
            timer = null
            flush()
        }
    }

    /** Lifecycle/back can flush one last value; no repeat requests when there is no new reading. */
    fun flush() {
        timer?.cancel()
        timer = null
        if (!allowed()) return
        if (writing) {
            flushAfterWrite = true
            return
        }
        val point = pending ?: return
        pending = null
        if (!point.materiallyDiffersFrom(confirmed)) return
        writing = true
        val sentRevision = revision
        val (paragraph, fraction, fingerprint) = point.anchor
        request = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val result = send(NovelPositionRequest(owner, point.chapterId, paragraph, fraction, fingerprint, sentRevision))
                if (!allowed()) return@launch
                when {
                    result is NovelPositionResult.Saved && result.revision == sentRevision + 1 -> {
                        revision = result.revision
                        confirmed = point
                        if (pending?.materiallyDiffersFrom(confirmed) != true) {
                            pending = null
                            _status.value = NovelPositionStatus.Saved
                        }
                    }
                    result == NovelPositionResult.Conflict -> stop(NovelPositionStatus.Conflict)
                    result == NovelPositionResult.Unavailable -> stop(NovelPositionStatus.Unavailable)
                    // A lost reply may still have committed. Never silently rebase/retry it.
                    else -> stop(NovelPositionStatus.LocalOnly)
                }
            } finally {
                request = null
                writing = false
                val immediate = flushAfterWrite
                flushAfterWrite = false
                if (immediate) flush() else schedule()
            }
        }.also(Job::start)
    }

    private fun stop(status: NovelPositionStatus) {
        stopped = true
        pending = null
        _status.value = status
    }

    fun supersede() {
        stopped = true
        pending = null
        timer?.cancel()
        timer = null
        request?.cancel()
    }
}
