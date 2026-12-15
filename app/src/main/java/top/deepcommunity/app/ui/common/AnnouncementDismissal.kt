package top.deepcommunity.app.ui.common

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.security.MessageDigest

internal fun announcementDismissalKey(
    accountId: String?, channel: String, id: String?, createdAt: String?, title: String?, content: String
): String? {
    if (accountId.isNullOrBlank() || channel.isBlank() || (title.isNullOrBlank() && content.isBlank())) return null
    // A second announcement with the same wording is still new. Edits keep
    // the published record closed. Use text only when the legacy API has no
    // publication identity at all. Persist hashes, not any announcement text.
    val identity = when {
        !id.isNullOrBlank() -> listOf("id", id)
        !createdAt.isNullOrBlank() -> listOf("published", createdAt)
        else -> listOf("legacy-content", title.orEmpty(), content)
    }
    val hash = MessageDigest.getInstance("SHA-256")
    for (part in listOf(accountId, channel) + identity) {
        val bytes = part.encodeToByteArray()
        hash.update(bytes.size.toString().encodeToByteArray())
        hash.update(':'.code.toByte())
        hash.update(bytes)
    }
    return hash.digest().joinToString("") { "%02x".format(it) }
}

@Composable
internal fun rememberAnnouncementDismissal(key: String?): Pair<Boolean, () -> Unit> {
    val app = LocalContext.current.applicationContext
    val prefs = remember(app) { app.getSharedPreferences("announcement_dismissals", Context.MODE_PRIVATE) }
    var dismissed by remember(prefs, key) { mutableStateOf(key != null && prefs.getBoolean(key, false)) }
    return dismissed to {
        if (key != null) {
            prefs.edit().putBoolean(key, true).apply()
            dismissed = true
        }
    }
}
