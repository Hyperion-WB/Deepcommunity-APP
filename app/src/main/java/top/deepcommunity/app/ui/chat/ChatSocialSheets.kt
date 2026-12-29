package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.DeepConfirmDialog
import top.deepcommunity.app.data.model.*

internal sealed interface ChatSocialPanel {
    data class Thread(val focus: String?, val around: String? = null, val newest: Boolean = false) : ChatSocialPanel
    data class Highlight(val seed: String) : ChatSocialPanel
    data class Notebook(val focus: String? = null, val collection: String? = null) : ChatSocialPanel
}

private val highlightCategories = listOf(null to "全部", "general" to "普通", "guide" to "指南", "announcement" to "公告",
    "activity" to "活动", "discussion" to "讨论", "memory" to "回忆")
private fun categoryLabel(value: String?) = highlightCategories.firstOrNull { it.first == value }?.second ?: "普通"
private fun socialBody(content: String, kind: String = "text"): String {
    if (kind !in listOf("text", "checkin")) return "卡片或图片消息 · 请查看原文"
    if (content.startsWith("/uploads/") || content.startsWith("{\"")) return "媒体消息 · 请查看原文"
    return content.take(5000)
}

@Composable
private fun SheetStatus(loading: Boolean, error: String?, retry: () -> Unit) {
    if (loading) GlassProgress()
    if (error != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(error, Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
        TextButton(onClick = retry) { Text("重试") }
    }
}

@Composable
private fun SocialCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .60f)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp), content = content)
    }
}

