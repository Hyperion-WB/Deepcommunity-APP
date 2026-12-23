package top.deepcommunity.app.ui.chat

internal data class ChatFittedMediaSize(val width: Float, val height: Float)

/** The enclosing message slot is fixed; only the visible rectangle is fitted. */
internal fun chatFittedMediaSize(width: Float, height: Float, ratio: Float?): ChatFittedMediaSize {
    if (ratio == null || !ratio.isFinite() || ratio <= 0f) return ChatFittedMediaSize(width, height)
    return if (ratio <= width / height) {
        ChatFittedMediaSize((height * ratio).coerceIn(1f, width), height)
    } else {
        ChatFittedMediaSize(width, (width / ratio).coerceIn(1f, height))
    }
}
