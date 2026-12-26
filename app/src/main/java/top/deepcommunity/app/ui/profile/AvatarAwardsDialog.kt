package top.deepcommunity.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import top.deepcommunity.app.core.designsystem.component.DeepConfirmDialog
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.component.avatarFrameArtUrl
import java.text.NumberFormat

private fun frameCoins(value: Long): String = NumberFormat.getIntegerInstance(java.util.Locale.CHINA).format(value)
private fun frameTier(value: String): String = when (value) {
    "entry" -> "精工"; "rare" -> "稀有"; "elite" -> "高级"; "legend" -> "典藏"
    "direct" -> "购买"; "seasonal" -> "节日限定"; "founder" -> "入站纪念"; "annual" -> "年度纪念"
    else -> "收藏"
}
private fun medalCategory(value: String): String = when (value) {
    "egg" -> "彩蛋"; "farm" -> "菜园"; "limited" -> "限时"; "pet" -> "桌宠"
    "special" -> "特别成就"; "custom" -> "专属"; else -> "成就"
}

@Composable
internal fun AvatarAwardsDialog(
    state: AvatarAwardsState,
    vm: AvatarAwardsViewModel,
    avatarUrl: String?,
    displayName: String?,
) {
    val panel = state.panel ?: return
    var confirmCode by remember(panel) { mutableStateOf<String?>(null) }
    var filter by remember(panel) { mutableStateOf(0) }
    val frames = state.frames
    val medals = state.medals
    Dialog(onDismissRequest = vm::close, properties = DialogProperties(usePlatformDefaultWidth = false,
        dismissOnBackPress = !state.busy, dismissOnClickOutside = !state.busy)) {
        Surface(
            modifier = Modifier.fillMaxWidth(.94f).fillMaxHeight(.87f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (panel == AwardPanel.Frames) "头像框展览墙" else "我的成就勋章",
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(if (panel == AwardPanel.Frames) "账号收藏 · 与网页版同步" else "服务器已获得 · 每次可佩戴一枚",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = vm::close, enabled = !state.busy) { Text("关闭") }
                }
                if (state.message != null) Text(state.message, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (panel == AwardPanel.Frames && frames != null) {
                    GlassBox(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(), elevation = 0.dp) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            UserAvatar(avatarUrl, displayName, size = 62.dp, frameCode = state.profileFrame)
                            Column(Modifier.weight(1f)) {
                                Text("菜园金币 ${frameCoins(frames.coins)}", fontWeight = FontWeight.SemiBold)
                                Text(frames.items.firstOrNull { it.code == frames.equipped }?.name ?: "暂未佩戴",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { vm.equipFrame(null) }, enabled = !state.busy && frames.equipped != null) {
                                Text("取消佩戴")
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("全部", "可获得", "已拥有").forEachIndexed { index, label ->
                            FilterChip(selected = filter == index, onClick = { filter = index }, label = { Text(label) })
                        }
                    }
                    val shown = remember(frames.items, filter) {
                        frames.items.distinctBy { it.code }.filter { item -> when (filter) {
                            1 -> mayEquipFrame(item) || mayUnlockFrame(item, frames.coins)
                            2 -> item.owned || item.category == "annual"
                            else -> true
                        } }
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (shown.isEmpty()) item {
                            Text("暂无符合筛选条件的头像框", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        items(shown, key = { it.code }) { item ->
                            FrameGalleryRow(item, frames.coins, item.code == frames.equipped, state.busy,
                                onEquip = { vm.equipFrame(item.code) },
                                onUnlock = {
                                    if (item.price > 0L) confirmCode = item.code else vm.unlock(item.code)
                                })
                        }
                        if (!frames.foundingNote.isNullOrBlank()) item {
                            Text(frames.foundingNote, Modifier.padding(6.dp), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else if (panel == AwardPanel.Medals && medals != null) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("已获得 ${medals.available.size} 枚", fontWeight = FontWeight.SemiBold)
                            Text(medals.equipped.firstOrNull()?.name ?: "暂未佩戴",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { vm.equipMedal(null) }, enabled = !state.busy && medals.equipped.isNotEmpty()) {
                            Text("取消佩戴")
                        }
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (medals.available.isEmpty()) item {
                            Text("暂未获得可佩戴勋章", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        items(medals.available.distinctBy { it.code }, key = { it.code }) { medal ->
                            val worn = medals.equipped.any { it.code == medal.code }
                            GlassBox(shape = RoundedCornerShape(14.dp), elevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Column(Modifier.weight(1f)) {
                                        Text(medal.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(medalCategory(medal.category), style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { vm.equipMedal(medal.code) }, enabled = !state.busy && !worn) {
                                        Text(if (worn) "佩戴中" else "佩戴")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (state.busy) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
                        else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("未获取到最新数据")
                            TextButton(onClick = vm::refresh) { Text("重新加载") }
                        }
                    }
                }
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                else TextButton(onClick = vm::refresh, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("同步最新数据")
                }
            }
        }
    }
    val selected = frames?.items?.firstOrNull { it.code == confirmCode }
    if (selected != null) {
        DeepConfirmDialog(
            onDismissRequest = { confirmCode = null },
            title = "解锁 ${selected.name}",
            message = "将扣除 ${frameCoins(selected.price)} 菜园金币。获得后可永久佩戴，解锁不会自动更换头像框。",
            confirmText = "确认解锁", dismissText = "取消", isDanger = false,
            onConfirm = {
                confirmCode = null
                vm.unlock(selected.code)
            }
        )
    }
}

@Composable
private fun FrameGalleryRow(item: AvatarFrameItem, coins: Long, equipped: Boolean, busy: Boolean,
                            onEquip: () -> Unit, onUnlock: () -> Unit) {
    val context = LocalContext.current
    val url = remember(item.code) { avatarFrameArtUrl(item.code, gallery = true) }
    val request = remember(url, context) { url?.let { ImageRequest.Builder(context).data(it).crossfade(false).build() } }
    GlassBox(shape = RoundedCornerShape(16.dp), elevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(72.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center) {
                    if (request != null) AsyncImage(model = request, contentDescription = null,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    if (item.code.startsWith("year_") && item.code != "year_2027") Text(item.code.removePrefix("year_"),
                        style = MaterialTheme.typography.labelSmall)
                }
                Column(Modifier.weight(1f)) {
                    Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(frameTier(item.rarity) + if (item.price > 0L) " · ${frameCoins(item.price)} 金币" else " · 免费",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    if (item.windowStart != null && item.windowEnd != null)
                        Text("${item.windowStart} – ${item.windowEnd}", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(item.condition, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(when {
                    equipped -> "佩戴中"
                    item.owned -> "已拥有"
                    !item.eligible -> "未达成条件"
                    item.category == "festival" -> "限时免费"
                    item.price > coins -> "金币不足"
                    else -> "可解锁"
                }, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (mayEquipFrame(item)) {
                    TextButton(onClick = onEquip, enabled = !busy && !equipped) { Text(if (equipped) "已佩戴" else "佩戴") }
                } else if (mayUnlockFrame(item, coins)) {
                    TextButton(onClick = onUnlock, enabled = !busy) { Text(if (item.price == 0L) "领取" else "解锁") }
                }
            }
        }
    }
}
