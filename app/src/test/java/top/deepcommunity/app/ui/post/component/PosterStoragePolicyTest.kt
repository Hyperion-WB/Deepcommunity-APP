package top.deepcommunity.app.ui.post.component

import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PosterStoragePolicyTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun nullStreamAndEncoderFailureNeverPublish() {
        var published = false
        val publish = { published = true; true }
        assertFalse(finishPosterWrite({ null }, { error("Encoder called without stream") }, publish))
        assertFalse(finishPosterWrite({ ByteArrayOutputStream() }, { false }, publish))
        assertFalse(published)
    }

    @Test
    fun streamClosesBeforePublishingAndRejectedPublishFails() {
        var closed = false
        val stream = object : ByteArrayOutputStream() {
            override fun close() { closed = true }
        }
        assertFalse(finishPosterWrite({ stream }, { it.write(42); true }, {
            assertTrue(closed)
            false
        }))
        assertTrue(finishPosterWrite({ stream }, { it.write(1); true }, { closed }))
    }

    @Test(expected = IOException::class)
    fun closeErrorStopsPublish() {
        val stream = object : ByteArrayOutputStream() {
            override fun close() { throw IOException("disk write failed") }
        }
        finishPosterWrite({ stream }, { true }, { error("Published incomplete file") })
    }

    @Test
    fun pruningLeavesRecentAndUnrelatedFilesAndNestedDirectoriesAlone() {
        val directory = temporary.newFolder()
        val now = System.currentTimeMillis()
        val old = now - SHARE_POSTER_RETENTION_MS - 120_000L
        val stale = directory.resolve("poster-9001.png").apply { writeText("old"); assertTrue(setLastModified(old)) }
        val recent = directory.resolve("poster-9002.png").apply { writeText("new") }
        val unrelated = directory.resolve("unrelated.png").apply { writeText("other"); assertTrue(setLastModified(old)) }
        val nested = directory.resolve("poster-9003.png").apply { mkdir(); assertTrue(setLastModified(old)) }
        pruneStaleSharePosters(directory, now)
        assertFalse(stale.exists())
        assertTrue(recent.isFile)
        assertTrue(unrelated.isFile)
        assertTrue(nested.isDirectory)
    }
}
