package top.deepcommunity.app.ui.farm

import android.webkit.WebView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import top.deepcommunity.app.core.designsystem.component.GlyphOutlinedButton as OutlinedButton
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlin.coroutines.resume

private const val ChunkSize = 8000
private fun quoteJs(value: String) = buildString {
    for(c in JsonPrimitive(value).toString()){
        if(c in '\uD800'..'\uDFFF' || c=='\u2028' || c=='\u2029')
            append("\\u").append(c.code.toString(16).padStart(4,'0'))
        else append(c)
    }
}

// No object supplied by Android can be called from Javascript. This only invokes four
// fixed functions of a bundled document; the URL can never come from a message.
internal class PawnJsChannel(private val web: WebView) {
    private suspend fun evaluate(call: String): String? = withTimeoutOrNull(4_000) {
        suspendCancellableCoroutine { continuation ->
            if (web.url != BorderPawnAssetPolicy.entry) continuation.resume(null)
            else web.evaluateJavascript("window.NativePawnSlot?.$call") {
                if (continuation.isActive) continuation.resume(it)
            }
        }
    }

    suspend fun bind(identity: PawnCloudIdentity?): Boolean =
        evaluate("bind(${identity?.owner?.let(::quoteJs) ?: "null"})") == "true"

    suspend fun snapshot(identity: PawnCloudIdentity, slot: Int, legacy: Boolean): PawnLedger {
        val count = evaluate("prepare(${quoteJs(identity.owner)},$slot,$legacy)")?.toIntOrNull() ?: -1
        if (count !in 1..PawnSaveCap) throw PawnSyncError("无法读取本机账簿，原内容仍保留。")
        val result = StringBuilder(count)
        try {
            var start=0
            while(start<count) {
                val raw = evaluate("readPart($start)") ?: throw PawnSyncError("本机账簿读取中断。")
                val part = Json.parseToJsonElement(raw) as? JsonPrimitive ?: throw PawnSyncError("本机账簿读取中断。")
                if (!part.isString || part.content.isEmpty() || part.content.length > minOf(count-start,ChunkSize))
                    throw PawnSyncError("本机账簿读取中断。")
                result.append(part.content)
                start+=part.content.length
            }
            return parsePawnLedger(result.toString())
        } finally { evaluate("release()") }
    }

    suspend fun apply(identity: PawnCloudIdentity, slot: Int, expected: PawnLedger, replacement: PawnLedger, legacy: Boolean) {
        if (evaluate("start()") != "true") throw PawnSyncError("先打开当铺首页，再同步。")
        try {
            suspend fun transfer(name: String, value: String) {
                value.chunked(ChunkSize).forEach { part ->
                    if (evaluate("add(${quoteJs(name)},${quoteJs(part)})") != "true")
                        throw PawnSyncError("账簿载入中断，没有改动本机档。")
                }
            }
            transfer("expected",expected.raw)
            transfer("replacement",replacement.raw)
            if (legacy) transfer("legacy",replacement.raw)
            when(evaluate("commit(${quoteJs(identity.owner)},$slot)")){
                "\"ok\"" -> Unit
                "\"changed\"" -> throw PawnSyncError("本机账簿已变化，请重新核对。")
                "\"incompatible\"" -> throw PawnSyncError("这份档用了当前客户端不认识的规则。请更新 App，旧档未覆盖。")
                else -> throw PawnSyncError("账簿未能载入；本机备份仍在。")
            }
        } finally { evaluate("release()") }
    }
}

private enum class PawnDirection(val title:String){
    Upload("上传本机档到云端"), Download("下载云端档到本机"), Legacy("导入旧离线档"),
    LocalBackup("恢复上次本机备份"), CloudBackup("取回上次云端备份"),
}
private data class PawnComparison(
    val local: PawnLedger,
    val legacy: PawnLedger?,
    val remote: PawnRemote?,
    val backedLocal: PawnLedger?,
    val backedCloud: PawnLedger?,
)

