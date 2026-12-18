package top.deepcommunity.app.core.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import top.deepcommunity.app.MainActivity
import top.deepcommunity.app.R
import top.deepcommunity.app.launcher.DesktopIcons
import top.deepcommunity.app.launcher.notificationResource
import top.deepcommunity.app.launcher.previewResource

/**
 * 社区原生通知管理工具
 * 适配 Android 8.0+ 渠道管理与 Android 13+ 运行时通知权限
 */
object DeepNotificationHelper {

    const val CHANNEL_ID = "deep_community_notifications"
    const val CHANNEL_NAME = "社区动态与聊天提醒"
    const val EXTRA_TARGET_ID = "extra_target_id"
    const val ACTION_INBOX = "top.deepcommunity.app.ACTION_OPEN_INBOX"
    const val REQUEST_INBOX = "open_inbox_once"
    const val ACTION_GROUP_CHATS = "top.deepcommunity.app.ACTION_GROUP_CHATS"
    const val REQUEST_GROUP_CHATS = "open_group_chats_once"
    private const val SUMMARY_ID = 0x444349
    private const val GROUP_CHATS_ID = 0x444347

    private data class NotificationArtwork(val resource: Int, val bitmap: Bitmap)

    @Volatile private var lastArtwork: NotificationArtwork? = null

    private fun NotificationCompat.Builder.applyDesktopIcon(context: Context): NotificationCompat.Builder {
        // Use the enabled launcher alias, even when Android has not run the next
        // scheduled holiday rotation yet. Fall back to persisted preferences.
        val icon = runCatching {
            DesktopIcons.current.value ?: DesktopIcons.actual(context)
                ?: DesktopIcons.effective(DesktopIcons.choice(context))
        }.getOrNull()
        setSmallIcon(icon?.notificationResource() ?: R.drawable.ic_stat_inbox)
        val resource = icon?.previewResource() ?: return this
        val bitmap = lastArtwork?.takeIf { it.resource == resource }?.bitmap ?: runCatching {
            BitmapFactory.decodeResource(context.resources, resource, BitmapFactory.Options().apply {
                inSampleSize = 2
            })
        }.getOrNull()?.also { lastArtwork = NotificationArtwork(resource, it) }
        if (bitmap != null) setLargeIcon(bitmap)
        return this
    }

    /**
     * 在 App 启动时注册原生通知渠道
     */
    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = "接收点赞、回复、@我以及私聊群聊实时消息"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 150, 100, 150)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.createNotificationChannel(channel)
        }
    }

    fun clearInbox(context: Context) {
        NotificationManagerCompat.from(context).cancel(SUMMARY_ID)
    }

    fun clearGroupChats(context: Context) {
        NotificationManagerCompat.from(context).cancel(GROUP_CHATS_ID)
    }

    internal fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val importance = context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(CHANNEL_ID)?.importance ?: return false
        return importance != NotificationManager.IMPORTANCE_NONE
    }

    internal fun syncGroupChats(context: Context, count: Int, action: InboxAction) {
        if (action == InboxAction.NONE) return
        if (count <= 0 || action == InboxAction.CANCEL) {
            clearGroupChats(context)
            return
        }
        if (!canNotify(context)) return
        val silent = action == InboxAction.SYNC_ACTIVE
        try {
            if (silent && context.getSystemService(NotificationManager::class.java)
                    ?.activeNotifications?.none { it.id == GROUP_CHATS_ID } != false) return
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                this.action = ACTION_GROUP_CHATS
            }
            val pending = PendingIntent.getActivity(context, GROUP_CHATS_ID, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            // Don't include a group name, sender, snippet, or internal ID on
            // the lock screen or in data visible to notification listeners.
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .applyDesktopIcon(context)
                .setContentTitle("深度社区")
                .setContentText("有 " + unreadLabel(count) + " 条未读群聊消息，点按查看")
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setOnlyAlertOnce(true)
                .setNumber(count)
                .setAutoCancel(true)
                .setContentIntent(pending)
            if (silent) builder.setSilent(true)
            NotificationManagerCompat.from(context).notify(GROUP_CHATS_ID, builder.build())
        } catch (_: SecurityException) {
            // The grant may have changed since canNotify().
        }
    }

    /** One privacy-safe summary for the existing channel. Count reductions
     * may update a live card but must not resurrect a dismissed one. */
    internal fun syncInbox(context: Context, count: Int, action: InboxAction) {
        if (action == InboxAction.NONE) return
        if (count <= 0 || action == InboxAction.CANCEL) {
            clearInbox(context)
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED) return
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        try {
            val silent = action == InboxAction.SYNC_ACTIVE
            if (silent && context.getSystemService(NotificationManager::class.java)
                    ?.activeNotifications?.none { it.id == SUMMARY_ID } != false) return

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                this.action = ACTION_INBOX
            }
            val pending = PendingIntent.getActivity(context, SUMMARY_ID, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val card = NotificationCompat.Builder(context, CHANNEL_ID)
                .applyDesktopIcon(context)
                .setContentTitle("深度社区")
                .setContentText("有 ${unreadLabel(count)} 条未读提醒，点按查看")
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setNumber(count)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .setContentIntent(pending)
            if (silent) card.setSilent(true)
            manager.notify(SUMMARY_ID, card.build())
        } catch (_: SecurityException) {
            // The grant can change between the permission check and notify().
        }
    }
}
