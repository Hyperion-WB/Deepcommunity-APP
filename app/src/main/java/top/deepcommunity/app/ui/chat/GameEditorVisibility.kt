package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** After the system keyboard settles, reveal the entire focused row, including
 * the trailing action, instead of only moving the text cursor into view. */
internal data class GameEditorVisibility(val row: Modifier, val field: Modifier)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun rememberGameEditorVisibility(): GameEditorVisibility {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    LaunchedEffect(requester, focused, ime, density) {
        if (focused) snapshotFlow { ime.getBottom(density) }.collectLatest { bottom ->
            if (bottom > 0) {
                delay(75L)
                requester.bringIntoView()
            }
        }
    }
    return GameEditorVisibility(
        row = Modifier.bringIntoViewRequester(requester),
        field = Modifier.onFocusChanged { focused = it.isFocused },
    )
}
