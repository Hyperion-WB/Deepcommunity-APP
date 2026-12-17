package top.deepcommunity.app.core.designsystem.component

internal data class FarmGlyphFrame(val shape: Float, val ink: Float, val detail: Float) {
    companion object {
        fun at(gesture: Float, selected: Float, motion: Boolean): FarmGlyphFrame {
            if (!motion) return FarmGlyphFrame(0f, 1f, 0f)
            return FarmGlyphFrame(
                maxOf(glyphTouchBloom(gesture), glyphAccent(selected)),
                actionStrokeFraction(gesture, selected, true),
                maxOf(glyphPulse(gesture, .11f, .67f, 1.58f), glyphPulse(selected, .12f, .65f, 1f))
            )
        }
    }
}
