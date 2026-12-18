package top.deepcommunity.app.ui.chat

import android.content.Context
import android.util.AtomicFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

@Singleton
class ChatWorkStore @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json
) {
    // App-private, OS-encrypted storage; never include conversation text in Android Backup.
    private val directory = File(context.noBackupFilesDir, "chat-work")
    private val disk = Channel<() -> Unit>(Channel.UNLIMITED)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val active = mutableSetOf<ChatWorkKey>()
    private val drafts = mutableMapOf<ChatWorkKey, ChatDraftWork>()
    private val draftJobs = mutableMapOf<ChatWorkKey, Job>()
    // Account-scoped and in process only; don't duplicate plaintext on disk.
    // Only rows composed by the lazy list may ask to load a preview.
    private val previewCache = object : LinkedHashMap<ChatWorkKey, String?>(128, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ChatWorkKey, String?>?) = size > 128
    }
    private val changedPreviews = MutableSharedFlow<ChatWorkKey>(
        extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    init {
        scope.launch(Dispatchers.IO) { for (command in disk) command() }
    }

    // These helpers are called from Main. The disk mailbox serializes all updates.
    internal fun reserve(key: ChatWorkKey) = active.add(key)
    internal fun release(key: ChatWorkKey) { active -= key }

    internal fun stageDraft(key: ChatWorkKey, draft: ChatDraftWork, immediate: Boolean = false) {
        drafts[key] = draft
        publishPreview(key, draft)
        draftJobs.remove(key)?.cancel()
        draftJobs[key] = scope.launch {
            if (!immediate) delay(220)
            try {
                update(key) { it.copy(draft = draft) }
                if (drafts[key] === draft) {
                    drafts.remove(key)
                    draftJobs.remove(key)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep the in-process draft for the next edit or reopen; never pretend it was sent.
            }
        }
    }

    internal fun observeDraftPreview(key: ChatWorkKey): Flow<String?> =
        changedPreviews.onSubscription { emit(key) }.filter { it == key }.mapLatest {
            if (previewCache.containsKey(key)) return@mapLatest previewCache[key]
            val preview = try {
                load(key).draft.listPreview()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                return@mapLatest null
            }
            if (previewCache.containsKey(key)) previewCache[key]
            else preview.also { previewCache[key] = it }
        }.distinctUntilChanged()

    private fun publishPreview(key: ChatWorkKey, draft: ChatDraftWork) {
        val preview = draft.listPreview()
        val changed = !previewCache.containsKey(key) || previewCache[key] != preview
        previewCache[key] = preview
        if (changed) changedPreviews.tryEmit(key)
    }

    internal fun flushDraft(key: ChatWorkKey) {
        drafts[key]?.let { stageDraft(key, it, immediate = true) }
    }

    internal suspend fun load(key: ChatWorkKey): ChatSavedWork {
        val loaded = onDisk { read(key) }
        return drafts[key]?.let { loaded.copy(draft = it) } ?: loaded
    }

    internal suspend fun queue(key: ChatWorkKey, message: ChatQueuedMessage,
                               visible: ChatDraftWork, clear: ChatDraftWork?, clearText: Boolean): ChatSavedWork? {
        val draft = drafts[key] ?: visible
        // Cancel the old debounce BEFORE posting the queue write. A new edit will
        // create a new stage and enter the mailbox after this transaction.
        draftJobs.remove(key)?.cancel()
        val result = onDisk {
            val before = read(key)
            before.enqueue(message, draft, clear, clearText)?.also { if (it != before) write(key, it) }
        }
        // Don't cancel a newer keystroke that arrived while the write was running.
        if (result != null && drafts[key] === draft) {
            draftJobs.remove(key)?.cancel()
            drafts.remove(key)
        }
        if (result != null) publishPreview(key, drafts[key] ?: result.draft)
        return result
    }

    internal suspend fun update(key: ChatWorkKey, transform: (ChatSavedWork) -> ChatSavedWork): ChatSavedWork =
        onDisk {
            val before = read(key)
            val after = transform(before)
            if (after != before) write(key, after)
            after
        }

    private suspend fun <T> onDisk(action: () -> T): T {
        val reply = CompletableDeferred<T>()
        disk.send { runCatching(action).fold(reply::complete, reply::completeExceptionally) }
        return reply.await()
    }

    private fun file(key: ChatWorkKey) = AtomicFile(File(directory, key.fileName()))

    private fun read(key: ChatWorkKey): ChatSavedWork = try {
        file(key).openRead().bufferedReader().use { json.decodeFromString<ChatSavedWork>(it.readText()) }
    } catch (_: FileNotFoundException) {
        ChatSavedWork()
    }

    private fun write(key: ChatWorkKey, snapshot: ChatSavedWork) {
        if (!directory.isDirectory && !directory.mkdirs()) error("Chat storage unavailable")
        val target = file(key)
        val stream = target.startWrite()
        try {
            stream.write(json.encodeToString(ChatSavedWork.serializer(), snapshot).toByteArray())
            target.finishWrite(stream)
        } catch (e: Exception) {
            target.failWrite(stream)
            throw e
        }
    }
}
