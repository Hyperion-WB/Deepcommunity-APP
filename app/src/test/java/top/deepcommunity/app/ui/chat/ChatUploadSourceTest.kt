package top.deepcommunity.app.ui.chat

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ChatUploadSourceTest {
    @Test fun streamsBytesWithoutClosingTheHttpSink() {
        val data = ByteArray(32000) { it.toByte() }
        val sink = Buffer()
        var closed = false
        copyChatUploadSource(sink) { object : ByteArrayInputStream(data) {
            override fun close() { closed = true; super.close() }
        } }
        assertTrue(closed)
        assertArrayEquals(data, sink.readByteArray())
    }

    @Test fun revokedReadPermissionAtOpenIsAnIoFailureInsteadOfAnUncaughtDispatcherException() {
        val original = SecurityException("grant expired")
        try { copyChatUploadSource(Buffer()) { throw original }; fail("Expected an I/O failure") }
        catch (e: IOException) { assertSame(original, e.cause) }
    }

    @Test fun providerDisappearingDuringReadStillClosesStream() {
        val failure = IllegalStateException("provider closed")
        var closed = false
        try {
            copyChatUploadSource(Buffer()) { object : InputStream() {
                override fun read(): Int = throw failure
                override fun close() { closed = true }
            } }
            fail("Expected an I/O failure")
        } catch (e: IOException) { assertSame(failure, e.cause) }
        assertTrue(closed)
    }

    @Test fun transportIoFailureIsNotRetriedOrReclassified() {
        val timeout = IOException("read timed out")
        var opens = 0
        try { copyChatUploadSource(Buffer()) { opens++; throw timeout }; fail("Expected timeout") }
        catch (e: IOException) { assertSame(timeout, e) }
        org.junit.Assert.assertEquals(1, opens)
    }
}
