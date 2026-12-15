package top.deepcommunity.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.surfacePress
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

@Composable
internal fun AdminGlassAction(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val feedback = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    GlassBox(
        modifier.clickable(source, indication = null, enabled = enabled, role = Role.Button) {
            ThemeManager.hapticIfEnabled(feedback)
            onClick()
        }.surfacePress(source, enabled),
        shape = DeepCorners.Pill,
        backgroundColor = if (danger) scheme.errorContainer.copy(alpha = .74f) else DeepTheme.extended.glassBackground,
    ) {
        CompositionLocalProvider(LocalContentColor provides when {
            !enabled -> scheme.onSurfaceVariant.copy(alpha = .62f)
            danger -> scheme.onErrorContainer
            else -> scheme.onSurface
        }) {
            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 13.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) { content() }
        }
    }
}

@Composable
internal fun AdminGlassCard(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val feedback = LocalHapticFeedback.current
    val action = if (onClick == null) Modifier else Modifier
        .clickable(source, indication = null, enabled = enabled, role = Role.Button) {
            ThemeManager.hapticIfEnabled(feedback)
            onClick()
        }.surfacePress(source, enabled)
    val tint = if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .76f)
        else DeepTheme.extended.glassBackground
    GlassBox(modifier.then(action), shape = DeepCorners.Card, backgroundColor = tint, content = content)
}

@Composable
internal fun AdminGlassFilter(
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    label: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val feedback = LocalHapticFeedback.current
    GlassBox(
        Modifier.selectable(selected, source, null, enabled, Role.Tab) {
            ThemeManager.hapticIfEnabled(feedback)
            onClick()
        }.surfacePress(source, enabled),
        shape = DeepCorners.Pill,
        backgroundColor = if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .88f)
            else DeepTheme.extended.glassBackground,
    ) {
        CompositionLocalProvider(LocalContentColor provides if (selected) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant) {
            Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) { label() }
        }
    }
}

@Composable
internal fun AdminGlassDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        GlassBox(Modifier.fillMaxWidth(), elevation = 16.dp) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProvideTextStyle(MaterialTheme.typography.titleLarge) { title() }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium) { text() }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}
