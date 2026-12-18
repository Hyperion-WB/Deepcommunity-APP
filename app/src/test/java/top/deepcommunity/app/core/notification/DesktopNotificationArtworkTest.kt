package top.deepcommunity.app.core.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.launcher.DesktopIcon
import top.deepcommunity.app.launcher.notificationResource
import top.deepcommunity.app.launcher.previewResource

class DesktopNotificationArtworkTest {
    @Test fun everyLauncherChoiceHasItsOwnMonochromeMarkAndColorArtwork() {
        val styles = DesktopIcon.entries
        val small = styles.map { it.notificationResource() }
        val large = styles.map { it.previewResource() }
        assertEquals(33, styles.size)
        assertEquals(styles.size, small.toSet().size)
        assertEquals(styles.size, large.toSet().size)
        assertTrue(small.none { it == 0 })
        assertTrue(large.none { it == 0 })
    }
}
