package top.deepcommunity.app.core.network

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import top.deepcommunity.app.core.common.Constants
import javax.inject.Inject
import javax.inject.Singleton

// Single owner for the native credentials. A key-store failure permits a foreground
// session in RAM, never a second plaintext preferences file. No credentials in logs.
@Singleton
class DeviceSessionStore @Inject constructor(@ApplicationContext context: Context) {
    private val app = context.applicationContext
    private val values = mutableMapOf<String, String>()
    private var disk: SharedPreferences? = null

    init {
        val legacy = app.getSharedPreferences(Constants.PREFS_SECURE_AUTH, Context.MODE_PRIVATE)
        try {
            val secure = encrypted(DEVICE_PREFS)
            if (secure.getBoolean(INITIALIZED, false)) {
                // Publish a complete snapshot, never a partially decrypted identity.
                val current = listOf(Constants.KEY_ACCESS_TOKEN, Constants.KEY_CURRENT_USER_JSON, COOKIES, ARTWORK_SCOPE)
                    .mapNotNull { key -> secure.getString(key, null)?.let { key to it } }.toMap()
                values.putAll(current)
            } else {
                values.putAll(readLegacyDeviceSession(legacy))
                val editor = secure.edit().putBoolean(INITIALIZED, true)
                values.forEach { (key, value) -> editor.putString(key, value) }
                // A failed durable transfer keeps the old encrypted identity available
                // for the next launch. It does not enable ordinary preferences as a fallback.
                check(editor.commit())
            }
            disk = secure
        } catch (_: Exception) {
            if (values.isEmpty()) values.putAll(readLegacyDeviceSession(legacy))
        } finally {
            app.deleteSharedPreferences("deep_auth_fallback_prefs")
            app.deleteSharedPreferences(Constants.COOKIE_PREFS_NAME)
            if (disk != null) app.deleteSharedPreferences(Constants.PREFS_SECURE_AUTH)
            else {
                // Some v1 devices wrote plaintext to the encrypted store's *file name*
                // on key failure. Remove those two raw keys, not its encrypted keysets.
                legacy.edit().remove(Constants.KEY_ACCESS_TOKEN).remove(Constants.KEY_CURRENT_USER_JSON).apply()
            }
        }
    }

    private fun readLegacyDeviceSession(legacy: SharedPreferences): Map<String, String> {
        // A restored plaintext mirror/cookie alone is not proof of this install's identity.
        return runCatching {
            if (legacy.all.isEmpty()) return@runCatching emptyMap<String, String>()
            val old = encrypted(Constants.PREFS_SECURE_AUTH)
            val token = old.getString(Constants.KEY_ACCESS_TOKEN, null)
                ?.takeIf { it.isNotBlank() } ?: return@runCatching emptyMap<String, String>()
            buildMap {
                put(Constants.KEY_ACCESS_TOKEN, token)
                old.getString(Constants.KEY_CURRENT_USER_JSON, null)?.let { put(Constants.KEY_CURRENT_USER_JSON, it) }
                val host = Constants.BASE_URL.toHttpUrl().host
                app.getSharedPreferences(Constants.COOKIE_PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(host, null)?.let { put(COOKIES, it) }
            }
        }.getOrDefault(emptyMap())
    }

    @Synchronized fun read(key: String): String? = values[key]

    @Synchronized fun set(vararg updates: Pair<String, String?>) {
        for ((key, value) in updates) if (value == null) values.remove(key) else values[key] = value
        val secure = disk ?: return
        try {
            val edit = secure.edit()
            for ((key, value) in updates) if (value == null) edit.remove(key) else edit.putString(key, value)
            edit.apply()
        } catch (_: Exception) {
            disk = null
            app.deleteSharedPreferences(DEVICE_PREFS)
        }
    }

    @Synchronized fun forgetPreviousWhenMemoryOnly() {
        // Invoked only for an explicit new login/logout, not a profile, cookie,
        // or token refresh. Unreadable old credentials must not revive afterwards.
        if (disk == null) {
            app.deleteSharedPreferences(DEVICE_PREFS)
            app.deleteSharedPreferences(Constants.PREFS_SECURE_AUTH)
        }
    }

    private fun encrypted(name: String): SharedPreferences = EncryptedSharedPreferences.create(
        app, name, MasterKey.Builder(app).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    companion object {
        internal const val DEVICE_PREFS = "deep_device_session_v2"
        internal const val ARTWORK_SCOPE = "artwork_scope_v1"
        internal const val COOKIES = "community_origin_cookies"
        private const val INITIALIZED = "initialized"
    }
}
