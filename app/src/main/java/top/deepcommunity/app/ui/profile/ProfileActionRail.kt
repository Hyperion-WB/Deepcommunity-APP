package top.deepcommunity.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalDensity
import top.deepcommunity.app.core.common.adaptiveInlineFits
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Security
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.designsystem.component.MicroIcon
import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
import top.deepcommunity.app.core.designsystem.component.surfacePress
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** Compact chrome with independently clickable, at-least-48dp cells. */
@Composable
internal fun ProfileActionRail(
    following: String?,
    followers: String?,
    onFollowing: () -> Unit,
    onFollowers: () -> Unit,
    onPrivacy: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
        .background(DeepTheme.extended.surfaceElevated.copy(alpha = 0.54f))) {
        val inline = adaptiveInlineFits(maxWidth.value, LocalDensity.current.fontScale, labelDp = 188f, fixedDp = 60f)
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ProfileRailAction("关注", following ?: "—", Modifier.weight(1f), onFollowing, following != null)
                ProfileRailSeparator()
                ProfileRailAction("粉丝", followers ?: "—", Modifier.weight(1f), onFollowers, followers != null)
                if (inline) {
                    ProfileRailSeparator()
                    ProfileRailAction("隐私与免打扰", null, Modifier.weight(1.65f), onPrivacy)
                }
            }
            if (!inline) {
                Box(Modifier.fillMaxWidth().height(1.dp).padding(horizontal = 8.dp).background(DeepTheme.extended.border))
                ProfileRailAction("隐私与免打扰", null, Modifier.fillMaxWidth(), onPrivacy)
            }
        }
    }
}

@Composable
private fun ProfileRailSeparator() {
    Box(Modifier.size(width = 1.dp, height = 18.dp).background(DeepTheme.extended.border))
}

@Composable
private fun ProfileRailAction(
    label: String,
    count: String?,
    modifier: Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val glyphPress = rememberMicroIconPress(interaction, enabled)
    Box(
        modifier = modifier
            .clickable(interactionSource = interaction, indication = null, enabled = enabled,
                role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 5.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.surfacePress(interaction, enabled),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (count == null) {
                MicroIcon(Icons.Outlined.Security, null, Modifier.size(15.dp),
                    MaterialTheme.colorScheme.primary, glyphPress)
            } else {
                Text(count, fontSize = 14.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(label, fontSize = 11.sp, lineHeight = 14.sp, textAlign = TextAlign.Center,
                color = DeepTheme.extended.textSecondary)
        }
    }
}
