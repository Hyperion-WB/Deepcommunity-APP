package top.deepcommunity.app.launcher

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.icu.util.Calendar
import android.icu.util.ChineseCalendar
import android.icu.util.TimeZone
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.Executors

internal object DesktopIcons {
    private const val JOB_ID = 0x0DC10226
    private const val SIX_HOURS = 6 * 60 * 60 * 1000L
    internal val worker = Executors.newSingleThreadExecutor()
    private val _current = MutableStateFlow<DesktopIcon?>(null)
    val current = _current.asStateFlow()
    private fun preferences(context: Context) = context.getSharedPreferences("desktop_icon", Context.MODE_PRIVATE)

    fun choice(context: Context): DesktopIconChoice = preferences(context).let {
        DesktopIconChoice(
            DesktopIcon.parse(it.getString("manual", null)),
            it.getString("rotation_since", null)?.let { value -> runCatching { LocalDate.parse(value) }.getOrNull() },
            it.getBoolean("holidays", false),
        )
    }

    private fun lunar(today: LocalDate): LunarIconDate {
        val calendar = ChineseCalendar().apply {
            timeZone = TimeZone.getTimeZone("UTC")
            timeInMillis = today.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        }
        return LunarIconDate(
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
            calendar.get(Calendar.IS_LEAP_MONTH) != 0,
        )
    }

    fun effective(choice: DesktopIconChoice): DesktopIcon {
        val today = LocalDate.now()
        return choice.effective(today, if (choice.holidays) lunar(today) else null)
    }

    private fun component(context: Context, icon: DesktopIcon): ComponentName =
        ComponentName(context.packageName, "${context.packageName}.${icon.alias}")

    internal fun actual(context: Context): DesktopIcon? =
        runCatching { DesktopIcon.entries.firstOrNull { isEnabled(context, it) } }.getOrNull()

    private fun isEnabled(context: Context, icon: DesktopIcon): Boolean =
        when (context.packageManager.getComponentEnabledSetting(component(context, icon))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == DesktopIcon.CLASSIC
            else -> false
        }

    // Always keep a launchable target. API 33+ publishes all launcher changes atomically.
    private fun activate(context: Context, selected: DesktopIcon) {
        val enabled = DesktopIcon.entries.filterTo(linkedSetOf()) { isEnabled(context, it) }
        val changes = launcherChanges(selected, enabled)
        if (changes.isEmpty()) return

        val pm = context.packageManager
        fun state(change: DesktopAliasChange) =
            if (change.enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED

        if (Build.VERSION.SDK_INT >= 33) {
            pm.setComponentEnabledSettings(changes.map { change ->
                PackageManager.ComponentEnabledSetting(
                    component(context, change.icon), state(change), PackageManager.DONT_KILL_APP,
                )
            })
        } else {
            changes.forEach { change ->
                pm.setComponentEnabledSetting(
                    component(context, change.icon), state(change), PackageManager.DONT_KILL_APP,
                )
            }
        }
    }

    @Synchronized
    fun set(context: Context, next: DesktopIconChoice): Boolean {
        val prior = choice(context)
        return runCatching {
            activate(context, effective(next))
            check(preferences(context).edit()
                .putString("manual", next.manual.name)
                .putString("rotation_since", next.rotationSince?.toString())
                .putBoolean("holidays", next.holidays)
                .commit())
        }.onFailure {
            runCatching { activate(context, effective(prior)) }
        }.isSuccess.also { saved ->
            _current.value = actual(context)
            if (saved) runCatching { syncSchedule(context, next) }
        }
    }

    private fun syncSchedule(context: Context, choice: DesktopIconChoice) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        if (!choice.holidays && choice.rotationSince == null) {
            scheduler.cancel(JOB_ID)
            return
        }
        if (scheduler.getPendingJob(JOB_ID) == null) {
            scheduler.schedule(JobInfo.Builder(JOB_ID, ComponentName(context, DesktopIconDateJob::class.java))
                .setPeriodic(SIX_HOURS)
                .setPersisted(true)
                .build())
        }
    }

    @Synchronized
    fun refresh(context: Context) {
        runCatching {
            val choice = choice(context)
            activate(context, effective(choice))
            syncSchedule(context, choice)
        }
        _current.value = actual(context)
    }

    fun refreshAsync(context: Context) {
        val app = context.applicationContext
        worker.execute { refresh(app) }
    }


}

class DesktopIconDateJob : JobService() {
    private var active: JobParameters? = null

    override fun onStartJob(params: JobParameters): Boolean {
        active = params
        DesktopIcons.worker.execute {
            DesktopIcons.refresh(applicationContext)
            mainExecutorCompat {
                if (active === params) {
                    active = null
                    jobFinished(params, false)
                }
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        // Android can deliver the stop callback with a separately unparcelled object.
        if (active?.jobId == params.jobId) active = null
        return false
    }

    private fun mainExecutorCompat(action: () -> Unit) {
        android.os.Handler(mainLooper).post { action() }
    }
}
