package top.deepcommunity.app.ui.farm

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class PawnNativeProviderTest {
    @Test fun linkageErrorBecomesRecoverable() {
        val missing = NoClassDefFoundError("fixture provider")
        val recovered = assertThrows(PawnEngineUnavailable::class.java) {
            pawnProviderCall { throw missing }
        }
        assertSame(missing, recovered.cause)
    }

    @Test fun providerRejectionBecomesRecoverable() {
        val denied = SecurityException("fixture provider")
        val recovered = assertThrows(PawnEngineUnavailable::class.java) {
            pawnProviderCall { throw denied }
        }
        assertSame(denied, recovered.cause)
    }

    @Test fun cancellationAndFatalVmErrorsPropagate() {
        val canceled = CancellationException("navigation canceled")
        assertSame(canceled, assertThrows(CancellationException::class.java) {
            pawnProviderCall { throw canceled }
        })
        val oom = OutOfMemoryError("fixture")
        assertSame(oom, assertThrows(OutOfMemoryError::class.java) {
            pawnProviderCall { throw oom }
        })
        assertEquals(42, pawnProviderCall { 42 })
    }
}
