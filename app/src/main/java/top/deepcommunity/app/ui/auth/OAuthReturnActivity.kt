package top.deepcommunity.app.ui.auth

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import top.deepcommunity.app.MainActivity

internal object OAuthReturns {
    // Small process-memory only queue: rotation cannot lose an in-flight return,
    // but a restarted process still has no matching pending proof.
    private val incoming = Channel<OAuthBrowserReturn>(2, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events = incoming.receiveAsFlow()
    fun offer(callback: OAuthBrowserReturn) { incoming.trySend(callback) }
}

/** Only a one-time ticket returns from the browser; the App verifier is never in an Intent. */
class OAuthReturnActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (savedInstanceState != null || intent?.action != Intent.ACTION_VIEW) return
            val parsed = intent?.dataString?.let(::parseOAuthBrowserReturn) ?: return
            OAuthReturns.offer(parsed)
            startActivity(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        } finally {
            finish()
        }
    }
}
