package top.deepcommunity.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import top.deepcommunity.app.MainActivity
import top.deepcommunity.app.R
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.network.TokenManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class DeepWidgetProvider : AppWidgetProvider() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        const val ACTION_REFRESH_WIDGET = "top.deepcommunity.app.widget.ACTION_REFRESH"
        const val ACTION_CHECKIN_WIDGET = "top.deepcommunity.app.widget.ACTION_CHECKIN"

        // Reflow on legacy launchers without persisting any information or
        // starting another network request when a widget is resized.
        @Volatile private var lastCard = WidgetCard.Idle

        fun updateAllWidgets(context: Context) {
            try {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val thisWidget = ComponentName(context, DeepWidgetProvider::class.java)
                val allWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
                val intent = Intent(context, DeepWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, allWidgetIds)
                }
                context.sendBroadcast(intent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val pending = goAsync()
        val app = context.applicationContext
        scope.launch {
            try {
                val previous = lastCard
                val loading = if (previous.time.isNotBlank()) previous.copy(status = "同步中", time = "")
                    else WidgetCard.Loading
                publish(app, appWidgetManager, appWidgetIds, loading)
                val latest = fetchLatestPostSummary()
                lastCard = latest
                publish(app, appWidgetManager, appWidgetIds, latest)
            } catch (_: RuntimeException) {
                // Do not log the response, account data or launcher payload.
                Log.w("DeepWidget", "Launcher did not accept the widget update")
            } finally {
                pending?.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) {
        // Android 12+ hosts already have all the sizes, including both orientations.
        if (Build.VERSION.SDK_INT < 31) {
            try {
                appWidgetManager.updateAppWidget(appWidgetId, legacyViews(context, lastCard, newOptions, actions(context)))
            } catch (_: RuntimeException) {
                Log.w("DeepWidget", "Launcher did not accept the widget size")
            }
        }
    }

    private fun publish(context: Context, manager: AppWidgetManager, ids: IntArray, card: WidgetCard) {
        // Reuse the same five PendingIntents for every size and instance.
        val clicks = actions(context)
        if (Build.VERSION.SDK_INT >= 31) {
            val sizes = WidgetSize.entries.associate { size ->
                SizeF(size.width.toFloat(), size.height.toFloat()) to buildRemoteViews(context, card, size, clicks)
            }
            manager.updateAppWidget(ids, RemoteViews(sizes))
        } else {
            for (id in ids) {
                manager.updateAppWidget(id, legacyViews(context, card, manager.getAppWidgetOptions(id), clicks))
            }
        }
    }

    private fun legacyViews(
        context: Context, card: WidgetCard, options: Bundle, clicks: Map<Int, PendingIntent>
    ): RemoteViews {
        val portrait = WidgetSize.fit(
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 200),
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 112)
        )
        val landscape = WidgetSize.fit(
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 200),
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 80)
        )
        val upright = buildRemoteViews(context, card, portrait, clicks)
        return if (portrait == landscape) upright else RemoteViews(buildRemoteViews(context, card, landscape, clicks), upright)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET) {
            try {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val thisWidget = ComponentName(context, DeepWidgetProvider::class.java)
                val allWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
                onUpdate(context, appWidgetManager, allWidgetIds)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else if (intent.action == ACTION_CHECKIN_WIDGET) {
            scope.launch {
                val resultMsg = performWidgetCheckin(context)
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, resultMsg, android.widget.Toast.LENGTH_SHORT).show()
                }
                updateAllWidgets(context)
            }
        }
    }

    private fun buildRemoteViews(
        context: Context, card: WidgetCard, size: WidgetSize, clicks: Map<Int, PendingIntent>
    ): RemoteViews {
        val strip = size == WidgetSize.Strip
        val wide = size == WidgetSize.Wide || size == WidgetSize.Detail
        val detailed = size == WidgetSize.Detail
        val layout = if (strip) R.layout.widget_deep_strip else R.layout.widget_deep_community
        val views = RemoteViews(context.packageName, layout)
        views.setContentDescription(R.id.widget_card_body, card.description)
        if (!strip) {
            fun show(id: Int, visible: Boolean) =
                views.setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_status, card.status)
            views.setTextViewText(R.id.widget_post_title, card.title)
            views.setTextViewText(R.id.widget_post_detail, card.title)
            views.setTextViewText(R.id.widget_post_author, card.author)
            views.setTextViewText(R.id.widget_update_time, card.time)
            show(R.id.widget_brand, wide)
            show(R.id.widget_post_title, !detailed)
            show(R.id.widget_post_detail, detailed)
            show(R.id.widget_post_author, detailed && card.author.isNotBlank())
            show(R.id.widget_label_compose, wide)
            show(R.id.widget_label_checkin, wide)
            show(R.id.widget_label_chat, wide)
        }

        clicks.forEach { (id, intent) -> views.setOnClickPendingIntent(id, intent) }
        return views
    }

    private fun actions(context: Context): Map<Int, PendingIntent> {
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        // 一键签到打卡
        val checkinIntent = Intent(context, DeepWidgetProvider::class.java).apply {
            action = ACTION_CHECKIN_WIDGET
        }
        val checkinPendingIntent = PendingIntent.getBroadcast(context, 4, checkinIntent, flag)

        // 主体卡片点击：打开应用主页
        val mainIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val mainPendingIntent = PendingIntent.getActivity(context, 0, mainIntent, flag)

        // 快捷发帖点击：打开应用并发帖
        val composeIntent = Intent(context, MainActivity::class.java).apply {
            action = "top.deepcommunity.app.ACTION_CREATE_POST"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val composePendingIntent = PendingIntent.getActivity(context, 1, composeIntent, flag)

        // 社群按钮点击：打开主页
        val chatIntent = Intent(context, MainActivity::class.java).apply {
            action = "top.deepcommunity.app.ACTION_CHAT"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val chatPendingIntent = PendingIntent.getActivity(context, 2, chatIntent, flag)

        // 刷新按钮点击：触发更新广播
        val refreshIntent = Intent(context, DeepWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_WIDGET
        }
        val refreshPendingIntent = PendingIntent.getBroadcast(context, 3, refreshIntent, flag)

        return mapOf(
            R.id.widget_card_body to mainPendingIntent,
            R.id.widget_btn_checkin to checkinPendingIntent,
            R.id.widget_btn_compose to composePendingIntent,
            R.id.widget_btn_chat to chatPendingIntent,
            R.id.widget_btn_refresh to refreshPendingIntent
        )
    }

    private fun fetchLatestPostSummary(): WidgetCard {
        return try {
            // Deliberately unauthenticated. The widget never uses account cookies
            // for its preview. Bound the whole call to the broadcast lifetime.
            val client = OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .callTimeout(6, TimeUnit.SECONDS)
                .build()
            val url = "${Constants.BASE_URL.trimEnd('/')}/api/posts?page=1&size=1&sort_by=latest"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 401 || response.code == 403 -> WidgetCard.Restricted
                    !response.isSuccessful -> WidgetCard.Offline
                    else -> WidgetCard.parse(
                        response.body?.string().orEmpty(),
                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    )
                }
            }
        } catch (_: Exception) {
            WidgetCard.Offline
        }
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun tokenManager(): TokenManager
        fun userRepository(): top.deepcommunity.app.data.repository.UserRepository
    }

    private suspend fun performWidgetCheckin(context: Context): String {
        return try {
            val appContext = context.applicationContext
            val entryPoint = try {
                EntryPointAccessors.fromApplication(appContext, WidgetEntryPoint::class.java)
            } catch (e: Exception) {
                null
            }

            val tokenManager = entryPoint?.tokenManager() ?: TokenManager(appContext)
            val token = tokenManager.getAccessToken()

            if (token.isNullOrBlank()) {
                return "请先打开深度社区登录账号"
            }

            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

            // 优先通过注入的 UserRepository 执行打卡（自动享受 CookieJar、TokenAuthenticator 自动静默刷新）
            if (entryPoint != null) {
                var message = "✓ 今日已经完成打卡"
                entryPoint.userRepository().checkIn().collect { res ->
                    when (res) {
                        is top.deepcommunity.app.core.common.Resource.Success -> {
                            try {
                                appContext.getSharedPreferences("app_checkin_prefs", Context.MODE_PRIVATE)
                                    .edit().putString("last_checkin_date", todayStr).apply()
                            } catch (e: Exception) { e.printStackTrace() }
                            message = "⚡ 今日签到成功！经验 +5"
                        }
                        is top.deepcommunity.app.core.common.Resource.Error -> {
                            val err = res.message
                            if (err.contains("已经") || err.contains("已完成") || err.contains("已签到")) {
                                try {
                                    appContext.getSharedPreferences("app_checkin_prefs", Context.MODE_PRIVATE)
                                        .edit().putString("last_checkin_date", todayStr).apply()
                                } catch (e: Exception) { e.printStackTrace() }
                                message = "✓ 今日已经完成签到打卡"
                            } else if (res.code == 401) {
                                message = "登录已过期，请打开应用重新登录"
                            } else {
                                message = err.ifBlank { "今日已完成签到打卡" }
                            }
                        }
                        else -> {}
                    }
                }
                return message
            }

            // 兜底直接网络请求
            val client = OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .build()
            val url = "${Constants.BASE_URL.trimEnd('/')}/api/users/checkin"
            val emptyBody = okhttp3.RequestBody.create(null, ByteArray(0))
            val request = Request.Builder()
                .url(url)
                .post(emptyBody)
                .header("Authorization", "Bearer $token")
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                try {
                    appContext.getSharedPreferences("app_checkin_prefs", Context.MODE_PRIVATE)
                        .edit().putString("last_checkin_date", todayStr).apply()
                } catch (e: Exception) { e.printStackTrace() }
                "⚡ 今日签到成功！经验 +5"
            } else {
                val errorBody = response.body?.string() ?: ""
                if (errorBody.contains("已经") || errorBody.contains("今日已经") || response.code == 400) {
                    try {
                        appContext.getSharedPreferences("app_checkin_prefs", Context.MODE_PRIVATE)
                            .edit().putString("last_checkin_date", todayStr).apply()
                    } catch (e: Exception) { e.printStackTrace() }
                    "✓ 今日已经完成签到打卡"
                } else if (response.code == 401) {
                    "登录已过期，请打开应用重新登录"
                } else {
                    "今日已签到或打卡异常"
                }
            }
        } catch (e: Exception) {
            "打卡网络连接异常"
        }
    }
}
