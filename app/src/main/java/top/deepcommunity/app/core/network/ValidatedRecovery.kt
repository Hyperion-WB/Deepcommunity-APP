package top.deepcommunity.app.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/** One bounded, cancellable wake for a pending operation, not a polling service or a write retry. */
internal suspend fun awaitValidatedNetwork(context: Context): Boolean =
    withTimeoutOrNull(5 * 60_000L) {
        val manager = context.getSystemService(ConnectivityManager::class.java)
            ?: return@withTimeoutOrNull false
        suspendCancellableCoroutine { cont ->
            val finished = AtomicBoolean(false)
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
                        finished.compareAndSet(false, true)) {
                        runCatching { manager.unregisterNetworkCallback(this) }
                        cont.resume(true)
                    }
                }
            }
            try {
                manager.registerDefaultNetworkCallback(callback)
                cont.invokeOnCancellation {
                    if (finished.compareAndSet(false, true)) runCatching { manager.unregisterNetworkCallback(callback) }
                }
            } catch (_: RuntimeException) {
                if (finished.compareAndSet(false, true)) cont.resume(false)
            }
        }
    } ?: false
