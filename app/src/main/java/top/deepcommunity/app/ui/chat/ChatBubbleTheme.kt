package top.deepcommunity.app.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import top.deepcommunity.app.core.common.ParsedChatContent
import androidx.compose.material3.MaterialTheme

internal data class ChatBubbleTheme(val fill: Color, val ink: Color)

/** Use the same surface/ink pair before and after delivery. Art, envelopes,
 * and interactive cards keep their own layout and contrast. */
@Composable
internal fun themedOutgoingChat(parsed: ParsedChatContent, own: Boolean = true): ChatBubbleTheme? {
    if (!own || parsed.pureText.isBlank() || parsed.drawStandaloneMedia || parsed.envelope != null ||
        parsed.articleShare != null || parsed.fishShare != null || parsed.isDice || parsed.isCheckin ||
        parsed.isChain || parsed.isFortune || parsed.isFeihua || parsed.isPoll) return null
    val colors = MaterialTheme.colorScheme
    return ChatBubbleTheme(colors.surfaceVariant, colors.onSurface)
}
