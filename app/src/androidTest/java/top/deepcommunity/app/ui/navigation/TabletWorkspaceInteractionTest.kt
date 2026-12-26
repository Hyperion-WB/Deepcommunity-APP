package top.deepcommunity.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Synthetic Compose geometry: no account, network, emulator-specific density
 * or physical cutout needed. Complements (not a substitute for) device QA. */
class TabletWorkspaceInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun resizingDuringACollapseKeepsTheSameReaderAndRestoresItsFullViewport() {
        val expanded = mutableStateOf(true)
        val safeWidth = mutableStateOf(820f)
        var enters = 0
        var disposes = 0
        var readerWidth = 0
        var fullWidth = 0
        compose.setContent {
            MaterialTheme {
                val profile = TabletWindowProfile(safeWidth.value, heightDp = 365f, smallestWidthDp = 390f)
                CompositionLocalProvider(LocalTabletWindow provides profile, LocalNavigationMotion provides true) {
                    Box(Modifier.requiredSize(safeWidth.value.dp, 260.dp).onSizeChanged { fullWidth = it.width }) {
                        TabletWorkspace(showMaster = profile.detailSplit && expanded.value,
                            masterWidth = profile.masterWidth, detailKey = "reader", master = { Box(Modifier.fillMaxSize()) },
                            detail = {
                                DisposableEffect(Unit) { enters++; onDispose { disposes++ } }
                                Box(Modifier.fillMaxSize().onSizeChanged { readerWidth = it.width }.testTag("reader"))
                            })
                    }
                }
            }
        }
        compose.onNodeWithTag("tablet-master").assertExists()
        compose.runOnIdle { assertTrue(readerWidth in 1 until fullWidth) }
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { expanded.value = false }
        compose.mainClock.advanceTimeBy(64)
        compose.runOnUiThread { expanded.value = true }
        compose.mainClock.advanceTimeBy(48)
        compose.runOnUiThread { safeWidth.value = 740f }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithTag("tablet-master").assertDoesNotExist()
        compose.onNodeWithTag("reader").assertExists()
        compose.runOnIdle {
            assertEquals(fullWidth, readerWidth)
            assertEquals(1, enters)
            assertEquals(0, disposes)
        }
        compose.runOnIdle { safeWidth.value = 820f }
        compose.onNodeWithTag("tablet-master").assertExists()
        compose.runOnIdle {
            assertTrue(readerWidth in 1 until fullWidth)
            assertEquals(1, enters)
            assertEquals(0, disposes)
        }
    }
}
