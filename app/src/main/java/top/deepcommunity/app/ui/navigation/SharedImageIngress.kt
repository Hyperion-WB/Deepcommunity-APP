package top.deepcommunity.app.ui.navigation

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Process
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import java.io.File
import java.util.UUID

class SharedImageProvider : FileProvider()

internal fun Intent.readSharedImage(): Uri? {
    if (!isImageShare(action, type)) return null
    return runCatching {
        val explicit = if (Build.VERSION.SDK_INT >= 33) getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            else @Suppress("DEPRECATION") getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        val offered = clipData
        if (offered != null && offered.itemCount != 1) return null
        val clipUri = offered?.getItemAt(0)?.uri
        if (explicit != null && clipUri != null && explicit != clipUri) return null
        (explicit ?: clipUri)?.takeIf { it.scheme == "content" && !it.authority.isNullOrBlank() }
    }.getOrNull()
}

internal fun Context.hasSharedImageGrant(uri: Uri): Boolean =
    checkUriPermission(uri, Process.myPid(), Process.myUid(), Intent.FLAG_GRANT_READ_URI_PERMISSION) ==
        PackageManager.PERMISSION_GRANTED

internal class StagedSharedImage(val file: File, val uri: Uri, val generation: Long, val id: Long) {
    fun delete() { file.delete() }
}

private val stageMutex = java.util.concurrent.locks.ReentrantLock()

internal suspend fun stageSharedImage(context: Context, source: Uri, ownerGeneration: Long, id: Long): StagedSharedImage? =
    runInterruptible(Dispatchers.IO) {
        stageMutex.lockInterruptibly()
        try {
            if (source.scheme != "content" || !context.hasSharedImageGrant(source)) return@runInterruptible null
            val folder = File(context.cacheDir, "shared-images").apply { mkdirs() }
            val now = System.currentTimeMillis()
            folder.listFiles()?.forEach {
                if (now - it.lastModified() !in 0..SHARED_IMAGE_TTL) it.delete()
            }
            if ((folder.listFiles()?.size ?: 0) >= 8) return@runInterruptible null
            val temporary = File(folder, UUID.randomUUID().toString() + ".part")
            var complete: File? = null
            var keep = false
            try {
                val resolver = context.contentResolver
                val typed = resolver.getType(source)
                if (typed != null && !typed.startsWith("image/", true) && typed != "application/octet-stream") return@runInterruptible null
                val input = resolver.openInputStream(source) ?: return@runInterruptible null
                input.use { stream ->
                    temporary.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var size = 0L
                        while (true) {
                            if (Thread.interrupted()) throw InterruptedException()
                            val read = stream.read(buffer)
                            if (read < 0) break
                            size += read
                            if (size > SHARED_IMAGE_MAX_BYTES || read == 0) return@runInterruptible null
                            output.write(buffer, 0, read)
                        }
                        if (size == 0L) return@runInterruptible null
                    }
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(temporary.absolutePath, bounds)
                if (!acceptableSharedImageDimensions(bounds.outWidth, bounds.outHeight)) return@runInterruptible null
                val extension = when (bounds.outMimeType) {
                    "image/jpeg" -> "jpg"
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    "image/gif" -> "gif"
                    "image/heif", "image/heic" -> "heic"
                    "image/avif" -> "avif"
                    else -> return@runInterruptible null
                }
                val result = File(folder, temporary.nameWithoutExtension + "." + extension)
                complete = result
                if (!temporary.renameTo(result)) return@runInterruptible null
                val uri = FileProvider.getUriForFile(context, context.packageName + ".shared-images", result)
                keep = true
                StagedSharedImage(result, uri, ownerGeneration, id)
            } finally {
                temporary.delete()
                if (!keep) complete?.delete()
            }
        } finally {
            stageMutex.unlock()
        }
    }
