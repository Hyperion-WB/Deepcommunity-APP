package top.deepcommunity.app.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

internal data class QuickImageRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    internal fun pixels(width: Int, height: Int): IntArray {
        require(width > 0 && height > 0)
        require(left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite())
        require(left >= 0f && top >= 0f && right <= 1f && bottom <= 1f && right > left && bottom > top)
        return intArrayOf(
            floor(left.toDouble() * width).toInt(), floor(top.toDouble() * height).toInt(),
            ceil(right.toDouble() * width).toInt(), ceil(bottom.toDouble() * height).toInt(),
        )
    }
}

internal enum class QuickImageMarkKind { Oval, Redact }
internal data class QuickImageMark(val rect: QuickImageRect, val kind: QuickImageMarkKind)
internal data class QuickImageEditPlan(val crop: QuickImageRect? = null, val marks: List<QuickImageMark> = emptyList())

internal object QuickImageEditEngine {
    private const val maxSide = 2048
    private const val maxUploadBytes = 4_900_000L
    private const val maxCacheAge = 24L * 60 * 60 * 1000

    suspend fun decode(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        require(uri.scheme == "content")
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val w = info.size.width
                val h = info.size.height
                check(w > 0 && h > 0)
                val scale = min(1.0, maxSide.toDouble() / maxOf(w, h))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1))
            }
        } else {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            check(bounds.outWidth > 0 && bounds.outHeight > 0)
            var sample = 1
            while ((maxOf(bounds.outWidth, bounds.outHeight).toLong() + sample - 1) / sample > maxSide) sample *= 2
            val orientation = runCatching {
                resolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                }
            }.getOrNull()
            val bitmap = checkNotNull(resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                })
            })
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            }
            if (matrix.isIdentity) bitmap else {
                try {
                    Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, false)
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }

    suspend fun export(context: Context, uri: Uri, plan: QuickImageEditPlan): File {
        val bitmap = decode(context, uri)
        return try { export(context, bitmap, plan) } finally { bitmap.recycle() }
    }

    suspend fun export(context: Context, bitmap: Bitmap, plan: QuickImageEditPlan): File {
        var candidate: File? = null
        return try {
            withContext(Dispatchers.IO) {
                require(bitmap.width in 1..maxSide && bitmap.height in 1..maxSide && plan.marks.size <= 128)
                val (l, t, r, b) = plan.crop?.pixels(bitmap.width, bitmap.height)
                    ?: intArrayOf(0, 0, bitmap.width, bitmap.height)
                val output = Bitmap.createBitmap(r - l, b - t, Bitmap.Config.ARGB_8888)
                try {
                    val canvas = Canvas(output)
                    canvas.drawBitmap(bitmap, Rect(l, t, r, b), Rect(0, 0, r - l, b - t), null)
                    val paint = Paint()
                    // Opaque masks are flattened last with crisp integer boundaries.
                    for (kind in listOf(QuickImageMarkKind.Oval, QuickImageMarkKind.Redact)) {
                        for (mark in plan.marks) {
                            if (mark.kind != kind) continue
                            val (ml, mt, mr, mb) = mark.rect.pixels(bitmap.width, bitmap.height)
                            val bounds = RectF((ml - l).toFloat(), (mt - t).toFloat(), (mr - l).toFloat(), (mb - t).toFloat())
                            if (kind == QuickImageMarkKind.Redact) {
                                paint.isAntiAlias = false
                                paint.color = Color.BLACK
                                paint.style = Paint.Style.FILL
                                canvas.drawRect(bounds, paint)
                            } else {
                                paint.isAntiAlias = true
                                paint.color = Color.rgb(255, 90, 111)
                                paint.style = Paint.Style.STROKE
                                paint.strokeWidth = (minOf(bitmap.width, bitmap.height) * .007f).coerceAtLeast(2f)
                                canvas.drawOval(bounds, paint)
                            }
                        }
                    }
                    ensureActive()
                    val dir = File(context.cacheDir, "quick-image-edits")
                    check(dir.isDirectory || dir.mkdirs() || dir.isDirectory)
                    val now = System.currentTimeMillis()
                    dir.listFiles()?.forEach { prior ->
                        if (prior.isFile && prior.name.startsWith("edited-") && now - prior.lastModified() > maxCacheAge)
                            prior.delete()
                    }
                    fun encode(extension: String, format: Bitmap.CompressFormat, quality: Int): File {
                        val file = File.createTempFile("edited-", extension, dir)
                        candidate = file
                        file.outputStream().use { check(output.compress(format, quality, it)) }
                        check(file.length() > 0)
                        return file
                    }
                    // Sharp UI text/screenshots use lossless PNG when it fits the
                    // static image API; high-entropy photos compress only AFTER
                    // redundant pixels have been discarded and masks flattened.
                    var file = encode(".png", Bitmap.CompressFormat.PNG, 100)
                    if (file.length() > maxUploadBytes) {
                        file.delete()
                        file = encode(".jpg", Bitmap.CompressFormat.JPEG, 87)
                        if (file.length() > maxUploadBytes) {
                            file.delete()
                            file = encode(".jpg", Bitmap.CompressFormat.JPEG, 74)
                        }
                    }
                    check(file.length() in 1..maxUploadBytes)
                    ensureActive()
                    file
                } finally {
                    output.recycle()
                }
            }
        } catch (e: Exception) {
            candidate?.delete()
            throw e
        }
    }
}
