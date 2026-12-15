package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Keep non-message status outside the lazy list and above its existing
 * unread overlay. Its presence must not change message anchor indices. */
@Composable
internal fun ChatRealtimeSurface(
    status: ChatRealtimeSync,
    onResume: () -> Unit,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Column(modifier) {
        ChatRealtimeStatus(status, onResume, onReload, Modifier.fillMaxWidth().padding(horizontal = 10.dp))
        Box(Modifier.fillMaxWidth().weight(1f), content = content)
    }
}
