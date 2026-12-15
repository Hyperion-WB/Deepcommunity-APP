package top.deepcommunity.app.data.repository

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.InputStream
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.Buffer

internal const val MAX_STICKER_BYTES = 8 * 1024 * 1024
internal const val MAX_STICKER_SIDE = 1200
internal class InvalidSticker(reason: String) : Exception(reason)

/** A content provider's reported length and type are advisory, not trusted. */
internal fun readStickerBytes(input: InputStream): ByteArray {
    val data = Buffer()
    val chunk = ByteArray(16 * 1024)
    while (true) {
        val n = input.read(chunk, 0, minOf(chunk.size, MAX_STICKER_BYTES + 1 - data.size.toInt()))
        if (n < 0) break
        if (n == 0) throw InvalidSticker("无法读取图片，请重新选择")
        if (data.size + n > MAX_STICKER_BYTES) throw InvalidSticker("表情原图不能超过 8 MB")
        data.write(chunk, 0, n)
    }
    if (data.size == 0L) throw InvalidSticker("所选图片为空")
    return data.readByteArray()
}

internal fun stickerPart(data: ByteArray, type: String): MultipartBody.Part {
    val ext = when (type) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/gif" -> "gif"
        "image/webp" -> "webp"
        else -> throw InvalidSticker("请选择 JPG、PNG、GIF 或 WebP 图片")
    }
    if (data.size !in 1..MAX_STICKER_BYTES) throw InvalidSticker("图片为空或超过 8 MB")
    return MultipartBody.Part.createFormData("file", "sticker.$ext", data.toRequestBody(type.toMediaType()))
}

internal fun prepareStickerUpload(input: InputStream): MultipartBody.Part {
    val bytes = readStickerBytes(input)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val side = maxOf(bounds.outWidth, bounds.outHeight)
    if (minOf(bounds.outWidth, bounds.outHeight) <= 0) throw InvalidSticker("图片格式无法识别")
    if (bounds.outMimeType != "image/jpeg") {
        // Never flatten a GIF, animated WebP or APNG to its first frame.
        if (side > MAX_STICKER_SIDE) throw InvalidSticker("动图和透明图片的长边不能超过 1200 像素")
        return stickerPart(bytes, bounds.outMimeType.orEmpty())
    }
    // Mobile photos usually exceed the site's 1200px limit. Decode only a
    // bounded sample, apply EXIF orientation and strip GPS/other metadata.
    val orientation = runCatching {
        ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
    }.getOrDefault(1)
    val options = BitmapFactory.Options().apply {
        while (side / inSampleSize.coerceAtLeast(1) > MAX_STICKER_SIDE * 2) inSampleSize = inSampleSize.coerceAtLeast(1) * 2
    }
    val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        ?: throw InvalidSticker("照片无法解码")
    val scale = minOf(1f, MAX_STICKER_SIDE.toFloat() / maxOf(source.width, source.height))
    val transform = Matrix().apply {
        when (orientation) {
            2 -> setScale(-1f, 1f)
            3 -> setRotate(180f)
            4 -> setScale(1f, -1f)
            5 -> { setRotate(90f); postScale(-1f, 1f) }
            6 -> setRotate(90f)
            7 -> { setRotate(-90f); postScale(-1f, 1f) }
            8 -> setRotate(-90f)
        }
        postScale(scale, scale)
    }
    val resized = Bitmap.createBitmap(source, 0, 0, source.width, source.height, transform, true)
    try {
        val result = ByteArrayOutputStream()
        if (!resized.compress(Bitmap.CompressFormat.JPEG, 94, result)) throw InvalidSticker("照片处理失败")
        return stickerPart(result.toByteArray(), "image/jpeg")
    } finally {
        if (resized !== source) resized.recycle()
        source.recycle()
    }
}
