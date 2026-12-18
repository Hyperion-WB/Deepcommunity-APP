package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import top.deepcommunity.app.core.designsystem.theme.DeepCorners

@Composable
internal fun GroupGameLoadIssue(title: String, onRetry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(DeepCorners.Control)
            .background(colors.surfaceContainerHighest.copy(alpha = .66f)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        GlyphTextButton(onClick = onRetry) { Text("重新加载") }
    }
}
