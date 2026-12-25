package top.deepcommunity.app.core.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

internal data class LiveUpdateDiagnostic(
    val versionSupported: Boolean, val notificationsAllowed: Boolean,
    val promotionAllowed: Boolean, val taskActive: Boolean, val actuallyPromoted: Boolean
)

/** Device-only setting, default off. Android and OEM settings remain sovereign. */
internal object LiveUpdateSettings {
    private const val FILE = "dc_live_updates"
    private const val KEY = "enabled"

    fun enabled(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, enabled).apply()
        if (!enabled) ArtistLiveNotifications.clear(context)
    }

    fun notificationsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.getNotificationChannel(ArtistLiveNotifications.CHANNEL)?.importance
            ?.let { it != NotificationManager.IMPORTANCE_NONE } == true
    }

    fun canPromote(context: Context): Boolean = Build.VERSION.SDK_INT >= 36 &&
        notificationsAllowed(context) &&
        runCatching { context.getSystemService(NotificationManager::class.java)?.canPostPromotedNotifications() == true }
            .getOrDefault(false)

    fun diagnostics(context: Context): LiveUpdateDiagnostic {
        val card = runCatching { context.getSystemService(NotificationManager::class.java)?.activeNotifications
            ?.firstOrNull { it.id == ArtistLiveNotifications.CARD_ID }?.notification }.getOrNull()
        return LiveUpdateDiagnostic(Build.VERSION.SDK_INT >= 36, notificationsAllowed(context),
            canPromote(context), card != null,
            Build.VERSION.SDK_INT >= 36 && card != null &&
                (card.flags and Notification.FLAG_PROMOTED_ONGOING) != 0)
    }

    fun openSystemSettings(context: Context): Boolean {
        fun open(action: String): Boolean = runCatching {
            context.startActivity(Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (Build.VERSION.SDK_INT >= 36 && open(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)) return true
        return open(Settings.ACTION_APP_NOTIFICATION_SETTINGS).also { opened ->
            if (!opened) Toast.makeText(context, "系统未提供通知设置入口，请在系统设置中查找深度社区", Toast.LENGTH_SHORT).show()
        }
    }

    fun onResume(context: Context) {
        ArtistLiveNotifications.availabilityChanged(context)
    }
}
