package top.deepcommunity.app.ui.chat

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlyphIcon
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.theme.DeepMotion

/** Only animate newly observed live arrivals, never an old row made visible again. */
internal class ReplyArrivalMemory(initial: Set<String>, private val clock: () -> Long = SystemClock::elapsedRealtime) {
    private val seen = LinkedHashSet<String>().apply { addAll(initial) }
    private val claimed = HashSet<String>()
    private var eligible by mutableStateOf<Map<String, Long>>(emptyMap())
    fun observe(ids: Set<String>, enabled: Boolean) {
        val now = clock()
        val new = ids.filter(seen::add)
        if (seen.size > 256) {
            val remove = seen.take(seen.size-256)
            seen.removeAll(remove.toSet())
            claimed.removeAll(remove.toSet())
        }
        eligible = if (!enabled || new.size > 5) emptyMap() else
            eligible.filter { (id, time) -> id in ids && now - time < 950L } + new.associateWith { now }
    }
    fun shouldPlay(id: String): Boolean = eligible[id]?.let { clock() - it < 950L } == true
    fun alreadyPlayed(id: String) = id in claimed
    fun claim(id: String) { claimed += id }
}

/** No animation drives row height, placement, keyboard or the message timeline. */
@Composable
internal fun rememberReplyArrivalModifier(id: String, fresh: Boolean, mine: Boolean, memory: ReplyArrivalMemory): Modifier {
    if (!fresh) return Modifier
    val play = remember(id, memory) { !memory.alreadyPlayed(id) }
    if (!play) return Modifier
    val ink = remember(id) { Animatable(0f) }
    LaunchedEffect(id) {
        memory.claim(id)
        ink.animateTo(1f, tween(265, easing = DeepMotion.glide))
    }
    return Modifier.graphicsLayer {
        val rest = 1f - ink.value
        alpha = 1f - .42f * rest
        scaleX = 1f - .055f * rest
        scaleY = 1f - .11f * rest
        translationY = 5.dp.toPx() * rest
        transformOrigin = TransformOrigin(if (mine) 1f else 0f, .88f)
    }
}

@Composable
internal fun ReplyFocusPanel(name: String, avatar: String?, preview: String, mine: Boolean, modifier: Modifier, close: () -> Unit) {
    val ink = remember { Animatable(0f) }
    LaunchedEffect(Unit) { ink.animateTo(1f, tween(190, easing = DeepMotion.glide)) }
    val latestClose by rememberUpdatedState(close)
    val colors = MaterialTheme.colorScheme
    Box(modifier) {
        Box(Modifier.fillMaxSize()
            .graphicsLayer { alpha = ink.value }
            .background(colors.surface.copy(alpha = .76f))
            .pointerInput(Unit) { detectTapGestures(onTap = { latestClose() }) })
        Column(Modifier.align(Alignment.TopCenter).padding(top = 18.dp).graphicsLayer {
            alpha = ink.value
            translationY = -9.dp.toPx() * (1f - ink.value)
        }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            UserAvatar(avatar, name, size = 48.dp)
            Text(name, Modifier.widthIn(max = 205.dp)
                .background(colors.surfaceContainerHigh, RoundedCornerShape(15.dp))
                .padding(horizontal = 13.dp, vertical = 7.dp),
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (preview.isNotBlank()) {
            val side = if (mine) Alignment.BottomEnd else Alignment.BottomStart
            Text(preview, Modifier.align(side).padding(horizontal = 18.dp, vertical = 12.dp)
                .fillMaxWidth(.72f).widthIn(max = 360.dp)
                .graphicsLayer { alpha = ink.value; translationY = (1f - ink.value) * 6.dp.toPx() }
                .background(if (mine) colors.primaryContainer else colors.surfaceContainerHigh, RoundedCornerShape(19.dp))
                .padding(horizontal = 14.dp, vertical = 9.dp),
                maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
                color = if (mine) colors.onPrimaryContainer else colors.onSurface)
        }
        GlassIconButton(onClick = close, modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 9.dp)) {
            GlyphIcon(Icons.Default.Close, "退出专注回复", Modifier.size(20.dp), LocalContentColor.current)
        }
    }
}

internal fun replyTransferRect(from: Rect, to: Rect, progress: Float): Rect {
    fun blend(a: Float,b: Float) = a+(b-a)*progress.coerceIn(0f,1f)
    return Rect(blend(from.left,to.left),blend(from.top,to.top),blend(from.right,to.right),blend(from.bottom,to.bottom))
}

@Composable
internal fun ReplyTransferLayer(epoch: Int, origin: Rect?, destination: Rect?, modifier: Modifier) {
    if (origin == null || origin.width < 6f || origin.height < 6f) return
    val p = remember(epoch) { Animatable(0f) }
    var target by remember(epoch) { mutableStateOf<Rect?>(null) }
    val latest by rememberUpdatedState(destination)
    var offset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(epoch) {
        repeat(8) {
            if (target == null) {
                target = latest
                if (target == null) delay(16)
            }
        }
        if (target != null) p.animateTo(1f, tween(235, easing = DeepMotion.glide))
    }
    val fill = MaterialTheme.colorScheme.primaryContainer
    val edge = MaterialTheme.colorScheme.primary
    Canvas(modifier.onGloballyPositioned { offset = it.boundsInRoot().topLeft }
        .semantics { hideFromAccessibility() }) {
        val end = target ?: return@Canvas
        val progress = p.value
        if (progress >= .999f) return@Canvas
        val shown = replyTransferRect(origin,end,progress)
        val left = shown.topLeft-offset
        val size = Size(shown.width,shown.height)
        val radius = CornerRadius(minOf(shown.height*.38f,17.dp.toPx()))
        val fade = 1f-progress
        drawRoundRect(fill,topLeft=left,size=size,cornerRadius=radius,alpha=.81f*fade)
        drawRoundRect(edge,topLeft=left,size=size,cornerRadius=radius,alpha=.45f*fade,
            style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
    }
}
