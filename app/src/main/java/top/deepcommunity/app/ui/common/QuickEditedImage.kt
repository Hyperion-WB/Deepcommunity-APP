package top.deepcommunity.app.ui.common

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Only an editor-produced, private flattened file can be used as a replacement. */
internal data class QuickEditedImage(val file: File, val uri: Uri)

internal fun quickEditedImage(context: Context, file: File): QuickEditedImage? = runCatching {
    val directory = File(context.cacheDir, "quick-image-edits").canonicalFile
    val candidate = file.canonicalFile
    if (candidate.parentFile != directory || !candidate.isFile || candidate.length() <= 0L ||
        candidate.extension.lowercase() !in setOf("png", "jpg")) return null
    QuickEditedImage(candidate, FileProvider.getUriForFile(context, context.packageName + ".shared-images", candidate))
}.getOrNull()
