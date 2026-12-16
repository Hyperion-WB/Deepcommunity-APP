package top.deepcommunity.app.ui.navigation

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Device-local switch. It affects the app's destination preview only, not
 * Android system gestures, keyboards, or screen-specific Back handling. */
internal object BackMotionPreference {
    private const val FILE = "deep_navigation_prefs"
    private const val KEY = "predictive_back"

    private val state = MutableStateFlow(PREDICTIVE_BACK_DEFAULT)
    private val value = state.asStateFlow()
    private var loaded = false

    @Synchronized
    fun observe(context: Context): StateFlow<Boolean> {
        if (!loaded) {
            state.value = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .getBoolean(KEY, PREDICTIVE_BACK_DEFAULT)
            loaded = true
        }
        return value
    }

    @Synchronized
    fun set(context: Context, enabled: Boolean) {
        observe(context)
        if (state.value == enabled) return
        state.value = enabled
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY, enabled).apply()
    }
}
