package top.deepcommunity.app.core.network

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.common.Constants
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DeviceSessionStoreTest {
    // All preference files are per-test. Never use the actual user's account, nor send a request.
    private fun fixture(run: (Context) -> Unit) {
        val prefix = "session_test_" + UUID.randomUUID() + "_"
        val app = object : ContextWrapper(InstrumentationRegistry.getInstrumentation().targetContext) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
                baseContext.getSharedPreferences(prefix + name, mode)
            override fun deleteSharedPreferences(name: String?): Boolean =
                baseContext.deleteSharedPreferences(prefix + name)
        }
        try { run(app) } finally {
            listOf(Constants.PREFS_SECURE_AUTH, "deep_auth_fallback_prefs", Constants.COOKIE_PREFS_NAME,
                DeviceSessionStore.DEVICE_PREFS).forEach { app.deleteSharedPreferences(it) }
        }
    }

    @Test fun previousDeviceBoundLoginMigratesAndCookieSurvivesColdOpen() = fixture { context ->
        val old = EncryptedSharedPreferences.create(context, Constants.PREFS_SECURE_AUTH,
            MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
        assertTrue(old.edit().putString(Constants.KEY_ACCESS_TOKEN, "fixture-access")
            .putString(Constants.KEY_CURRENT_USER_JSON, "fixture-user").commit())
        val url = (Constants.BASE_URL + "api/auth/refresh").toHttpUrl()
        context.getSharedPreferences("deep_auth_fallback_prefs", 0).edit()
            .putString(Constants.KEY_ACCESS_TOKEN, "fixture-access").commit()
        context.getSharedPreferences(Constants.COOKIE_PREFS_NAME, 0).edit()
            .putString(url.host, "refresh_token=fixture-refresh;4102444800000;" + url.host + ";/api/auth;true;true").commit()
        val vault = DeviceSessionStore(context)
        val session = TokenManager(context, vault)
        assertEquals("fixture-access", session.getAccessToken())
        assertEquals("fixture-user", session.getCurrentUserJson())
        assertTrue(context.getSharedPreferences("deep_auth_fallback_prefs", 0).all.isEmpty())
        assertTrue(context.getSharedPreferences(Constants.COOKIE_PREFS_NAME, 0).all.isEmpty())
        val jar = PersistentCookieJar(vault)
        assertEquals("fixture-refresh", jar.loadForRequest(url).single().value)
        jar.saveFromResponse(url, listOf(Cookie.Builder().name("refresh_token").value("fixture-rotate")
            .hostOnlyDomain(url.host).path("/api/auth").secure().httpOnly().expiresAt(4102444800000L).build()))
        val again = DeviceSessionStore(context)
        assertEquals("fixture-rotate", PersistentCookieJar(again).loadForRequest(url).single().value)
        val raw = context.getSharedPreferences(DeviceSessionStore.DEVICE_PREFS, 0).all.values.joinToString()
        assertFalse(raw.contains("fixture-"))
    }

    @Test fun plaintextOnlyLegacyRestoreRequiresFreshLogin() = fixture { context ->
        context.getSharedPreferences("deep_auth_fallback_prefs", 0).edit()
            .putString(Constants.KEY_ACCESS_TOKEN, "restored-fixture").commit()
        val store = DeviceSessionStore(context)
        assertNull(TokenManager(context, store).getAccessToken())
        assertNull(store.read(DeviceSessionStore.COOKIES))
        assertTrue(context.getSharedPreferences("deep_auth_fallback_prefs", 0).all.isEmpty())
        val manager = TokenManager(context, store)
        manager.saveAccessToken("fresh-fixture")
        assertEquals("fresh-fixture", TokenManager(context, DeviceSessionStore(context)).getAccessToken())
    }

    @Test fun artworkNamespaceSurvivesRefreshAndRestartButNotAccountReplacement() = fixture { context ->
        val first = TokenManager(context, DeviceSessionStore(context))
        first.saveAccessToken("fixture-a")
        val a = first.artworkSession()!!
        first.setRefreshedToken("fixture-a-refreshed")
        assertEquals(a, first.artworkSession())
        val restarted = TokenManager(context, DeviceSessionStore(context))
        assertEquals(a.scope, restarted.artworkSession()!!.scope)
        restarted.saveAccessToken("fixture-b")
        val b = restarted.artworkSession()!!
        assertNotEquals(a.scope, b.scope)
        restarted.clearAll()
        assertNull(restarted.artworkSession())
        restarted.saveAccessToken("fixture-b")
        assertNotEquals(b.scope, restarted.artworkSession()!!.scope)
    }
}
