package top.deepcommunity.app.ui.post

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal data class CommentDraftKey(val accountId: String, val postId: String) {
    // Length prefix makes account/post boundaries unambiguous before hashing.
    val fileName: String = MessageDigest.getInstance("SHA-256")
        .digest("${accountId.length}:$accountId$postId".encodeToByteArray())
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

@Serializable
internal data class CommentDraft(
    val revision: String,
    val text: String,
    val replyId: String? = null,
    val replyName: String? = null,
) {
    val isEmpty: Boolean get() = text.isEmpty() && replyId == null
}

internal fun matchesCommentDraftReceipt(sentRevision: String?, currentRevision: String?): Boolean =
    sentRevision == currentRevision

/** Serialized, application-owned work survives a screen closing. Drafts are
 * stored only in no-backup storage, encrypted by an Android Keystore key. */
@Singleton
class CommentDraftStore @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json,
) {
    private val directory = File(context.noBackupFilesDir, "comment-drafts")
    private val commands = Channel<() -> Unit>(Channel.UNLIMITED)
    private class PendingWrite(val key: CommentDraftKey, var value: CommentDraft)
    private val queueLock = Any()
    private var tailWrite: PendingWrite? = null

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            for (command in commands) command()
        }
    }

    internal fun stage(key: CommentDraftKey, draft: CommentDraft) {
        synchronized(queueLock) {
            val tail = tailWrite
            if (tail?.key == key) {
                tail.value = draft
                return
            }
            val pending = PendingWrite(key, draft)
            tailWrite = pending
            commands.trySend {
                val latest = synchronized(queueLock) {
                    if (tailWrite === pending) tailWrite = null
                    pending.value
                }
                runCatching { if (latest.isEmpty) file(key).delete() else write(key, latest) }
            }
        }
    }

    // A read/receipt fences the tail: a later edit must get its own slot and
    // never be reordered across this observation or conditional removal.
    private fun fenced(command: () -> Unit) {
        synchronized(queueLock) {
            tailWrite = null
            commands.trySend(command)
        }
    }

    internal suspend fun load(key: CommentDraftKey): CommentDraft? {
        val response = CompletableDeferred<CommentDraft?>()
        fenced { response.complete(runCatching { read(key) }.getOrNull()) }
        return response.await()
    }

    internal fun clearIfMatching(key: CommentDraftKey, revision: String) {
        fenced {
            runCatching {
                if (read(key)?.revision == revision) file(key).delete()
            }
        }
    }

    private fun file(key: CommentDraftKey): AtomicFile = AtomicFile(File(directory, key.fileName))

    private val keyMaterial by lazy(::loadSecretKey)

    private fun loadSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build())
        }.generateKey()
    }

    private fun read(key: CommentDraftKey): CommentDraft? {
        val file = file(key)
        val data = file.openRead().use { it.readBytes() }
        if (data.size !in 30..MAX_RECORD_BYTES || data[0] != FORMAT) return null
        val cipher = Cipher.getInstance(CIPHER).apply {
            init(Cipher.DECRYPT_MODE, keyMaterial, GCMParameterSpec(128, data, 1, 12))
            updateAAD(key.fileName.encodeToByteArray())
        }
        return json.decodeFromString(CommentDraft.serializer(), cipher.doFinal(data, 13, data.size - 13).decodeToString())
    }

    private fun write(key: CommentDraftKey, draft: CommentDraft) {
        val plain = json.encodeToString(CommentDraft.serializer(), draft).encodeToByteArray()
        if (plain.size + 29 > MAX_RECORD_BYTES) return
        val cipher = Cipher.getInstance(CIPHER).apply {
            init(Cipher.ENCRYPT_MODE, keyMaterial)
            updateAAD(key.fileName.encodeToByteArray())
        }
        check(cipher.iv.size == 12)
        val bytes = byteArrayOf(FORMAT) + cipher.iv + cipher.doFinal(plain)
        if (!directory.isDirectory && !directory.mkdirs()) return
        val target = file(key)
        val output = target.startWrite()
        try {
            output.write(bytes)
            target.finishWrite(output)
        } catch (error: Exception) {
            target.failWrite(output)
            throw error
        }
    }

    private companion object {
        const val KEY_ALIAS = "deepcommunity_comment_drafts_v1"
        const val CIPHER = "AES/GCM/NoPadding"
        const val FORMAT: Byte = 1
        const val MAX_RECORD_BYTES = 96 * 1024
    }
}
