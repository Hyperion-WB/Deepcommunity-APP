package top.deepcommunity.app.ui.navigation

import org.junit.Assert.*
import org.junit.Test

class SharedImageIntakePolicyTest {
    @Test fun acceptsOnlySingleSendWithImageType() {
        assertTrue(isImageShare("android.intent.action.SEND", "image/jpeg"))
        assertFalse(isImageShare("android.intent.action.SEND_MULTIPLE", "image/*"))
        assertFalse(isImageShare("android.intent.action.SEND", "text/plain"))
        assertFalse(isImageShare("android.intent.action.SEND", null))
    }

    @Test fun checksPixelAndDimensionLimitsWithoutIntegerOverflow() {
        assertTrue(acceptableSharedImageDimensions(3024, 4032))
        assertFalse(acceptableSharedImageDimensions(10000, 10000))
        assertFalse(acceptableSharedImageDimensions(1, Int.MAX_VALUE))
        assertFalse(acceptableSharedImageDimensions(-1, 500))
        assertEquals(16L * 1024 * 1024, SHARED_IMAGE_MAX_BYTES)
    }

    @Test fun refusesChatRouteInjection() {
        assertTrue(validSharedImageDestination("493adeb0-b33d-4034-ab39-def405012f57"))
        for (id in listOf("/", "..", "abc/def", "abc?group=true", "abc%2Fdef", "")) {
            assertFalse(validSharedImageDestination(id))
        }
    }
}
