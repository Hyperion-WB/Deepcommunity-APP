package top.deepcommunity.app.ui.toolbox

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import top.deepcommunity.app.data.model.BookResumeDto

internal data class CloudNovelAnchor(val paragraph: Int, val fraction: Int, val fingerprint: String) {
    fun valid() = paragraph in 0..1_000_000 && fraction in 0..1000 && shortFingerprint.matches(fingerprint)

    companion object {
        private val shortFingerprint = Regex("[0-9a-f]{8}")

        fun from(saved: BookResumeDto?): CloudNovelAnchor? {
            if (saved == null || saved.postId.isBlank()) return null
            return CloudNovelAnchor(saved.paragraph ?: return null, saved.fraction ?: return null,
                saved.fingerprint ?: return null).takeIf { it.valid() }
        }
    }
}

internal data class CloudNovelPosition(val chapterId: String, val anchor: CloudNovelAnchor) {
    /** Fine movement stays precise on this device, but should not cause a network request. */
    fun materiallyDiffersFrom(old: CloudNovelPosition?): Boolean =
        old == null || old.chapterId != chapterId || anchor.paragraph != old.anchor.paragraph ||
            anchor.fingerprint != old.anchor.fingerprint || kotlin.math.abs(anchor.fraction - old.anchor.fraction) >= 35
}

@Serializable
internal data class NovelPositionRequest(
    @SerialName("owner_id") val ownerId: String,
    @SerialName("post_id") val postId: String,
    val paragraph: Int,
    val fraction: Int,
    val fingerprint: String,
    val revision: Int,
)

@Serializable
internal data class NovelPositionReceipt(val revision: Int)

internal data class RestoredNovelAnchor(val local: NovelAnchor, val exactText: Boolean)

internal fun webNovelFingerprint(text: String): String {
    var hash = 0x811c9dc5.toInt()
    var seenText = false
    var pendingSpace = false
    for (char in text) {
        // Same as JS .trim().replace(/\s+/g, ' ') and hash UTF-16 code units.
        if (char in '\u0009'..'\u000d' || char in '\u2000'..'\u200a' || char in webExtraSpaces) {
            if (seenText) pendingSpace = true
        } else {
            if (pendingSpace) hash = (hash xor ' '.code) * 16777619
            hash = (hash xor char.code) * 16777619
            pendingSpace = false
            seenText = true
        }
    }
    return Integer.toUnsignedString(hash, 16).padStart(8, '0')
}

private val webExtraSpaces = charArrayOf(' ', '\u00a0', '\u1680', '\u2028', '\u2029', '\u202f', '\u205f', '\u3000', '\ufeff')

/** Website indexes prose only. Native rows additionally include a title, and plain text is chunked. */
internal class NovelCloudProjection private constructor(
    private val localHashes: List<String>,
    private val webHashes: List<String>,
    private val nativeEnds: IntArray? = null,
    private val webStarts: IntArray? = null,
    private val webEnds: IntArray? = null,
) {
    fun capture(local: NovelAnchor): CloudNovelAnchor? {
        val row = local.index - 1  // The native title is not a website paragraph.
        if (row < 0 || local.index !in localHashes.indices) return null
        if (nativeEnds == null || webStarts == null || webEnds == null) {
            return CloudNovelAnchor(row, local.fraction, webHashes.getOrNull(row) ?: return null)
        }
        val begin = nativeEnds.getOrNull(row - 1) ?: 0
        val end = nativeEnds.getOrNull(row) ?: return null
        val offset = begin + (end - begin).toLong().times(local.fraction).div(1000).toInt()
        val paragraph = floorIndex(webStarts, offset)
        val length = webEnds[paragraph] - webStarts[paragraph]
        val fraction = NovelReaderPolicy.fraction(offset - webStarts[paragraph], length)
        return CloudNovelAnchor(paragraph, fraction, webHashes[paragraph])
    }

    fun restore(anchor: CloudNovelAnchor): RestoredNovelAnchor? {
        if (webHashes.isEmpty() || localHashes.size < 2 || !anchor.valid()) return null
        val paragraph = NovelReaderPolicy.restoreIndex(NovelAnchor(anchor.paragraph, anchor.fraction, anchor.fingerprint), webHashes)
        val exact = webHashes[paragraph] == anchor.fingerprint
        val fraction = if (exact) anchor.fraction.coerceAtMost(NovelReaderPolicy.MAX_FRACTION) else 0
        val local = if (nativeEnds == null || webStarts == null || webEnds == null) {
            NovelAnchor(paragraph + 1, fraction, localHashes[paragraph + 1])
        } else {
            val begin = webStarts[paragraph]
            val offset = begin + ((webEnds[paragraph] - begin).toLong() * fraction / 1000).toInt()
            val row = floorIndex(nativeEnds, offset).let { i ->
                if (nativeEnds[i] <= offset && i < nativeEnds.lastIndex) i + 1 else i
            }.coerceAtMost(nativeEnds.lastIndex)
            val rowStart = nativeEnds.getOrNull(row - 1) ?: 0
            NovelAnchor(row + 1, NovelReaderPolicy.fraction(offset - rowStart, nativeEnds[row] - rowStart), localHashes[row + 1])
        }
        return RestoredNovelAnchor(local, exact)
    }

    companion object {
        fun rich(local: List<String>, web: List<String>) = NovelCloudProjection(local, web)

        fun plain(local: List<String>, text: String, rowLengths: List<Int>): NovelCloudProjection? {
            if (rowLengths.isEmpty() || rowLengths.sum() != text.length || rowLengths.size >= local.size) return null
            val starts = mutableListOf(0)
            val ends = mutableListOf<Int>()
            val hashes = mutableListOf<String>()
            for (offset in text.indices) {
                if (text[offset] != '\n') continue
                val start = starts.last()
                val end = if (offset > start && text[offset - 1] == '\r') offset - 1 else offset
                ends.add(end)
                hashes.add(webNovelFingerprint(text.substring(start, end)))
                starts.add(offset + 1)
            }
            ends.add(text.length)
            hashes.add(webNovelFingerprint(text.substring(starts.last())))
            var accumulated = 0
            val nativeEnds = rowLengths.map { accumulated += it; accumulated }.toIntArray()
            return NovelCloudProjection(local, hashes, nativeEnds, starts.toIntArray(), ends.toIntArray())
        }

        private fun floorIndex(sorted: IntArray, target: Int): Int {
            val found = sorted.binarySearch(target)
            return if (found < 0) (-found - 2).coerceAtLeast(0) else found
        }
    }
}
