package top.deepcommunity.app.ui.home

import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis
import top.deepcommunity.app.core.designsystem.component.GlassPillAction
import top.deepcommunity.app.core.designsystem.component.MarkdownContent
import top.deepcommunity.app.data.model.SystemAnnouncementDto
import top.deepcommunity.app.ui.common.AnnouncementRail
import top.deepcommunity.app.ui.common.announcementDismissalKey
import top.deepcommunity.app.ui.common.rememberAnnouncementDismissal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SiteAnnouncementBanner(ann: SystemAnnouncementDto?, accountId: String?) {
    val row = ann ?: return
    val key = remember(row, accountId) {
        announcementDismissalKey(accountId, "site", row.id, row.createdAt, row.title, row.content)
    } ?: return
    val (hidden, hide) = rememberAnnouncementDismissal(key)
    if (hidden) return
    var open by rememberSaveable(key) { mutableStateOf(false) }
    val summary = row.title?.trim().takeUnless { it.isNullOrBlank() }
        ?: row.content.lineSequence().firstOrNull { it.isNotBlank() }?.trimStart('#', ' ').orEmpty()
    AnnouncementRail("系统公告", summary, onOpen = { open = true }, onHide = hide)
    if (open) GlassBottomSheet(onDismissRequest = { open = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        emphasis = ModalGlassEmphasis.Reading) {
        FeatheredLazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("系统公告", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    GlassPillAction({ open = false; hide() }, true, false, true) { Text("不再显示") }
                }
            }
            row.title?.trim()?.takeIf { it.isNotBlank() }?.let { title ->
                item { Text(title, style = MaterialTheme.typography.titleMedium) }
            }
            if (row.content.isNotBlank()) item { MarkdownContent(row.content) }
        }
    }
}
