package top.deepcommunity.app.core.common

internal object ContentWaveTiming {
    const val step = 35
    private const val maxRank = 5
    private const val travel = 220
    const val duration = step * maxRank + travel

    fun visibility(elapsedMillis: Float, rank: Int): Float {
        if (rank !in 0..maxRank) return 1f
        val t = ((elapsedMillis - rank * step) / travel).coerceIn(0f, 1f)
        return 1f - (1f - t) * (1f - t) * (1f - t)
    }
}
