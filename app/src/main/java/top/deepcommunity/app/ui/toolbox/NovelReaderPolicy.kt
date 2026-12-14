package top.deepcommunity.app.ui.toolbox

internal enum class NovelPaper(val label: String) {
    System("跟随系统"), Paper("白纸"), Sepia("暖纸"), Night("夜读")
}

internal data class NovelReaderPreferences(
    val size: Int = 20,
    val spacing: Int = 1,
    val paper: NovelPaper = NovelPaper.System,
    val keepAwake: Boolean = false,
) {
    val lineMultiplier: Float get() = LINE_MULTIPLIERS[spacing.coerceIn(LINE_MULTIPLIERS.indices)]
    fun normalized() = copy(size = size.coerceIn(MIN_SIZE, MAX_SIZE), spacing = spacing.coerceIn(LINE_MULTIPLIERS.indices))

    companion object {
        const val MIN_SIZE = 16
        const val MAX_SIZE = 32
        val LINE_MULTIPLIERS = listOf(1.43f, 1.65f, 1.85f, 2.08f)
        val LINE_LABELS = listOf("紧凑", "标准", "宽松", "舒展")
    }
}

internal data class NovelAnchor(val index: Int, val fraction: Int, val signature: String)
internal data class NovelCheckpoint(val chapterId: String, val anchor: NovelAnchor)
internal data class NovelSession(val accountId: String?, val generation: Long)

internal object NovelReaderPolicy {
    private val simpleId = Regex("[A-Za-z0-9_-]{1,80}")
    private val shortSignature = Regex("[0-9a-f]{8}")
    const val MAX_FRACTION = 999

    fun keepScreenOn(optedIn: Boolean, chapterReady: Boolean, resumed: Boolean): Boolean =
        optedIn && chapterReady && resumed

    fun slotKey(owner: String?, book: String): String? {
        if (owner == null || !simpleId.matches(owner) || !simpleId.matches(book)) return null
        return "position:$owner:$book"
    }

    fun restoreIndex(anchor: NovelAnchor?, signatures: List<String>): Int {
        if (anchor == null || signatures.isEmpty()) return 0
        val guess = anchor.index.coerceIn(signatures.indices)
        if (signatures[guess] == anchor.signature) return guess
        // Edited chapters can move a block. Prefer the closest matching paragraph,
        // with the earlier match breaking ties to avoid skipping prose.
        for (distance in 1..signatures.lastIndex) {
            if (signatures.getOrNull(guess - distance) == anchor.signature) return guess - distance
            if (signatures.getOrNull(guess + distance) == anchor.signature) return guess + distance
        }
        return guess
    }

    fun fraction(offset: Int, size: Int): Int {
        if (size <= 0) return 0
        return (offset.toLong() * 1000 / size).coerceIn(0L, MAX_FRACTION.toLong()).toInt()
    }

    fun offset(fraction: Int, size: Int): Int {
        if (size <= 0) return 0
        return (size.toLong() * fraction.coerceIn(0, MAX_FRACTION) / 1000).toInt()
    }

    fun encode(checkpoint: NovelCheckpoint): String? {
        val (index, fraction, signature) = checkpoint.anchor
        if (!simpleId.matches(checkpoint.chapterId) || index < 0 || fraction !in 0..MAX_FRACTION ||
            !shortSignature.matches(signature)) return null
        return "${checkpoint.chapterId}|$index|$fraction|$signature"
    }

    fun decode(value: String?): NovelCheckpoint? {
        val parts = value?.split('|', limit = 5) ?: return null
        if (parts.size != 4 || !simpleId.matches(parts[0]) || !shortSignature.matches(parts[3])) return null
        val index = parts[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val fraction = parts[2].toIntOrNull()?.takeIf { it in 0..MAX_FRACTION } ?: return null
        return NovelCheckpoint(parts[0], NovelAnchor(index, fraction, parts[3]))
    }

    fun signature(text: String): String {
        var hash = 0x811c9dc5.toInt()
        var started = false
        var addSpace = false
        for (char in text) {
            if (char.isWhitespace()) {
                if (started) addSpace = true
                continue
            }
            if (addSpace) hash = (hash xor ' '.code) * 16777619
            hash = (hash xor char.code) * 16777619
            started = true
            addSpace = false
        }
        return Integer.toUnsignedString(hash, 16).padStart(8, '0')
    }
}
