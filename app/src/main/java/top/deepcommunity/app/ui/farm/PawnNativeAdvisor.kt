package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlyphButton
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis

private const val AdviceLimit = 5
internal val PawnAdviceKey = Regex("^[a-z0-9][a-z0-9_-]{0,63}$")
internal data class PawnAdviceLine(val line: String, val fromAi: Boolean)
internal data class PawnAdviceReply(val line: String?, val source: String, val reason: String, val remaining: Int?)

@Composable
internal fun PawnNativeAdvisor(
    case: JsonObject,
    slot: Int,
    identity: PawnCloudIdentity,
    cloud: BorderPawnCloudViewModel,
    onDismiss: () -> Unit,
) {
    fun field(name: String) = (case[name] as? JsonPrimitive)?.contentOrNull.orEmpty()
    val caseId = field("caseId")
    val phase = field("phase")
    val evidence = (case["evidence"] as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        .filter(PawnAdviceKey::matches).distinct().take(4)
    var history by remember(identity, slot, caseId) { mutableStateOf<List<PawnAdviceLine>>(emptyList()) }
    var ready by remember(identity, slot, caseId) { mutableStateOf(false) }
    var text by remember(identity, slot, caseId) { mutableStateOf("") }
    var consent by remember(identity, slot, caseId) { mutableStateOf(false) }
    var pending by remember(identity, slot, caseId) { mutableStateOf(false) }
    var note by remember(identity, slot, caseId) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val canAsk = ready && !pending && history.size < AdviceLimit
    LaunchedEffect(identity, slot, caseId) {
        try {
            history = cloud.readAdvice(identity, slot, caseId)
            ready = true
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { note = "暂时无法读取本机建议次数，没有发送任何内容。" }
    }
    suspend fun append(line: PawnAdviceLine) {
        if (history.size < AdviceLimit) {
            history = cloud.appendAdvice(identity, slot, caseId, line)
        }
    }
    GlassAlertDialog(
        emphasis = ModalGlassEmphasis.Reading,
        onDismissRequest = { if (!pending) onDismiss() },
        title = { Text("柜台助手") },
        text = {
            Column(
                Modifier.widthIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Text(field("title").ifBlank { "当前委托" } + " · 剩余 ${AdviceLimit - history.size} 次建议")
                Text("只梳理取舍，不替你定价、交易或揭示还没查到的线索。", style = MaterialTheme.typography.bodySmall)
                GlyphTextButton(onClick = {
                    if (pending || !canAsk) return@GlyphTextButton
                    pending = true
                    scope.launch {
                        try {
                            val tip = when (phase) {
                                "inspection" -> if (evidence.isEmpty()) "先选一个最可能说明来路的部位检视。留点余地，比盲猜一个结论更划算。" else "把已查线索分成『直接看到』和『推测』两组，别用后者替前者作决定。"
                                "negotiation" -> "先决定这单最要紧的是现银、信任，还是留下货物。谈不拢可以放弃，下一位客人还会来。"
                                else -> "已有承诺就先核对去处；留在库里的货也可以等下一位买家，不必立刻结账。"
                            }
                            append(PawnAdviceLine(tip, false))
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { note = "没有保存本地建议，请重试。" }
                        finally { pending = false }
                    }
                }, enabled = canAsk) { Text("给我一条离线建议") }
                for (line in history) {
                    Text(if (line.fromAi) "站内 AI" else "离线建议", style = MaterialTheme.typography.labelSmall)
                    Text(line.line)
                }
                if (history.size < AdviceLimit) {
                    OutlinedTextField(value = text, onValueChange = { text = it.take(160) },
                        modifier = Modifier.fillMaxWidth(), maxLines = 3, enabled = canAsk, label = { Text("问站内 AI（最多 160 字）") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = consent, onCheckedChange = { consent = it }, enabled = canAsk)
                        Text("同意发送这一条问题与当前环节。本站校验委托和已查线索编号，不发送账簿、线索原文或聊天记录。请勿填写个人信息。", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            if (history.size < AdviceLimit) GlyphButton(
                enabled = canAsk && consent && text.isNotBlank(), onClick = {
                    val question = text.trim()
                    if (pending || !canAsk || !consent || question.isEmpty()) return@GlyphButton
                    pending = true
                    consent = false
                    note = "正在等站内 AI 回复…"
                    scope.launch {
                        try {
                            val reply = cloud.askAdvice(identity, caseId, phase, evidence, question)
                            note = when {
                                reply.line != null && reply.source == "ai" && reply.reason == "ok" -> {
                                    append(PawnAdviceLine(reply.line, true))
                                    text = ""
                                    "问题不会存进账簿。"
                                }
                                reply.reason == "quota" -> "站内 AI 本单额度已用完，可改用离线建议。"
                                reply.reason == "privacy" -> "问题可能含有个人信息，请改写后再试。"
                                else -> "暂未收到站内 AI 回复，未扣本机次数。"
                            }
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { note = "站内 AI 暂不可用，未扣本机次数。" }
                        finally { pending = false }
                    }
                },
            ) { Text("发送这一条") }
        },
        dismissButton = { GlyphTextButton(onClick = onDismiss, enabled = !pending) { Text("关闭") } },
    )
}
