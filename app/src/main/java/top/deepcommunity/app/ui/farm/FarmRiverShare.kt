package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.api.ChatApi
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.GroupRoomDto

@Serializable data class FarmRiverShare(@SerialName("room_id") val roomId: String)
@Serializable data class FarmRiverShareResult(val message: String)

internal fun fishShareRooms(rows: List<GroupRoomDto>): List<GroupRoomDto> = rows
    .filter { it.isMember && validFarmUuid(it.id) }.distinctBy(GroupRoomDto::id)

@Composable
internal fun RiverShareControl(castId: String, title: String, api: FarmApi, chatApi: ChatApi, enabled: Boolean) {
    val scope = rememberCoroutineScope()
    var rooms by remember { mutableStateOf<List<GroupRoomDto>?>(null) }
    var target by remember { mutableStateOf<GroupRoomDto?>(null) }
    var query by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(emptySet<String>()) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    fun work(block: suspend () -> Unit) {
        if (sending) return
        sending = true
        feedback = null
        scope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { feedback = false to farmFeedback(e) }
            finally { sending = false }
        }
    }
    GlyphTextButton({
        work { query = ""; rooms = fishShareRooms(farmBody(chatApi.getGroups())) }
    }, enabled = enabled && !sending) { FarmActionLabel(FarmGlyph.Share, if (sending) "处理中…" else "分享最近一竿到群聊") }
    feedback?.let { (ok, message) ->
        Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
    }
    rooms?.let { joined ->
        GlassAlertDialog(onDismissRequest = { rooms = null },
            title = { Text("选择已加入的群聊") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (joined.isEmpty()) Text("你还没有加入群聊。")
                    else {
                        OutlinedTextField(query, { query = it.take(80) }, Modifier.fillMaxWidth(),
                            label = { Text("搜索群名") }, singleLine = true)
                        val matches = joined.filter { it.name.contains(query.trim(), ignoreCase = true) }
                        if (matches.isEmpty()) Text("没有匹配的群聊。")
                        matches.take(30).forEach { room ->
                            GlyphTextButton({ target = room; rooms = null }, Modifier.fillMaxWidth(),
                                enabled = room.id !in sent) {
                                Text(room.name.ifBlank { "未命名群聊" } + if (room.id in sent) " · 已分享" else "")
                            }
                        }
                        if (matches.size > 30) Text("还有其他群聊，可以继续搜索。")
                    }
                }
            }, confirmButton = { LiquidDialogButton("关闭", false, { rooms = null }) }, emphasis = ModalGlassEmphasis.Reading)
    }
    target?.let { room ->
        FarmConfirmation("发送鱼获卡片？", "将「$title」发送到「${room.name.ifBlank { "未命名群聊" }}」。",
            { target = null }, {
                target = null
                if (enabled && validFarmUuid(room.id) && room.id !in sent) work {
                    val result = farmBody(api.riverShare(castId, FarmRiverShare(room.id)))
                    sent = sent + room.id
                    feedback = true to result.message
                }
            })
    }
}
