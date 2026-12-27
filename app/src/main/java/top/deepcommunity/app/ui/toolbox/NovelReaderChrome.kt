package top.deepcommunity.app.ui.toolbox

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs

/** Only consumed vertical reading drag counts; not fling, restore or horizontal tables. */
internal class NovelReaderChromeTravel {
    private var distance = 0f
    fun reset() { distance = 0f }
    fun shouldHide(dxDp: Float, dyDp: Float, userInput: Boolean, blocked: Boolean): Boolean {
        if (!userInput || blocked || abs(dyDp) <= abs(dxDp)) {
            reset()
            return false
        }
        distance += abs(dyDp)
        return distance >= 18f
    }
}

internal fun novelChromeCenter(x: Float, y: Float, width: Int, height: Int): Boolean =
    width > 0 && height > 0 && x >= width * .16f && x <= width * .84f &&
        y >= height * .24f && y <= height * .76f

/** Final pass: observe, never consume or compete with link/image/selection gestures. */
internal fun Modifier.observeNovelChromeTap(
    enabled: () -> Boolean,
    protectedAt: (Offset) -> Boolean,
    onDown: () -> Unit,
    onTap: () -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
        onDown()
        if (down.type != PointerType.Touch || down.isConsumed || !enabled() ||
            !novelChromeCenter(down.position.x, down.position.y, size.width, size.height) ||
            protectedAt(down.position)) return@awaitEachGesture
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Final).changes.singleOrNull()
                ?: return@awaitEachGesture
            if (change.id != down.id || change.isConsumed ||
                (change.position - down.position).getDistance() > viewConfiguration.touchSlop ||
                change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis)
                return@awaitEachGesture
            if (!change.pressed) {
                if (change.previousPressed && enabled() && !protectedAt(change.position)) onTap()
                return@awaitEachGesture
            }
        }
    }
}
