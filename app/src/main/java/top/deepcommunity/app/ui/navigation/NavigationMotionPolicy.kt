package top.deepcommunity.app.ui.navigation

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

/** Navigation is essential feedback, unlike decorative theme effects.
 * Power saver can reduce decoration, but must not silently hard-cut pages.
 * Honor the actual Android animation-scale / remove-animation user setting.
 * Observe it once at the graph root, not in every visible sidebar row. */
internal val LocalNavigationMotion = staticCompositionLocalOf { true }

@Composable
internal fun rememberNavigationMotionPolicy(): Boolean {
    val resolver = LocalContext.current.applicationContext.contentResolver
    val view = LocalView.current
    fun read(): Boolean = !view.isInEditMode && runCatching {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }.getOrDefault(true)
    var allowed by remember(resolver, view) { mutableStateOf(read()) }
    DisposableEffect(resolver, view) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { allowed = read() }
        }
        val registered = runCatching {
            resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        }.isSuccess
        allowed = read()
        onDispose { if (registered) resolver.unregisterContentObserver(observer) }
    }
    return allowed
}
