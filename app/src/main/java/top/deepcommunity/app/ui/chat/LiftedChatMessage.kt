package top.deepcommunity.app.ui.chat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import top.deepcommunity.app.core.designsystem.component.MicroIcon
import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal class LiftedChatAction(val label: String, val icon: ImageVector, val destructive: Boolean = false, val action: () -> Unit)
internal class LiftedChatMessage(val bounds: Rect, val snapshot: ImageBitmap, val isMe: Boolean,
    val quick: List<LiftedChatAction>, val extra: List<LiftedChatAction>,
    val bubbleShape: Shape? = RoundedCornerShape(16.dp))

internal fun liftedTrayPlacement(top: Float, bottom: Float, height: Float, row: Float, gap: Float, edge: Float, showExtra: Boolean): Pair<Float, Float?> {
    val ceiling = (height - row - edge).coerceAtLeast(edge)
    fun fit(y: Float) = y.coerceIn(edge, ceiling)
    val high = top - row - gap
    val low = bottom + gap
    if (!showExtra) return fit(if (low <= ceiling) low else high) to null
    if (high >= edge && low <= ceiling) return high to low
    val total = 2 * row + gap
    val cap = (height - total - edge).coerceAtLeast(edge)
    val start = (if (high >= edge && low > ceiling) high - row - gap else low).coerceIn(edge, cap)
    return fit(start) to fit(start + row + gap)
}

@Composable
internal fun LiftedChatMessageOverlay(item: LiftedChatMessage, onDismiss: () -> Unit) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val motion = remember(item) { Animatable(0f) }
    var closing by remember(item) { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Unspecified) }
    LaunchedEffect(item) { motion.animateTo(1f,tween(175,easing=DeepMotion.glide)) }
    fun finish(next: (() -> Unit)? = null) {
        if (closing) return
        closing = true
        scope.launch {
            motion.animateTo(0f,tween(if(next == null) 135 else 95,easing=DeepMotion.glide))
            onDismiss()
            next?.invoke()
        }
    }
    BackHandler(onBack = { finish() })
    BoxWithConstraints(Modifier.fillMaxSize().zIndex(8f).onGloballyPositioned { origin = it.positionInRoot() }) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = motion.value }
            .background(Color.Black.copy(alpha = .38f)).clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClickLabel = "关闭消息操作", onClick = { finish() }))
        if (origin != Offset.Unspecified) {
            val vw = constraints.maxWidth.toFloat(); val vh = constraints.maxHeight.toFloat()
            val edge = with(density) { 10.dp.toPx() }; val gap = with(density) { 5.dp.toPx() }
            val row = with(density) { 52.dp.toPx() }
            val anchor = item.bounds.translate(-origin)
            val (a,b) = liftedTrayPlacement(anchor.top,anchor.bottom,vh,row,gap,edge,item.extra.isNotEmpty())
            Image(item.snapshot, null, Modifier.offset { IntOffset(anchor.left.roundToInt(), anchor.top.roundToInt()) }
                .requiredSize(with(density) { anchor.width.toDp() }, with(density) { anchor.height.toDp() })
                .graphicsLayer {
                    val lift = motion.value
                    item.bubbleShape?.let { bubble ->
                        shape = bubble
                        clip = true
                        shadowElevation = 2.dp.toPx() * lift
                    }
                }, contentScale = ContentScale.FillBounds)
            @Composable fun Tray(actions: List<LiftedChatAction>, y: Float) {
                if (actions.isEmpty()) return
                val cell = with(density) { minOf(72.dp.toPx(),(vw-2*edge).coerceAtLeast(1f)/actions.size) }
                val rowWidth = cell * actions.size
                val x = (if (item.isMe) anchor.right-rowWidth else anchor.left).coerceIn(edge,(vw-rowWidth-edge).coerceAtLeast(edge))
                Surface(Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .graphicsLayer { alpha = motion.value; translationY = (if (y < anchor.top) gap else -gap) * .55f * (1f - motion.value) }
                    .semantics { paneTitle = "消息操作" }, shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        actions.forEach { action ->
                            val source = remember { MutableInteractionSource() }
                            val pressure = rememberMicroIconPress(source, !closing)
                            val ink = if (action.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            Column(Modifier.width(with(density){cell.toDp()}).height(52.dp)
                                .clickable(interactionSource=source, indication=null, enabled=!closing) { finish(action.action) },
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                MicroIcon(action.icon,null,Modifier.size(18.dp),ink,pressure)
                                Text(action.label,color=ink,style=MaterialTheme.typography.labelSmall,maxLines=1)
                            }
                        }
                    }
                }
            }
            Tray(item.quick,a)
            if (b != null) Tray(item.extra,b)
        }
    }
}
