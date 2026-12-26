package top.deepcommunity.app.ui.profile

import java.io.ByteArrayOutputStream
import java.io.InputStream

internal const val PROFILE_AVATAR_MAX_BYTES = 5 * 1024 * 1024

/** Never read an unbounded content-provider stream into the heap. */
internal fun readProfileAvatar(stream: InputStream, maxBytes: Int = PROFILE_AVATAR_MAX_BYTES): ByteArray =
    stream.use { source ->
        require(maxBytes > 0)
        val buffer = ByteArray(16 * 1024)
        val output = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
        while (true) {
            val count = source.read(buffer)
            if (count < 0) break
            if (count == 0) throw IllegalArgumentException("无法读取图片")
            require(count <= maxBytes - output.size()) { "头像图片不得超过 5 MB" }
            output.write(buffer, 0, count)
        }
        require(output.size() > 0) { "图片为空" }
        output.toByteArray()
    }
