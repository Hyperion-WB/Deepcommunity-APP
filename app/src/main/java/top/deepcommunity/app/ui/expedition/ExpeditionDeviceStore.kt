package top.deepcommunity.app.ui.expedition

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
internal data class ExpeditionPending(val key: String, val actionId: String)

@Singleton
class ExpeditionDeviceStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("dc_expedition_device", Context.MODE_PRIVATE)
    private fun key(owner: String, type: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(owner.encodeToByteArray())
            .joinToString("") { "%02x".format(it) }
        return "$hash/$type"
    }
    internal fun deck(owner: String): List<String>? = prefs.getString(key(owner, "deck"), null)
        ?.let { runCatching { Json.decodeFromString<List<String>>(it) }.getOrNull() }
    internal fun writeDeck(owner: String, deck: List<String>) {
        prefs.edit().putString(key(owner, "deck"), Json.encodeToString(deck)).apply()
    }
    internal fun pending(owner: String, family: String): ExpeditionPending? =
        prefs.getString(key(owner, family), null)?.let { Json.decodeFromString<ExpeditionPending>(it) }

    /** Commit before a request may debit the server. A malformed ledger fails closed. */
    @Synchronized internal fun reserve(owner: String, family: String, kind: String): ExpeditionPending? {
        val previous = pending(owner, family)
        if (previous != null) return previous.takeIf { it.key == kind }
        val next = ExpeditionPending(kind, UUID.randomUUID().toString())
        check(prefs.edit().putString(key(owner, family), Json.encodeToString(next)).commit())
        return next
    }

    @Synchronized internal fun release(owner: String, family: String, claim: ExpeditionPending) {
        if (pending(owner, family) == claim) check(prefs.edit().remove(key(owner, family)).commit())
    }
}