/** Exactly one message-menu entry, followed by single vs multiple selection.
 * Only loaded, server-ID group messages are selectable; the server still
 * validates every selected message and its current room membership. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NativeHighlightSheet(
    seed: String, viewModel: ChatViewModel, state: ChatUiState,
    onDismiss: () -> Unit, onComplete: (Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    var multiple by remember(seed) { mutableStateOf(false) }
    var selected by remember(seed) { mutableStateOf(setOf(seed)) }
    var busy by remember(seed) { mutableStateOf(false) }
    var error by remember(seed) { mutableStateOf<String?>(null) }
    val canManage = viewModel.canCurateGroup()
    val candidates = remember(state.messages, state.viewerRecallIds, seed) {
        val available = state.messages.filter { !it.isRecalled && it.id !in state.viewerRecallIds &&
            runCatching { java.util.UUID.fromString(it.id) }.isSuccess }.distinctBy { it.id }
        (available.takeLast(199) + available.filter { it.id == seed }).distinctBy { it.id }.asReversed()
    }
    val allowed = candidates.mapTo(hashSetOf()) { it.id }
    val valid = selected.intersect(allowed)
    fun submit(ids: Set<String>) {
        if (busy || !canManage || ids.size !in 1..20 || !allowed.containsAll(ids)) return
        busy = true; error = null
        scope.launch {
            try {
                val result = if (!multiple && ids.size == 1) {
                    viewModel.social<NotebookWriteReceipt> { bearer, _ ->
                        feature(bearer, viewModel.convId, ids.single())
                    }
                    1
                } else {
                    val receipt = viewModel.social<HighlightReceipt> { bearer, _ ->
                        batchHighlights(bearer, viewModel.convId, HighlightBatch(ids.toList()))
                    }
                    check(receipt.added + receipt.existing == ids.size) { "服务端返回数量不一致，请刷新核对" }
                    receipt.added + receipt.existing
                }
                onComplete(result)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = e.message ?: "加精尚未确认，请重试" }
            finally { busy = false }
        }
    }
    GlassBottomSheet(onDismissRequest = { if (!busy) onDismiss() }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("加精", style = MaterialTheme.typography.titleLarge)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (!canManage || seed !in allowed) {
                Text("消息已撤回、不可访问或权限已变化。")
                TextButton(onClick = onDismiss, enabled = !busy) { Text("关闭") }
            } else if (!multiple) {
                Text("将这条消息加入群精华，或选择其他已加载的消息一起加精。")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    top.deepcommunity.app.core.designsystem.component.GlyphButton(
                        enabled = !busy, modifier = Modifier.weight(1f), onClick = { submit(setOf(seed)) }) {
                        Text("仅此条")
                    }
                    top.deepcommunity.app.core.designsystem.component.GlyphOutlinedButton(
                        enabled = !busy, modifier = Modifier.weight(1f), onClick = { multiple = true }) {
                        Text("多选")
                    }
                }
            } else {
                Text("已选 ${valid.size}/20 · 仅展示当前已加载消息", style = MaterialTheme.typography.bodySmall)
                FeatheredLazyColumn(Modifier.fillMaxWidth().heightIn(max = 330.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(candidates, key = { it.id }) { row ->
                        val checked = row.id in valid
                        SocialCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = checked, enabled = !busy && (checked || valid.size < 20),
                                    onCheckedChange = { next ->
                                        selected = if (next) valid + row.id else valid - row.id
                                    })
                                Column(Modifier.weight(1f)) {
                                    Text(row.displayName, style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val parsed = remember(row.content, row.msgType) {
                                        top.deepcommunity.app.core.common.ChatContentParser.parse(row.content, row.msgType)
                                    }
                                    val preview = if (parsed.imageUrls.isNotEmpty())
                                        parsed.pureText.takeIf { it.isNotBlank() }?.let { "${it.take(100)} · 图片" }
                                            ?: "图片消息 · ${parsed.imageUrls.size} 张"
                                    else socialBody(row.content, row.msgType)
                                    Text(preview, maxLines = 2,
                                        overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { multiple = false; selected = setOf(seed); error = null },
                        enabled = !busy) { Text("返回") }
                    top.deepcommunity.app.core.designsystem.component.GlyphButton(
                        enabled = !busy && valid.isNotEmpty(), modifier = Modifier.weight(1f),
                        onClick = { submit(valid) }) { Text("确认加精") }
                }
            }
            if (busy) GlassProgress()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NativeDiscussionSheet(
    target: ChatSocialPanel.Thread,
    viewModel: ChatViewModel,
    state: ChatUiState,
    onDismiss: () -> Unit,
) {
    val group = state.isGroupChat
    val canManage = group && viewModel.canCurateGroup()
    val scope=rememberCoroutineScope()
    var trail by remember(target) { mutableStateOf(listOf(target.focus)) }
    val focus=trail.lastOrNull()
    var cursor by remember(target) { mutableStateOf<String?>(null) }
    var newest by remember(target) { mutableStateOf(target.newest) }
    var around by remember(target) { mutableStateOf(target.around) }
    var refresh by remember(target) { mutableIntStateOf(0) }
    var page by remember(target,focus) { mutableStateOf<SocialThreadPage?>(null) }
    var loading by remember(target) { mutableStateOf(true) }
    var busy by remember(target) { mutableStateOf(false) }
    var error by remember(target) { mutableStateOf<String?>(null) }
    var query by remember(target) { mutableStateOf("") }
    var filter by remember(target) { mutableStateOf("") }
    var category by remember(target) { mutableStateOf<String?>(null) }
    val drafts=remember(target){mutableStateMapOf<String,String>()}
    var editing by remember(target,focus) { mutableStateOf<SocialThreadItem?>(null) }
    var choosing by remember(target, focus, cursor) { mutableStateOf<String?>(null) }
    var picks by remember(target, focus, cursor) { mutableStateOf<Set<String>?>(null) }
    var editCategory by remember(editing) { mutableStateOf(editing?.highlight?.category ?: "general") }
    var reason by remember(editing) { mutableStateOf(editing?.highlight?.reason.orEmpty()) }
    var tags by remember(editing) { mutableStateOf(editing?.highlight?.tags?.joinToString("、").orEmpty()) }
    var seen by remember(target) { mutableStateOf(false) }
    val revoked=remember(state.viewerRecallIds,state.messages){state.viewerRecallIds + state.messages.asSequence().filter { it.isRecalled }.map { it.id }.toSet()}
    fun navigate(id:String?) {
        if(busy)return
        trail=(trail+id).takeLast(24)
        cursor=null;newest=false;around=null;error=null
    }
    fun back() {
        if(trail.size<=1 || busy)return
        trail=trail.dropLast(1);cursor=null;newest=false;around=null;error=null
    }
    fun run(action:suspend ()->Unit) {
        if(busy)return
        busy=true;error=null
        scope.launch {
            try { action();refresh++ }
            catch(e:CancellationException){throw e}
            catch(e:Exception){error=e.message ?: "操作未确认，请核对"}
            finally { busy=false }
        }
    }
    LaunchedEffect(focus,cursor,newest,around,refresh,filter,category,state.socialRevision) {
        if(focus!=null && focus in revoked){page=null;loading=false;error="原消息已撤回或不可见";return@LaunchedEffect}
        loading=true;error=null
        try {
            // Rapid websocket replies coalesce; preserve the current pagination window.
            if(state.socialRevision>0)delay(160)
            val current=viewModel.social { bearer,_ ->
                when {
                    focus==null && group -> highlights(bearer,viewModel.convId,cursor,category,filter)
                    focus!=null && group -> groupThread(bearer,viewModel.convId,focus,cursor,newest,around=around)
                    focus!=null -> directThread(bearer,viewModel.convId,focus,cursor,newest)
                    else -> kotlin.error("没有可查看的讨论")
                }
            }
            page=current
            if(target.newest && !seen && focus!=null && current.head?.id==focus) {
                seen=true
                try { viewModel.social { bearer,kind -> this.seen(bearer,kind,viewModel.convId,focus) } }
                catch(e:CancellationException){throw e}
                catch(_:Exception){/* Do not suppress a valid thread because unread marking failed. */}
            }
        } catch(e:CancellationException){throw e}
        catch(e:Exception){page=null;error=e.message ?: "讨论暂时无法读取"}
        finally { loading=false }
    }
    GlassBottomSheet(onDismissRequest = { if(!busy)onDismiss() }) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal=16.dp),
            verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                if(trail.size>1)TextButton(onClick={back()},enabled=!busy){Text("返回")}
                Text(if(focus==null)"群精华" else "讨论串",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                if(group && focus!=null)TextButton(onClick={navigate(null)},enabled=!busy){Text("精华")}
                TextButton(enabled=!busy && !loading,onClick={
                    cursor=null;around=null;newest=focus!=null;refresh++
                }) { Text(if(focus==null)"刷新" else "最新回复") }
                TextButton(enabled=!busy,onClick=onDismiss){Text("关闭")}
            }
            if(focus==null) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    for((key,label) in highlightCategories)TextButton(onClick={category=key;cursor=null},enabled=!busy){
                        Text(label,color=if(category==key)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    OutlinedTextField(query,{query=it.take(64)},Modifier.weight(1f),singleLine=true,label={Text("搜索内容、作者、标签")})
                    TextButton(onClick={filter=query.trim();cursor=null;refresh++},enabled=!busy){Text("搜索")}
                }
            }
            SheetStatus(loading||busy,error){refresh++}
            val rows=page?.let { listOfNotNull(it.head)+it.items }.orEmpty().distinctBy { it.id }.filterNot { it.id in revoked }
            if(!loading&&error==null&&rows.isEmpty())Text(if(focus==null)"暂无精华消息" else "暂无回复")
            val eligible = rows.filterNot { it.featured }.mapTo(linkedSetOf()) { it.id }
            if (canManage) {
                choosing?.takeIf { it in eligible }?.let { id ->
                    top.deepcommunity.app.core.designsystem.component.GlassAlertDialog(
                        onDismissRequest = { choosing = null }, title = { Text("加精") },
                        text = { Text("将这条消息加入群精华，或从当前讨论中选择多条。") },
                        confirmButton = { TextButton(enabled = !busy, onClick = {
                            choosing = null
                            run { viewModel.social<NotebookWriteReceipt> { bearer, _ -> feature(bearer, viewModel.convId, id) } }
                        }) { Text("仅此条") } },
                        dismissButton = { TextButton(onClick = { choosing = null; picks = setOf(id) }) { Text("多选") } })
                }
                picks?.let { selection ->
                    val valid = selection.intersect(eligible)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("已选 ${valid.size}/20", Modifier.weight(1f))
                        TextButton(enabled = !busy, onClick = { picks = null }) { Text("取消") }
                        TextButton(enabled = !busy && !loading && valid.size in 1..20, onClick = {
                            run {
                                val receipt = viewModel.social<top.deepcommunity.app.data.model.HighlightReceipt> { bearer, _ ->
                                    batchHighlights(bearer, viewModel.convId, top.deepcommunity.app.data.model.HighlightBatch(valid.toList()))
                                }
                                check(receipt.added + receipt.existing == valid.size) { "服务端返回数量不一致，请刷新核对" }
                                picks = null
                            }
                        }) { Text("确认加精") }
                    }
                }
            }
            FeatheredLazyColumn(Modifier.fillMaxWidth().heightIn(max=360.dp),
                verticalArrangement=Arrangement.spacedBy(7.dp), contentPadding=PaddingValues(bottom=8.dp)) {
                items(rows,key={it.id}){ row ->
                    SocialCard {
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Text(row.author.ifBlank { row.username },Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,
                                style=MaterialTheme.typography.titleSmall)
                            Text(socialTimeLabel(row.created),style=MaterialTheme.typography.labelSmall)
                        }
                        Text(socialBody(row.content,row.kind),style=MaterialTheme.typography.bodyMedium)
                        row.highlight?.let{meta ->
                            Text(categoryLabel(meta.category)+(if(meta.reason.isBlank())"" else " · "+meta.reason),
                                color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.bodySmall)
                            if(meta.tags.isNotEmpty())Text(meta.tags.joinToString("  ·  "),style=MaterialTheme.typography.labelSmall)
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
                            if(row.id!=focus)TextButton(enabled=!busy,onClick={navigate(row.id)}){Text(if(row.replies)"展开回复" else "回复此消息")}
                            if (canManage && picks != null && !row.featured) {
                                val selected = row.id in picks.orEmpty()
                                TextButton(enabled = !busy && (selected || picks.orEmpty().intersect(eligible).size < 20), onClick = {
                                    val valid = picks.orEmpty().intersect(eligible)
                                    picks = if (selected) valid - row.id else valid + row.id
                                }) { Text(if (selected) "✓ 已选" else "选择") }
                            } else if (canManage && picks == null) {
                                TextButton(enabled = !busy && !loading, onClick = {
                                    if (!row.featured) choosing = row.id
                                    else run { viewModel.social<NotebookWriteReceipt> { bearer, _ ->
                                        unfeature(bearer, viewModel.convId, row.id)
                                    } }
                                }) { Text(if (row.featured) "移出精华" else "加精") }
                            }
                            if(group&&canManage&&row.highlight!=null)TextButton(enabled=!busy,onClick={editing=row}){Text("编辑标签")}
                        }
                    }
                }
                if(page?.previous!=null || page?.next!=null) item("pagination"){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                        TextButton(enabled=!loading&&!busy&&page?.previous!=null,onClick={cursor=page?.previous;newest=false;around=null}){Text("上一页")}
                        TextButton(enabled=!loading&&!busy&&page?.next!=null,onClick={cursor=page?.next;newest=false;around=null}){Text("下一页")}
                    }
                }
            }
            editing?.let { row ->
                SocialCard {
                    Text("编辑精华 · 修改时核对版本")
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
                        for((key,label) in highlightCategories)if(key!=null)TextButton(onClick={editCategory=key}){Text(label,color=if(editCategory==key)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)}
                    }
                    OutlinedTextField(reason,{reason=it.take(120)},Modifier.fillMaxWidth(),label={Text("精选理由")},singleLine=true)
                    OutlinedTextField(tags,{tags=it.take(40)},Modifier.fillMaxWidth(),label={Text("标签，最多三个，用顿号分隔")},singleLine=true)
                    Row{
                        TextButton(onClick={editing=null},enabled=!busy){Text("取消")}
                        TextButton(enabled=!busy,onClick={run{
                            val values=tags.split("、",",","，").map{it.trim()}.filter{it.isNotBlank()}.distinct()
                            require(values.size<=3 && values.all{it.length<=12}){"最多三个 12 字标签"}
                            viewModel.social { bearer,_ -> editHighlight(bearer,viewModel.convId,row.id,SocialHighlightEdit(editCategory,reason,values,row.highlight?.revision ?: 0)) }
                            editing=null
                        }}){Text("保存")}
                    }
                }
            }
            if(focus!=null && page?.head?.id==focus && focus !in revoked) {
                val key=focus
                val draft=drafts[key].orEmpty()
                val pending=state.queuedMessages.filter{it.strictReply && it.replyId==focus}.distinctBy{it.clientId}
                pending.take(3).forEach{ item ->
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text("待发 · "+item.content.take(60),Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                        TextButton(enabled=!state.isSending&&!busy,onClick={viewModel.retryQueued(item.clientId)}){Text("重试")}
                        TextButton(enabled=!state.isSending&&!busy,onClick={viewModel.discardQueued(item.clientId)}){Text("移除")}
                    }
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    OutlinedTextField(draft,{drafts[key]=it.take(5000)},Modifier.weight(1f),label={Text("回复讨论，不影响主聊天草稿")},maxLines=4)
                    TextButton(enabled=!busy&&!loading&&!state.isSending&&draft.isNotBlank(),onClick={run{
                        if(viewModel.sendSocialText(draft,key)){drafts[key]="";cursor=null;newest=true;around=null}
                        else kotlin.error("消息未进入待发箱，已保留草稿")
                    }}){Text("发送")}
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NativeNotebookSheet(target:ChatSocialPanel.Notebook,viewModel:ChatViewModel,state:ChatUiState,
    onDismiss:()->Unit,onDiscussion:(String,Boolean)->Unit){
    val group=state.isGroupChat
    val scope=rememberCoroutineScope()
    var tab by remember(target){mutableIntStateOf(if(target.collection!=null)1 else 0)}
    var marks by remember(target){mutableStateOf<List<NotebookMark>>(emptyList())}
    var next by remember(target){mutableStateOf<String?>(null)}
    var manager by remember(target){mutableStateOf(false)}
    var selected by remember(target){mutableStateOf(target.focus)}
    var folder by remember(target){mutableStateOf("")}
    var time by remember(target){mutableStateOf("")}
    var follow by remember(target){mutableStateOf(false)}
    var loadedEditor by remember(target){mutableStateOf(false)}
    var filter by remember(target){mutableStateOf<String?>(null)}
    var books by remember(target){mutableStateOf<List<NotebookCollection>>(emptyList())}
    var bookId by remember(target){mutableStateOf(target.collection)}
    var book by remember(target){mutableStateOf<NotebookCollectionDetail?>(null)}
    var checked by remember(target){mutableStateOf(listOfNotNull(target.focus))}
    var title by remember(target){mutableStateOf("")}
    var eventDate by remember(target){mutableStateOf("")}
    var events by remember(target){mutableStateOf<List<NotebookEvent>>(emptyList())}
    var cloud by remember(target){mutableStateOf<NotebookDraft?>(null)}
    var refresh by remember(target){mutableIntStateOf(0)}
    var loading by remember(target){mutableStateOf(true)}
    var busy by remember(target){mutableStateOf(false)}
    var error by remember(target){mutableStateOf<String?>(null)}
    var confirm by remember(target){mutableStateOf<Pair<String,()->Unit>?>(null)}
    val revoked=remember(state.viewerRecallIds,state.messages){state.viewerRecallIds+state.messages.asSequence().filter{it.isRecalled}.map{it.id}.toSet()}
    val visible=remember(state.messages,marks,revoked){
        (marks.map{NotebookMessage(it.id,it.author,it.content)}+state.messages.takeLast(60).map{NotebookMessage(it.id,it.displayName,socialBody(it.content,it.msgType))})
            .filterNot{it.id in revoked}.distinctBy{it.id}
    }
    fun edit(id:String,mark:NotebookMark?) {
        selected=id;folder=mark?.folder.orEmpty();time=socialTimeLabel(mark?.remindAt);follow=mark?.following==true
    }
    fun run(reload:Boolean=true,action:suspend ()->Unit){
        if(busy)return
        busy=true;error=null
        scope.launch {
            try{action();if(reload)refresh++}
            catch(e:CancellationException){throw e}
            catch(e:Exception){error=e.message ?: "操作未确认，请核对后重试"}
            finally{busy=false}
        }
    }
    LaunchedEffect(tab,refresh,bookId){
        loading=true;error=null
        try{
            val base=viewModel.social{bearer,kind->this.marks(bearer,kind,viewModel.convId,null,selected)}
            marks=base.items.distinctBy{it.id};next=base.next;manager=base.manager
            if(!loadedEditor)selected?.let{id->edit(id,marks.firstOrNull{it.id==id});loadedEditor=true}
            when(tab){
                1 -> { val id=bookId; if(id==null){books=viewModel.social{bearer,kind->collections(bearer,kind,viewModel.convId)}.distinctBy{it.id}}
                     else book=viewModel.social{bearer,kind->collection(bearer,kind,viewModel.convId,id)} }
                2 -> if(group)events=viewModel.social{bearer,kind->this.events(bearer,kind,viewModel.convId)}.distinctBy{it.id}
                3 -> cloud=viewModel.social{bearer,kind->draft(bearer,kind,viewModel.convId)}
            }
        }catch(e:CancellationException){throw e}
        catch(e:Exception){error=e.message ?: "会话手册暂不可读"}
        finally{loading=false}
    }
    fun saveMark(clear:Boolean){
        val id=selected ?: return
        run{
            val at=if(clear||time.isBlank())null else requireNotNull(localSocialTime(time)){"请输入本地时间：2026-12-31 18:30"}
            viewModel.social{bearer,kind->mark(bearer,kind,viewModel.convId,id,
                if(clear)NotebookMarkWrite() else NotebookMarkWrite(folder.trim().ifBlank{null},at,group&&follow))}
            selected=null;viewModel.refreshNotebookAlerts()
        }
    }
    fun confirmAction(text:String,action:()->Unit){confirm=text to action}
    GlassBottomSheet(onDismissRequest={if(!busy)onDismiss()}){
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(if(group)"群聊 · 会话手册" else "私聊 · 会话手册",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                TextButton(enabled=!busy,onClick=onDismiss){Text("关闭")}
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
                listOf("收藏与提醒","消息合集","群活动","云草稿").forEachIndexed{i,label->
                    if(i!=2||group)TextButton(enabled=!busy,onClick={tab=i;bookId=null;book=null;title=""}){
                        Text(label,color=if(tab==i)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            SheetStatus(loading||busy,error){refresh++}
            FeatheredLazyColumn(Modifier.fillMaxWidth().heightIn(max=475.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)){
                when(tab){
                    0 -> {
                        val selection=selected
                        if(selection!=null)item("editor"){
                            SocialCard{
                                Text(visible.firstOrNull{it.id==selection}?.content?.let{socialBody(it).take(200)} ?: "原消息")
                                OutlinedTextField(folder,{folder=it.take(32)},Modifier.fillMaxWidth(),singleLine=true,label={Text("收藏分类")})
                                OutlinedTextField(time,{time=it.take(16)},Modifier.fillMaxWidth(),singleLine=true,label={Text("提醒（本地时间 YYYY-MM-DD HH:mm）")})
                                if(group)Row(verticalAlignment=Alignment.CenterVertically){Checkbox(follow,{follow=it});Text("订阅讨论的新回复")}
                                Row{
                                    TextButton(enabled=!busy&&(folder.isNotBlank()||time.isNotBlank()||follow),onClick={saveMark(false)}){Text("保存")}
                                    if(marks.any{it.id==selection})TextButton(enabled=!busy,onClick={saveMark(true)}){Text("移除")}
                                    TextButton(onClick={checked=listOf(selection);tab=1},enabled=!busy){Text("合并分享")}
                                }
                            }
                        }
                        item("categories"){
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
                                TextButton(onClick={filter=null}){Text("全部")}
                                marks.mapNotNull{it.folder}.distinct().forEach{ value -> TextButton(onClick={filter=value}){Text(value)} }
                            }
                        }
                        items(marks.filter{it.id !in revoked&&(filter==null||it.folder==filter)}.distinctBy{it.id},key={"mark:"+it.id}){row->
                            SocialCard{
                                Text(row.author+" · "+(row.folder?:"未分类"),style=MaterialTheme.typography.titleSmall)
                                Text(socialBody(row.content).take(200))
                                if(row.remindAt!=null)Text("提醒 "+socialTimeLabel(row.remindAt),style=MaterialTheme.typography.bodySmall)
                                if(row.following)Text("已订阅 · ${row.unread} 条未读回复",color=MaterialTheme.colorScheme.primary)
                                Row{
                                    TextButton(enabled=!busy,onClick={edit(row.id,row)}){Text("编辑")}
                                    TextButton(enabled=!busy,onClick={onDiscussion(row.id,row.following)}){Text("查看讨论")}
                                    TextButton(enabled=!busy,onClick={checked=listOf(row.id);tab=1}){Text("合并")}
                                }
                            }
                        }
                        if(next!=null)item("more"){
                            TextButton(enabled=!busy,onClick={run(false){
                                val page=viewModel.social{bearer,kind->this.marks(bearer,kind,viewModel.convId,next,null)}
                                marks=(marks+page.items).distinctBy{it.id};next=page.next
                            }}){Text("加载更多")}
                        }
                        if(marks.isEmpty()&&selection==null&&!loading)item("empty"){Text("长按原消息，选择收藏与提醒。")}
                    }
                    1 -> if(bookId!=null){
                        book?.let{detail->
                            item("book-head"){Text(detail.title,style=MaterialTheme.typography.titleLarge)}
                            items(detail.items.filterNot{it.id in revoked}.distinctBy{it.id},key={"detail:"+it.id}){row->
                                SocialCard{Text(row.author);Text(socialBody(row.content));TextButton(onClick={onDiscussion(row.id,false)}){Text("查看讨论")}}
                            }
                            if(detail.items.isEmpty())item("unavailable"){Text("没有当前可访问的原消息。")}
                        }
                        item("back-book"){TextButton(enabled=!busy,onClick={bookId=null;book=null}){Text("返回合集")}}
                    }else{
                        item("collect-edit"){
                            SocialCard{
                                Text("选取消息 · ${checked.size}/20")
                                Text("按勾选顺序整理；撤回和不可见消息不会展示。")
                                OutlinedTextField(title,{title=it.take(40)},Modifier.fillMaxWidth(),singleLine=true,label={Text("合集标题")})
                                Row{
                                    TextButton(enabled=!busy&&checked.isNotEmpty()&&title.isNotBlank(),onClick={run{
                                        val label=title.trim();val ids=checked.toList();val key="collection:$label:${ids.joinToString(",")}:false"
                                        val id=viewModel.socialAttempts.id(key)
                                        val receipt=viewModel.social{bearer,kind->createCollection(bearer,kind,viewModel.convId,NotebookCollectionWrite(label,ids,false,id))}
                                        viewModel.socialAttempts.confirmed(key,id);checked=emptyList();title=""
                                        if(receipt.id!=null && !viewModel.sendSocialText("【消息合集】${receipt.id}"))error="合集已保存，可从列表重新分享"
                                    }}){Text("创建并分享")}
                                    if(manager&&group)TextButton(enabled=!busy&&checked.isNotEmpty()&&title.isNotBlank(),onClick={run{
                                        val label=title.trim();val ids=checked.toList();val key="collection:$label:${ids.joinToString(",")}:true"
                                        val id=viewModel.socialAttempts.id(key)
                                        viewModel.social{bearer,kind->createCollection(bearer,kind,viewModel.convId,NotebookCollectionWrite(label,ids,true,id))}
                                        viewModel.socialAttempts.confirmed(key,id);checked=emptyList();title=""
                                    }}){Text("精华专题")}
                                }
                            }
                        }
                        items(visible.take(250),key={"choose:"+it.id}){row->
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                Checkbox(checked.contains(row.id),{value->checked=if(value)(checked+row.id).distinct().take(20) else checked-row.id},
                                    enabled=!busy&&(row.id in checked||checked.size<20))
                                Text(row.author+" · "+socialBody(row.content).take(100),Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis)
                            }
                        }
                        item("my-collections"){Text("我的合集 / 群精华专题",style=MaterialTheme.typography.titleMedium)}
                        items(books,key={"collection:"+it.id}){row->
                            SocialCard{Text(row.title);if(row.topic)Text("精华专题",color=MaterialTheme.colorScheme.primary)
                                Row{
                                    TextButton(enabled=!busy,onClick={bookId=row.id}){Text("查看")}
                                    TextButton(enabled=!busy,onClick={run(false){if(!viewModel.sendSocialText("【消息合集】${row.id}"))kotlin.error("当前无法发送")}}){Text("分享")}
                                    if(row.removable)TextButton(enabled=!busy,onClick={confirmAction("删除合集后，已分享的入口将失效。"){run{viewModel.social<NotebookWriteReceipt>{bearer,kind->deleteCollection(bearer,kind,viewModel.convId,row.id)}}}}){Text("删除")}
                                }}
                        }
                    }
                    2 -> {
                        if(manager&&group)item("event-new"){SocialCard{
                            OutlinedTextField(title,{title=it.take(60)},Modifier.fillMaxWidth(),label={Text("活动名称")},singleLine=true)
                            OutlinedTextField(eventDate,{eventDate=it.take(16)},Modifier.fillMaxWidth(),label={Text("开始（本地 YYYY-MM-DD HH:mm）")},singleLine=true)
                            TextButton(enabled=!busy&&title.isNotBlank()&&eventDate.isNotBlank(),onClick={run{
                                val starts=requireNotNull(localSocialTime(eventDate)){"时间格式无效"}
                                val label=title.trim();val key="event:$label:$starts";val id=viewModel.socialAttempts.id(key)
                                viewModel.social{bearer,kind->createEvent(bearer,kind,viewModel.convId,NotebookEventWrite(label,starts,id))}
                                viewModel.socialAttempts.confirmed(key,id);title="";eventDate=""
                            }}){Text("发布活动")}
                        }}
                        items(events,key={"event:"+it.id}){row->SocialCard{
                            Text(row.title,style=MaterialTheme.typography.titleMedium)
                            Text(socialTimeLabel(row.startsAt)+" · ${row.participants} 人报名")
                            Row{
                                TextButton(enabled=!busy,onClick={run{viewModel.social<NotebookWriteReceipt>{bearer,kind->signup(bearer,kind,viewModel.convId,row.id,!row.joined)}}}){Text(if(row.joined)"退出报名" else "报名")}
                                if(row.removable)TextButton(enabled=!busy,onClick={confirmAction("确定取消此次活动？"){run{viewModel.social<NotebookWriteReceipt>{bearer,kind->deleteEvent(bearer,kind,viewModel.convId,row.id)}}}}){Text("取消活动")}
                            }
                        }}
                        if(events.isEmpty()&&!loading)item("no-events"){Text("暂无活动")}
                    }
                    3 -> cloud?.let{remote->item("draft"){
                        SocialCard{
                            Text("本机文字草稿",style=MaterialTheme.typography.titleSmall)
                            Text(state.inputText.ifBlank{"空草稿"})
                            Text("云端文字草稿",style=MaterialTheme.typography.titleSmall)
                            Text(remote.body.ifBlank{"空草稿"})
                            Text("只同步本会话的文字；图片及引用仍留在本机。",style=MaterialTheme.typography.bodySmall)
                            TextButton(enabled=!busy&&state.inputText.isNotBlank()&&state.inputText!=remote.body,onClick={
                                val local=state.inputText
                                confirmAction("使用本机文字覆盖当前云端草稿？"){run{
                                    viewModel.social<NotebookWriteReceipt>{bearer,kind->sync(bearer,kind,viewModel.convId,NotebookDraft(local,remote.revision))}
                                }}
                            }){Text("同步本机到云端")}
                            TextButton(enabled=!busy&&remote.body.isNotBlank()&&state.inputText!=remote.body,onClick={
                                confirmAction("使用云端文字覆盖当前本机草稿？"){viewModel.onInputTextChange(remote.body);onDismiss()}
                            }){Text("采用云端文字")}
                            TextButton(enabled=!busy&&remote.body.isNotBlank(),onClick={
                                confirmAction("清空云端文字草稿？"){run{viewModel.social<NotebookWriteReceipt>{bearer,kind->sync(bearer,kind,viewModel.convId,NotebookDraft("",remote.revision))}}}
                            }){Text("清空云端")}
                        }
                    }}
                }
            }
        }
    }
    confirm?.let{(label,action)->DeepConfirmDialog(title="确认操作",message=label,confirmText="确认",onConfirm={confirm=null;action()},onDismissRequest={confirm=null})}
}
