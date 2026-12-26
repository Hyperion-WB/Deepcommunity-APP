package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Real Compose coordinates, no messages, network or gesture timing thresholds. */
@RunWith(AndroidJUnit4::class)
class ChatGestureGeometryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun gestureUsesCurrentPositionAfterMoveAndNeverUsesDetachedCoordinates() {
        val tracker = ChatRowBounds()
        val shift = mutableIntStateOf(0)
        val visible = mutableStateOf(true)
        compose.setContent {
            Column(Modifier.size(180.dp)) {
                if (visible.value) Box(Modifier.offset(y = shift.intValue.dp).size(40.dp)
                    .onGloballyPositioned { tracker.coordinates = it })
            }
        }
        var initialTop = 0f
        compose.runOnIdle {
            val initial = tracker.current()
            assertNotNull(initial)
            initialTop = initial!!.top
            shift.intValue = 24
        }
        compose.runOnIdle {
            assertTrue(tracker.current()!!.top > initialTop)
            visible.value = false
        }
        compose.runOnIdle { assertNull(tracker.current()) }
    }
}