@Composable
internal fun BorderPawnCloudPanel(
    identity: PawnCloudIdentity,
    channel: PawnJsChannel,
    vm: BorderPawnCloudViewModel,
    onClose: () -> Unit,
) {
    var slot by remember(identity) { mutableIntStateOf(1) }
    var current by remember(identity) { mutableStateOf<PawnComparison?>(null) }
    var direction by remember(identity) { mutableStateOf<PawnDirection?>(null) }
    var busy by remember(identity) { mutableStateOf(true) }
    var note by remember(identity) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    suspend fun compare(target:Int) {
        current=null; direction=null; busy=true; note=""
        try {
            val local=channel.snapshot(identity,target,false)
            if(local.hasProgress)vm.keepBackup(identity,target,"device",local)
            val legacy=try { channel.snapshot(identity,target,true) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { null }
            val savedLocal=vm.readBackup(identity,target,"local")
            val savedCloud=vm.readBackup(identity,target,"cloud")
            val remote=try { vm.get(identity,target) }
            catch (e: CancellationException){ throw e }
            catch (e: Exception){ note=(e as? PawnSyncError)?.message?:"网络暂不可用，本机进度仍保留。"; null }
            if(vm.identity()!=identity)throw PawnSyncError("登录账号已变化，请重新打开。")
            current=PawnComparison(local,legacy,remote,savedLocal,savedCloud)
        } catch(e:CancellationException){throw e}
        catch(e:Exception){note=(e as? PawnSyncError)?.message?:"暂时无法核对账簿。"}
        finally { busy=false }
    }
    LaunchedEffect(identity,slot){compare(slot)}

    val comparison=current
    val selected=direction
    val content=when(selected){
        PawnDirection.Upload -> if((comparison?.remote?.revision?:0)>0)
            "将用本机进度替换这份云端账簿。先把原云端档保存在此设备的私有备份里；如果网页先存了更新版本，这次上传会被拒绝。"
            else "为当前账号建立一份云端副本。本机档保留，不会修改其他账簿。"
        PawnDirection.Download -> "只替换这个账号在此设备的这份账簿。当前本机档会先备份，网页档不变。"
        PawnDirection.Legacy -> "复制这台设备的旧离线档到当前账号的本机账簿。不会上传，也不会删除旧离线档。"
        PawnDirection.LocalBackup,PawnDirection.CloudBackup -> "把所选备份用作当前账号的本机档；当前本机档先另存，网页档不变。"
        null -> ""
    }
    if(selected!=null && comparison!=null){
        GlassAlertDialog(
            emphasis=ModalGlassEmphasis.Reading,
            onDismissRequest={if(!busy)direction=null},
            title={Text(selected.title)},
            text={Text("账簿 $slot\n$content")},
            confirmButton={Button(enabled=!busy,onClick={
                val target=slot
                busy=true
                scope.launch {
                    try {
                        if(vm.identity()!=identity)throw PawnSyncError("登录账号已变化，请重新打开。")
                        val local=channel.snapshot(identity,target,false)
                        if(local.entries!=comparison.local.entries)throw PawnSyncError("本机已更新，未覆盖；请重新核对。")
                        if(selected==PawnDirection.Upload){
                            val remote=comparison.remote ?: throw PawnSyncError("先核对云端，再上传。")
                            if(!local.hasProgress)throw PawnSyncError("本机没有可上传的进度。")
                            remote.ledger?.let { vm.keepBackup(identity,target,"cloud",it) }
                            vm.put(identity,target,remote.revision,local)
                        }else{
                            val replacement=when(selected){
                                PawnDirection.Download->comparison.remote?.ledger
                                PawnDirection.Legacy->comparison.legacy
                                PawnDirection.LocalBackup->comparison.backedLocal
                                PawnDirection.CloudBackup->comparison.backedCloud
                                else->null
                            } ?: throw PawnSyncError("没有找到可载入的档。")
                            if(local.hasProgress)vm.keepBackup(identity,target,"local",local)
                            if(vm.identity()!=identity)throw PawnSyncError("登录账号已变化，请重新打开。")
                            channel.apply(identity,target,local,replacement,selected==PawnDirection.Legacy)
                        }
                        compare(target)
                        note=if(selected==PawnDirection.Upload)"云端已保存，本机内容不变。" else "已载入本机，云端内容未改。"
                    } catch(e:CancellationException){throw e}
                    catch(e:Exception){
                        direction=null;current=null
                        note=(e as? PawnSyncError)?.message?:"同步未能核实；本机原档或备份仍保留。"
                    } finally {busy=false}
                }
            }){Text(if(busy)"正在核对…" else "确认")}},
            dismissButton={TextButton(enabled=!busy,onClick={direction=null}){Text("取消")}},
        )
        return
    }
    GlassAlertDialog(
        emphasis=ModalGlassEmphasis.Reading,
        onDismissRequest={if(!busy)onClose()},
        title={Text("账号存档 · 账簿 $slot")},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(7.dp)){
                Text("仅手动同步当前账簿。另一台设备续玩前请先上传，再到那台设备下载。")
                (1..3).forEach { number ->
                    if(number!=slot)TextButton(enabled=!busy,onClick={slot=number}){Text("切换到账簿 $number")}
                }
                if(busy)Text("正在核对本机与云端…")
                if(note.isNotEmpty())Text(note)
                if(comparison!=null){
                    Text("此账号的本机档：${comparison.local.report}")
                    val remote=comparison.remote
                    if(remote!=null)Text(if(remote.revision==0)"云端：未建立"
                        else "云端：第 ${remote.revision} 版 · ${remote.ledger?.report ?: "空账簿"}")
                    if(comparison.local.entries==remote?.ledger?.entries)Text("本机与云端账簿相同。")
                    else {
                        if(remote!=null && comparison.local.hasProgress)OutlinedButton(enabled=!busy,onClick={direction=PawnDirection.Upload}){Text(PawnDirection.Upload.title)}
                        if(remote?.ledger!=null)OutlinedButton(enabled=!busy,onClick={direction=PawnDirection.Download}){Text(PawnDirection.Download.title)}
                    }
                    if(comparison.legacy?.hasProgress==true && comparison.legacy.entries!=comparison.local.entries)
                        TextButton(enabled=!busy,onClick={direction=PawnDirection.Legacy}){Text(PawnDirection.Legacy.title)}
                    if(comparison.backedLocal!=null)TextButton(enabled=!busy,onClick={direction=PawnDirection.LocalBackup}){Text(PawnDirection.LocalBackup.title)}
                    if(comparison.backedCloud!=null)TextButton(enabled=!busy,onClick={direction=PawnDirection.CloudBackup}){Text(PawnDirection.CloudBackup.title)}
                }
                if(!busy)TextButton(onClick={busy=true;scope.launch{compare(slot)}}){Text("重新核对两份账簿")}
            }
        },
        confirmButton={TextButton(enabled=!busy,onClick=onClose){Text("完成")}},
    )
}
