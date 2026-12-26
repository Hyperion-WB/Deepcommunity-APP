package top.deepcommunity.app.ui.profile

import java.io.ByteArrayInputStream
import java.io.InputStream
import org.junit.Assert.*
import org.junit.Test

class ProfileAvatarInputTest {
    @Test fun readsExactLimitAndAlwaysClosesStream() {
        var closed = false
        val input = object : ByteArrayInputStream(byteArrayOf(1,2,3,4)) {
            override fun close() { closed = true; super.close() }
        }
        assertArrayEquals(byteArrayOf(1,2,3,4), readProfileAvatar(input, 4))
        assertTrue(closed)
    }

    @Test fun oversizedUnknownLengthProviderStopsAndClosesInsteadOfAllocating() {
        var closed = false
        var bytesRead = 0
        val input = object : InputStream() {
            override fun read() = 1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                bytesRead += len; b.fill(1, off, off + len); return len
            }
            override fun close() { closed = true }
        }
        try { readProfileAvatar(input, 48*1024); fail("Oversized stream accepted") }
        catch (_: IllegalArgumentException) { }
        assertTrue(closed)
        assertTrue(bytesRead <= 64*1024)
    }

    @Test fun emptyOrBrokenStreamIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { readProfileAvatar(ByteArrayInputStream(byteArrayOf()), 4) }
        val broken = object : InputStream() {
            override fun read() = 1
            override fun read(b: ByteArray, off: Int, len: Int) = 0
        }
        assertThrows(IllegalArgumentException::class.java) { readProfileAvatar(broken, 4) }
    }
}