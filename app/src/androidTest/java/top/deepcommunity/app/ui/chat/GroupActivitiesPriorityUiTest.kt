package top.deepcommunity.app.ui.chat

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.core.network.ChatSocketOpened
import top.deepcommunity.app.data.model.DrawGuessBoardSummaryDto
import top.deepcommunity.app.data.model.FeihuaStateDetailDto
import top.deepcommunity.app.data.model.FeihuaStateDto
import top.deepcommunity.app.data.model.IdiomChainDetailDto
import top.deepcommunity.app.data.model.IdiomChainStateDto
import top.deepcommunity.app.data.model.UndercoverMatchDto

class GroupActivitiesPriorityUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    // Synthetic room snapshots use the same DTO-to-status functions as the
    // actual repository source; there are no production or network calls.
    private class FixtureSource : GroupGameHintSource {
        val reads = CopyOnWriteArrayList<Pair<String, GameHintLane>>()
        override val openedConnections = MutableStateFlow<ChatSocketOpened?>(null)
        override val realtime = MutableSharedFlow<String>()

        override suspend fun hint(roomId: String, lane: GameHintLane): GroupGameHint? {
            reads.add(roomId to lane)
            return when (roomId to lane) {
                "room-a" to GameHintLane.Idioms -> idiomGameHint(IdiomChainStateDto(
                    active = true, gameId = "idiom-a", state = IdiomChainDetailDto(currentChar = "春"),
                ))
                "room-a" to GameHintLane.Draw -> drawGameHint(listOf(
                    DrawGuessBoardSummaryDto("draw-a", status = "drawing", endsAt = 161_000L),
                ), 100_000L)
                "room-b" to GameHintLane.Match -> queueGameHint(UndercoverMatchDto(
                    phase = "searching", count = 4, target = 10, min = 5,
                    remainingSeconds = 60, joined = true, roundId = "match-b",
                ))
                "room-b" to GameHintLane.Feihua -> feihuaGameHint(FeihuaStateDto(
                    active = true, gameId = "poem-b", remainingSeconds = 70, state = FeihuaStateDetailDto(flag = "月"),
                ))
                else -> null
            }
        }
    }

    private fun tag(activity: GroupActivity) = "group-activity-${activity.name}"
    private fun marker(label: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, label)
    private val unmarked = SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription)

    private fun awaitMarker(label: String) {
        compose.waitUntil(30_000L) {
            compose.onAllNodes(marker(label)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun verifiedRunningGamesRiseTogetherAndKeepTheirEntryInDarkTheme() {
        val source = FixtureSource()
        val opened = AtomicReference<GroupActivity?>(null)
        val lifecycle = compose.activity.lifecycle
        compose.setContent {
            DeepCommunityTheme(darkTheme = true) {
                val hints = rememberGroupGameHints("room-a", "viewer", source, lifecycle,
                    enabled = true, readingGame = false, menuVisible = true)
                GroupActivitiesSheet(hints, onDismiss = {}, onOpen = { opened.set(it) })
            }
        }
        awaitMarker("可加入")
        compose.onNodeWithTag(tag(GroupActivity.Idioms)).assert(marker("进行中"))
        compose.onNodeWithTag(tag(GroupActivity.DrawGuess)).assert(marker("可加入"))
        compose.onNodeWithTag(tag(GroupActivity.Fortune)).assert(unmarked)
        compose.onNodeWithTag(tag(GroupActivity.Poll)).assert(unmarked)
        fun top(activity: GroupActivity) = compose.onNodeWithTag(tag(activity)).fetchSemanticsNode().boundsInRoot.top
        assertTrue(top(GroupActivity.Idioms) < top(GroupActivity.DrawGuess))
        assertTrue(top(GroupActivity.DrawGuess) < top(GroupActivity.Fortune))
        assertTrue(source.reads.all { it.first == "room-a" })
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val image = instrumentation.uiAutomation.takeScreenshot()
        File(instrumentation.targetContext.filesDir, "group-active-games.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNodeWithTag(tag(GroupActivity.DrawGuess)).performClick()
        compose.waitUntil(30_000L) { opened.get() == GroupActivity.DrawGuess }
    }

    @Test fun roomChangesClearMarkersAndMenuOnlyReadsDoNotRunWhileClosed() {
        val source = FixtureSource()
        val room = mutableStateOf("room-a")
        val menu = mutableStateOf(false)
        val lifecycle = compose.activity.lifecycle
        compose.setContent {
            DeepCommunityTheme(darkTheme = false) {
                val hints = rememberGroupGameHints(room.value, "viewer", source, lifecycle,
                    enabled = true, readingGame = false, menuVisible = menu.value)
                if (menu.value) GroupActivitiesSheet(hints, onDismiss = { menu.value = false }, onOpen = {})
            }
        }
        val ordinary = activeGameHintLanes(false)
        val menuOnly = activeGameHintLanes(true) - ordinary
        compose.waitUntil(30_000L) {
            source.reads.filter { it.first == "room-a" }.map { it.second }.toSet().containsAll(ordinary)
        }
        assertFalse(source.reads.any { it.first == "room-a" && it.second in menuOnly })
        compose.runOnIdle { menu.value = true }
        awaitMarker("进行中")
        compose.onNodeWithTag(tag(GroupActivity.Idioms)).assert(marker("进行中"))
        compose.runOnIdle { menu.value = false; room.value = "room-b" }
        compose.waitUntil(30_000L) {
            source.reads.filter { it.first == "room-b" }.map { it.second }.toSet().containsAll(ordinary)
        }
        assertFalse(source.reads.any { it.first == "room-b" && it.second in menuOnly })
        compose.runOnIdle { menu.value = true }
        awaitMarker("匹配中")
        compose.waitUntil(30_000L) {
            source.reads.any { it == ("room-b" to GameHintLane.Feihua) } &&
                compose.onAllNodes(marker("进行中")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(tag(GroupActivity.Idioms)).assert(unmarked)
        compose.onNodeWithTag(tag(GroupActivity.DrawGuess)).assert(unmarked)
        compose.onNodeWithTag(tag(GroupActivity.Feihua)).assert(marker("进行中"))
        compose.onNodeWithTag(tag(GroupActivity.Undercover)).assert(marker("匹配中"))
        compose.onNodeWithTag(tag(GroupActivity.Fortune)).assertExists()
        assertEquals(1, compose.onAllNodes(marker("进行中")).fetchSemanticsNodes().size)
    }
}
