package top.deepcommunity.app.ui.profile

import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalHapticFeedback
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.CheckmarkTrace
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassPillAction
import top.deepcommunity.app.core.designsystem.component.QuietActivityDots
import top.deepcommunity.app.core.designsystem.theme.DeepCorners

@Composable
internal fun ProfileCheckinAction(
    state: ProfileUiState, onCheckIn: () -> Unit, onRetry: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motion = rememberThemeMotionAllowed()
    val haptic = LocalHapticFeedback.current
    val trace = remember { Animatable(1f) }
    var shownReceipt by rememberSaveable { mutableLongStateOf(state.checkinReceipt) }
    LaunchedEffect(state.checkinReceipt, state.isCheckedIn, motion) {
        if (!state.isCheckedIn || state.checkinReceipt == shownReceipt) {
            trace.snapTo(1f)
            return@LaunchedEffect
        }
        shownReceipt = state.checkinReceipt
        haptic.givePulse(Pulse.Confirm)
        if (motion) {
            trace.snapTo(0f)
            trace.animateTo(1f, tween(350))
        } else trace.snapTo(1f)
    }
    Box(Modifier.padding(start = 7.dp).widthIn(min = 82.dp), contentAlignment = Alignment.Center) {
        when (state.dailyCheckinDisplay()) {
            DailyCheckinDisplay.Signed -> GlassBox(shape = DeepCorners.Pill) {
                Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 9.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CheckmarkTrace(trace.value, colors.primary, Modifier.size(15.dp))
                    Text("已签到", style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold, color = colors.primary, maxLines = 1)
                }
            }
            DailyCheckinDisplay.Checking, DailyCheckinDisplay.Reading -> GlassBox(shape = DeepCorners.Pill) {
                Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 9.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (state.isCheckingIn) "签到中" else "核对中", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    QuietActivityDots(true)
                }
            }
            DailyCheckinDisplay.Retry -> GlassPillAction(onRetry, true, false, true) {
                Text("重试核对签到", style = MaterialTheme.typography.labelMedium)
            }
            DailyCheckinDisplay.Available -> GlassPillAction(onCheckIn, true, true, true, tapFeedback = false) {
                Icon(Icons.Filled.Bolt, null, Modifier.size(15.dp), tint = colors.onPrimary)
                Text("每日签到", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                    color = colors.onPrimary, maxLines = 1)
            }
        }
    }
}
