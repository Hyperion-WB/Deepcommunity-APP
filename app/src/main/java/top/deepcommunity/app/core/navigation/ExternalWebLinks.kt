package top.deepcommunity.app.core.navigation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog

internal typealias ExternalLinkRequest = (String, Boolean) -> Unit
internal val LocalExternalLinks = staticCompositionLocalOf<ExternalLinkRequest> { { _, _ -> } }
private const val PREFS = "dc_external_link_policy"
private const val SAVED_ORIGINS = "https_site_fingerprints"

internal fun clearRememberedExternalOrigins(context: Context) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(SAVED_ORIGINS).apply()
}

@Composable
internal fun ExternalWebLinks(sessionGeneration: Long, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val pending = remember(sessionGeneration) { mutableStateListOf<ExternalWebLink>() }
    val request = remember(context, prefs, pending) {
        fun enqueue(raw: String, allowBare: Boolean) {
            val link = externalWebLink(raw, allowBare)
            if (link == null) {
                Toast.makeText(context, "只支持打开有效的网页链接", Toast.LENGTH_SHORT).show()
                return
            }
            // An active confirmation cannot be bypassed by another queued click.
            if (pending.isEmpty() && link.https && externalOriginFingerprint(link.origin) in
                prefs.getStringSet(SAVED_ORIGINS, emptySet()).orEmpty()) {
                openExternalBrowser(context, link)
                return
            }
            if (pending.size < 6 && pending.none { it.destination == link.destination }) pending += link
        }
        ::enqueue
    }
    CompositionLocalProvider(LocalExternalLinks provides request, content = content)
    val active = pending.firstOrNull() ?: return
    key(active) {
        var rememberSite by remember { mutableStateOf(false) }
        fun close() { if (pending.firstOrNull() === active) pending.removeAt(0) }
        GlassAlertDialog(
            onDismissRequest = ::close,
            title = { Text("在浏览器打开此网页？") },
            text = {
                Column {
                    Text(active.origin, style = MaterialTheme.typography.titleMedium)
                    Text(if (active.https) "你将离开深度社区。请确认这是你想访问的网站。"
                        else "此链接未加密。不要在该网页输入密码或其他敏感信息。")
                    if (active.https) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .toggleable(rememberSite, role = Role.Checkbox, onValueChange = { rememberSite = it }),
                            verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = rememberSite, onCheckedChange = null)
                            Text("下次打开此站点不再提醒")
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = ::close) { Text("取消") } },
            confirmButton = {
                TextButton(onClick = {
                    if (pending.firstOrNull() === active) {
                        val launched = openExternalBrowser(context, active)
                        if (shouldRememberExternalSite(active, rememberSite, launched)) {
                            val existing = prefs.getStringSet(SAVED_ORIGINS, emptySet()).orEmpty()
                            val next = (existing.sorted().take(63) + externalOriginFingerprint(active.origin)).toSet()
                            prefs.edit().putStringSet(SAVED_ORIGINS, next).apply()
                        }
                        close()
                    }
                }) { Text("继续打开") }
            },
        )
    }
}

private fun externalOriginFingerprint(origin: String): String =
    android.util.Base64.encodeToString(
        java.security.MessageDigest.getInstance("SHA-256").digest(origin.toByteArray(Charsets.UTF_8)),
        android.util.Base64.NO_WRAP
    )

private fun openExternalBrowser(context: Context, link: ExternalWebLink): Boolean {
    val browser = Intent(Intent.ACTION_VIEW, Uri.parse(link.destination))
    browser.addCategory(Intent.CATEGORY_BROWSABLE)
    val selector = Intent(Intent.ACTION_MAIN)
    selector.addCategory(Intent.CATEGORY_APP_BROWSER)
    browser.setSelector(selector)
    return try {
        context.startActivity(browser)
        true
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "没有可用的浏览器", Toast.LENGTH_SHORT).show()
        false
    } catch (_: SecurityException) {
        Toast.makeText(context, "系统未允许打开浏览器", Toast.LENGTH_SHORT).show()
        false
    }
}
