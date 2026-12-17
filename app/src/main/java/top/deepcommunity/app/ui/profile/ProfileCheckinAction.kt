package top.deepcommunity.app.ui.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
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
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassPillAction
import top.deepcommunity.app.core.designsystem.component.QuietActivityDots
import top.deepcommunity.app.core.designsystem.theme.DeepCorners

@Composable
internal fun ProfileCheckinAction(
    state: ProfileUiState, onCheckIn: () -> Unit, onRetry: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.padding(start = 7.dp).widthIn(min = 82.dp), contentAlignment = Alignment.Center) {
        when (state.dailyCheckinDisplay()) {
            DailyCheckinDisplay.Signed -> GlassBox(shape = DeepCorners.Pill) {
                Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 9.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Check, null, Modifier.size(15.dp), tint = colors.primary)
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
            DailyCheckinDisplay.Available -> GlassPillAction(onCheckIn, true, true, true) {
                Icon(Icons.Filled.Bolt, null, Modifier.size(15.dp), tint = colors.onPrimary)
                Text("每日签到", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                    color = colors.onPrimary, maxLines = 1)
            }
        }
    }
}
