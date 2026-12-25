package top.deepcommunity.app.ui.chat

import kotlin.math.roundToInt

internal sealed interface ChatTrayHandoff {
    data object None : ChatTrayHandoff
    data class FromIme(val startPx: Int) : ChatTrayHandoff
    data object ToIme : ChatTrayHandoff
}

internal data class ChatTrayGeometry(val height: Int, val stickerAlpha: Float)

internal fun chatTrayGeometry(
    ime: Int, imeTarget: Int, picker: Int, pickerFraction: Float,
    stickerOpen: Boolean, handoff: ChatTrayHandoff
): ChatTrayGeometry {
    val fraction = pickerFraction.coerceIn(0f, 1f)
    fun between(from: Int, to: Int, progress: Float) =
        (from + (to - from) * progress).roundToInt().coerceAtLeast(ime)
    return when {
        stickerOpen && handoff is ChatTrayHandoff.FromIme && handoff.startPx > 0 -> {
            val remaining = (ime.toFloat() / handoff.startPx).coerceIn(0f, 1f)
            ChatTrayGeometry(between(picker, handoff.startPx, remaining), 1f - remaining)
        }
        !stickerOpen && handoff == ChatTrayHandoff.ToIme -> {
            if (imeTarget == 0 && ime > 0) return ChatTrayGeometry(ime, 0f)
            val progress = if (imeTarget > 0) (ime.toFloat() / imeTarget).coerceIn(0f, 1f) else 0f
            // A quick reversal may happen before the sticker tray reaches full height.
            // Use the actual reveal fraction rather than jumping to the full panel.
            val shown = (picker * fraction).roundToInt()
            ChatTrayGeometry(between(shown, imeTarget, progress), fraction * (1f - progress))
        }
        !stickerOpen && ime > 0 -> ChatTrayGeometry(ime, 0f)
        else -> ChatTrayGeometry(maxOf(ime, (picker * fraction).roundToInt()), fraction)
    }
}
