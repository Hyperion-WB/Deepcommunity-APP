package top.deepcommunity.app.ui.post

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ArticleReaderRestoreTest {
    @get:Rule val compose = createComposeRule()

    @Test fun restoredLongArticleIsNotClampedByItsTemporaryTwoRowLayout() {
        val restoration = StateRestorationTester(compose)
        lateinit var parseBody: () -> Unit
        lateinit var readIndex: () -> Int
        restoration.setContent {
            // Simulate a real configuration recreation: parser state starts empty
            // again, real list state is saveable, no cross-entry history to help it.
            val parsed = remember { mutableStateOf(false) }
            val scroll = rememberAuthorizedReaderScroll(null, "post", if (parsed.value) 80 else null, 1L) { 1L }
            SideEffect { parseBody = { parsed.value = true }; readIndex = { scroll.firstVisibleItemIndex } }
            LazyColumn(Modifier.height(144.dp).testTag("reader"), state = scroll) {
                items(if (parsed.value) 80 else 2) { BasicText("row " + it, Modifier.height(48.dp)) }
            }
        }
        compose.runOnIdle { parseBody() }
        compose.onNodeWithTag("reader").performScrollToIndex(36)
        compose.runOnIdle { assertEquals(36, readIndex()) }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { assertEquals(0, readIndex()); parseBody() }
        compose.runOnIdle { assertEquals(36, readIndex()) }
    }

    @Test fun sidebarReplacementBackToArticleRestoresItsPointWithoutRetainingEitherView() {
        val history = ArticleReaderHistory()
        val selected = mutableStateOf("A")
        lateinit var readIndex: () -> Int
        compose.setContent {
            key(selected.value) {
                val scroll = rememberAuthorizedReaderScroll(history, selected.value, 80, 9L) { 9L }
                SideEffect { readIndex = { scroll.firstVisibleItemIndex } }
                LazyColumn(Modifier.height(144.dp).testTag("reader"), state = scroll) {
                    items(80) { BasicText("row " + it, Modifier.height(48.dp)) }
                }
            }
        }
        compose.onNodeWithTag("reader").performScrollToIndex(28)
        compose.runOnIdle { selected.value = "B" }
        compose.runOnIdle { assertEquals(0, readIndex()); selected.value = "A" }
        compose.runOnIdle { assertEquals(28, readIndex()) }
    }
}
