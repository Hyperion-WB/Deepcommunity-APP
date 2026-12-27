package top.deepcommunity.app.ui.main

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import top.deepcommunity.app.core.designsystem.component.GlyphIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.data.api.PerformanceStatusApi

/** App-wide foreground observer: a lightweight overlay, never a blocking dialog or action gate. */
@Composable
internal fun PerformanceGuardNoticeHost(
    api: PerformanceStatusApi,
    lifecycle: Lifecycle,
    modifier: Modifier = Modifier,
) {
    val tracker = remember(api) { PerformanceNoticeTracker() }
    var notice by remember(api) { mutableStateOf<PerformanceSnapshot?>(null) }
    var displayedLevel by remember(api) { mutableStateOf(PerformanceLevel.GUARDED) }
    LaunchedEffect(api, lifecycle) {
        var nextPollAt = SystemClock.elapsedRealtime()
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var autoHide: Job? = null
            try {
                while (isActive) {
                    delay(maxOf(200L, nextPollAt - SystemClock.elapsedRealtime()))
                    // A rapid background/foreground switch must not repeatedly hit the endpoint.
                    nextPollAt = SystemClock.elapsedRealtime() + 30_000L
                    val verified = try {
                        val response = api.status()
                        if (response.isSuccessful) response.body()?.let {
                            verifiedPerformanceSnapshot(it.level, it.revision, it.changedAt, it.fresh)
                        } else null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    when (tracker.observe(verified)) {
                        PerformanceNoticeDecision.SHOW -> {
                            autoHide?.cancel()
                            notice = tracker.current
                            displayedLevel = tracker.current?.level ?: PerformanceLevel.GUARDED
                            val shown = notice?.revision
                            autoHide = launch {
                                delay(5_200L)
                                if (notice?.revision == shown) notice = null
                            }
                        }
                        PerformanceNoticeDecision.HIDE -> {
                            autoHide?.cancel()
                            notice = null
                        }
                        PerformanceNoticeDecision.KEEP -> Unit
                    }
                    // No server pressure amplification: one bounded request, jittered cadence,
                    // slower polling after an unavailable or malformed response.
                    nextPollAt = SystemClock.elapsedRealtime() +
                        tracker.nextPollDelayMillis(verified != null) + Random.nextLong(0L, 5_001L)
                }
            } finally {
                autoHide?.cancel()
                notice = null
            }
        }
    }

    val allowMotion = rememberThemeMotionAllowed()
    // Keep the last displayed level stable while the exit fade runs.
    AnimatedVisibility(
        visible = notice != null,
        modifier = modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 4.dp),
        enter = if (allowMotion) fadeIn() else androidx.compose.animation.EnterTransition.None,
        exit = if (allowMotion) fadeOut() else androidx.compose.animation.ExitTransition.None,
    ) {
        val colors = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
            shape = RoundedCornerShape(14.dp),
            color = colors.surface,
            contentColor = colors.onSurface,
            border = BorderStroke(0.8.dp, colors.outline.copy(alpha = 0.32f)),
            shadowElevation = 3.dp,
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Info, null, tint = colors.primary, modifier = Modifier.size(19.dp))
                Column(Modifier.weight(1f).padding(vertical = 7.dp)) {
                    Text(
                        if (displayedLevel == PerformanceLevel.CORE) "服务性能降级" else "服务性能保护",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "聊天、浏览、登录与评论优先。",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { notice = null }) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭性能保护提示", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
