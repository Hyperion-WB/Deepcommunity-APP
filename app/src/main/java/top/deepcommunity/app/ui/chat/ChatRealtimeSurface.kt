package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Status and unread controls are overlays, never siblings that resize the
 * message viewport or use the keyboard inset. Keep them in one stack so the
 * two controls cannot cover each other. */
@Composable
internal fun ChatRealtimeSurface(
    status: ChatRealtimeSync,
    onResume: () -> Unit,
    onReload: () -> Unit,
    preferUnread: Boolean,
    modifier: Modifier = Modifier,
    unread: @Composable ColumnScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier) {
        Box(Modifier.fillMaxSize(), content = content)
        Column(
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            unread()
            ChatRealtimeStatus(chatOverlayStatus(status, preferUnread), onResume, onReload)
        }
    }
}
