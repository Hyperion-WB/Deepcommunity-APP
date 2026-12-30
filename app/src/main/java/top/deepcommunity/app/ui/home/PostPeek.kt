package top.deepcommunity.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import top.deepcommunity.app.ui.navigation.LocalTabletWindow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import top.deepcommunity.app.core.media.rememberSessionArtwork
import kotlinx.coroutines.flow.first
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.GlyphIcon
import top.deepcommunity.app.core.designsystem.component.glassFaceLighting
import top.deepcommunity.app.core.designsystem.component.glassDepthEdges
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.data.model.PostItemDto

internal enum class PostPeekAction { Keep, Open, Close }

internal fun finishPostPeekDrag(verticalDp: Float, horizontalDp: Float): PostPeekAction {
    if (!verticalDp.isFinite() || !horizontalDp.isFinite() ||
        kotlin.math.abs(verticalDp) < kotlin.math.abs(horizontalDp) * 1.2f) return PostPeekAction.Keep
    return when {
        verticalDp <= -66f -> PostPeekAction.Open
        verticalDp >= 66f -> PostPeekAction.Close
        else -> PostPeekAction.Keep
    }
}

private val paragraphBreak = Regex("\\n[ \\t]*\\n")
private val markdownMedia = Regex("(!?\\[([^]\\n]{0,160})]\\([^()\\n]{1,800}\\))")
private val markdownLine = Regex("(?m)^[ \\t]{0,3}(?:#{1,6}[ \\t]+|>[ \\t]?|[-*+][ \\t]+)")
private val peekWhitespace = Regex("\\s+")
private val peekRawUrl = Regex("(?i)(?:https?://|ftp://|www\\.)[\\x21-\\x7e]+")
private val htmlBreak = Regex("(?i)</(?:p|div|h[1-6]|li|blockquote)>|<br\\s*/?>")

/** Uses only the already-authorized feed/collection payload; no detail request,
 * read receipt, visit count, reward, or preflight navigation. */
internal fun postPeekExcerpt(post: PostItemDto): String {
    val limit = 118
    val paragraphs = sequenceOf(post.summary, post.contentMd, post.contentHtml, post.matchSnippet)
        .filterNotNull().filter(String::isNotBlank)
        .map { HtmlCompatPlain.parse(it.take(5_000)).split(paragraphBreak)
            .map { part -> part.replace(peekRawUrl, "").replace(peekWhitespace, " ").trim() }.filter(String::isNotEmpty) }
        .firstOrNull { it.isNotEmpty() }.orEmpty()
    val lead = paragraphs.firstOrNull() ?: return ""
    val length = lead.codePointCount(0, lead.length)
    val end = lead.offsetByCodePoints(0, minOf(length, limit))
    val bounded = lead.substring(0, end).trimEnd()
    return if (paragraphs.size > 1 || length > limit) bounded.trimEnd('…') + "…" else bounded
}

// Android's parser decodes entities; explicitly exclude media and script/style body
// before reading plain text. This text is never rendered in a WebView.
private object HtmlCompatPlain {
    private val unsafeBlocks = Regex("(?is)<(script|style|iframe|video|audio)\\b[^>]*>.*?(?:</\\1\\s*>|$)")
    private val htmlTag = Regex("<[^>]*>")
    private val entity = Regex("&(?:amp|lt|gt|quot|apos|nbsp|#(?:x[0-9a-fA-F]{1,6}|[0-9]{1,7}));")
    fun parse(raw: String): String {
        return entity.replace(raw.replace(unsafeBlocks, "").replace(htmlBreak, "\n\n").replace(htmlTag, "")
            .replace(markdownMedia) { if (it.value.startsWith("!")) "" else it.groupValues[2] }
            .replace(markdownLine, "").replace("**", "").replace("\u00a0", " ")) { match ->
            when (val code = match.value) {
                "&amp;" -> "&"; "&lt;" -> "<"; "&gt;" -> ">"; "&quot;" -> "\""; "&apos;" -> "'"; "&nbsp;" -> " "
                else -> {
                    val part = code.removePrefix("&#").removeSuffix(";")
                    val id = if (part.startsWith("x")) part.drop(1).toIntOrNull(16) else part.toIntOrNull()
                    id?.takeIf { it in 32..0x10ffff && it !in 0xd800..0xdfff }
                        ?.let { String(Character.toChars(it)) } ?: ""
                }
            }
        }
    }
}

internal fun postPeekCover(post: PostItemDto): String? {
    val ref = post.imageUrls?.firstOrNull { it.isNotBlank() }
        ?: post.coverImage?.takeIf { it.isNotBlank() } ?: post.displayImage?.takeIf { it.isNotBlank() }
    val path = ref?.trim() ?: return null
    return when {
        path.startsWith("https://", ignoreCase = true) || path.startsWith("http://", ignoreCase = true) -> path
        path.startsWith("//") || ':' in path.substringBefore('/') -> null
        else -> Constants.BASE_URL.trimEnd('/') + "/" + path.trimStart('/')
    }
}

internal class PostPeekSelection(val post: PostItemDto, val source: Rect?, val home: Boolean)

@Stable
internal class PostPeekController {
    var selection by mutableStateOf<PostPeekSelection?>(null)
        private set
    var last by mutableStateOf<PostPeekSelection?>(null)
        private set
    var dy by mutableFloatStateOf(0f)
        private set
    private var dx = 0f

    fun start(post: PostItemDto, source: Rect?, home: Boolean) {
        if (selection != null || post.id.isBlank()) return
        dx = 0f
        dy = 0f
        val next = PostPeekSelection(post, source, home)
        last = next
        selection = next
    }

    fun drag(offset: Offset) {
        dx += offset.x
        dy += offset.y
    }

    fun finish(density: Float): PostPeekAction {
        val action = finishPostPeekDrag(dy / density, dx / density)
        recenter()
        return action
    }

    fun recenter() { dx = 0f; dy = 0f }

    fun close() {
        selection = null
        recenter()
    }

    fun clear() { close(); last = null }
}

internal class PostPeekHost(val controller: PostPeekController, val open: (PostPeekSelection) -> Unit)
internal val LocalPostPeek = staticCompositionLocalOf<PostPeekHost?> { null }

@Composable
internal fun Modifier.postPeekSource(post: PostItemDto, home: Boolean): Modifier {
    val host = LocalPostPeek.current ?: return this
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    val current = rememberUpdatedState(post)
    val rect = remember(post.id) { mutableStateOf<Rect?>(null) }
    fun show() {
        if (host.controller.selection == null) {
            host.controller.start(current.value, rect.value, home)
            haptic.givePulse(Pulse.Selection)
        }
    }
    fun ownSelection() = host.controller.selection?.takeIf { it.post.id == post.id && it.home == home }
    return onGloballyPositioned { rect.value = it.boundsInWindow() }
        .semantics { onLongClick(label = "预览帖子") { show(); true } }
        .pointerInput(post.id, host, density) {
            detectDragGesturesAfterLongPress(
                onDragStart = { show() },
                onDrag = { _, amount -> if (ownSelection() != null) host.controller.drag(amount) },
                onDragCancel = { if (ownSelection() != null) host.controller.recenter() },
                onDragEnd = {
                    ownSelection()?.let { selection ->
                        when (host.controller.finish(density)) {
                            PostPeekAction.Open -> host.open(selection)
                            PostPeekAction.Close -> host.controller.close()
                            PostPeekAction.Keep -> Unit
                        }
                    }
                },
            )
        }
}

/** Geometry belongs to an untransformed parent. Do not reveal a fallback frame
 * before its first real measurement, or the card jumps from the center. */
internal fun peekGeometryReady(bounds: Rect?): Boolean = bounds != null &&
    bounds.left.isFinite() && bounds.top.isFinite() && bounds.right.isFinite() && bounds.bottom.isFinite() &&
    bounds.width.isFinite() && bounds.height.isFinite() && bounds.width >= 1f && bounds.height >= 1f

internal data class PostPeekLiftPose(val scale: Float, val x: Float, val y: Float, val alpha: Float)

/** Uniform scaling preserves the typography and rounded corners even when the
 * source was a very wide feed item. Both directions use the same geometry. */
internal fun postPeekLiftPose(
    source: Rect?, panel: Rect?, progress: Float, animate: Boolean,
    dragPx: Float = 0f, fallbackTravelPx: Float = 0f
): PostPeekLiftPose {
    val phase = progress.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
    if (!peekGeometryReady(panel)) return PostPeekLiftPose(1f, 0f, 0f, 0f)
    val drag = dragPx.takeIf(Float::isFinite) ?: 0f
    if (!animate) return PostPeekLiftPose(1f, 0f, drag, phase)
    val anchor = source?.takeIf { peekGeometryReady(it) && it.width >= 32f && it.height >= 24f }
    val end = requireNotNull(panel)
    val startScale = anchor?.let { minOf(it.width / end.width, it.height / end.height).coerceIn(.69f, .96f) } ?: .94f
    val rest = 1f - phase
    val startX = anchor?.let { it.center.x - end.center.x } ?: 0f
    val startY = anchor?.let { it.center.y - end.center.y } ?: fallbackTravelPx
    val alpha = phase * phase * (3f - 2f * phase)
    return PostPeekLiftPose(1f + (startScale - 1f) * rest, startX * rest,
        startY * rest + drag, alpha)
}

@Composable
internal fun PostPeekOverlay(host: PostPeekHost) {
    val peek = host.controller.last ?: return
    // A new selection may start while the previous one is settling out. Its
    // animation and measured bounds must never inherit the old selection.
    key(peek) { PostPeekPanel(host, peek) }
}

@Composable
private fun PostPeekPanel(host: PostPeekHost, peek: PostPeekSelection) {
    val controller = host.controller
    val active = controller.selection === peek
    val motion = rememberThemeMotionAllowed()
    var panel by remember { mutableStateOf<Rect?>(null) }
    val geometryReady = peekGeometryReady(panel)
    val tablet = LocalTabletWindow.current.medium
    val progress = animateFloatAsState(if (active && geometryReady) 1f else 0f,
        if (motion) tween(if (active) DeepMotion.peekInMillis else DeepMotion.peekOutMillis,
            easing = if (active) DeepMotion.modalLift else DeepMotion.modalSettle) else snap(),
        label = "post-peek-lift")
    val density = LocalDensity.current.density
    val friction = animateFloatAsState((controller.dy * .43f).coerceIn(-104.dp.toPx(density), 104.dp.toPx(density)),
        if (controller.dy == 0f && motion) tween(235, easing = DeepMotion.modalSettle) else snap(), label = "post-peek-drag")
    BackHandler(enabled = active) { controller.close() }
    LaunchedEffect(active, peek) {
        if (!active) {
            snapshotFlow { progress.value }.first { it <= .001f }
            if (controller.last === peek && controller.selection == null) controller.clear()
        }
    }
    Box(Modifier.fillMaxSize()) {
        val backdropTap = remember { MutableInteractionSource() }
        val dark = DeepTheme.extended.dark
        val colors = MaterialTheme.colorScheme
        // Cached gradients add a softly defocused center and a quiet edge.
        // No live feed capture, per-frame blur, or separate bitmap allocation.
        Box(Modifier.matchParentSize().graphicsLayer {
                alpha = if (geometryReady) progress.value else 0f
            }
            .drawWithCache {
                val edge = if (dark) .58f else .36f
                val center = if (dark) .42f else .22f
                val veil = Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = edge),
                    .31f to Color.Black.copy(alpha = center),
                    .69f to Color.Black.copy(alpha = center),
                    1f to Color.Black.copy(alpha = edge),
                    endY = size.height.coerceAtLeast(1f)
                )
                val haze = Brush.radialGradient(
                    listOf(colors.surface.copy(alpha = if (dark) .12f else .18f), Color.Transparent),
                    center = Offset(size.width * .50f, size.height * .46f),
                    radius = maxOf(size.width, size.height) * .64f + 1f
                )
                onDrawBehind { drawRect(veil); drawRect(haze) }
            }
            .clickable(backdropTap, null, enabled = active, onClickLabel = "关闭帖子预览") { controller.close() })
        val dragState = rememberDraggableState { value -> controller.drag(Offset(0f, value)) }
        val stop: (Float) -> Unit = {
            if (active) when (controller.finish(density)) {
                PostPeekAction.Open -> host.open(peek)
                PostPeekAction.Close -> controller.close()
                PostPeekAction.Keep -> Unit
            }
        }
        val p = peek.post
        val cover = remember(p) { postPeekCover(p) }
        val excerpt = remember(p) { postPeekExcerpt(p) }
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding(),
            contentAlignment = Alignment.Center) {
            val compressed = maxHeight < 345.dp
            val showCover = cover != null && maxWidth >= 278.dp && !compressed
            Box(Modifier.widthIn(max = if (tablet) 560.dp else 444.dp).fillMaxWidth()
                // Include space for the shadow in the translucent graphics layer;
                // otherwise its outline clips and pops in at the final frame.
                // Measure only the untransformed parent, then inset to the card.
                .onGloballyPositioned { next ->
                    val bounds = next.boundsInWindow()
                    val horizontal = 24.dp.toPx(density)
                    val vertical = 18.dp.toPx(density)
                    panel = Rect(bounds.left + horizontal, bounds.top + vertical,
                        bounds.right - horizontal, bounds.bottom - vertical).takeIf(::peekGeometryReady)
                }) {
                Box(Modifier.fillMaxWidth().graphicsLayer {
                    val pose = postPeekLiftPose(peek.source, panel, progress.value, motion,
                        friction.value, fallbackTravelPx = 16.dp.toPx())
                    scaleX = pose.scale
                    scaleY = pose.scale
                    translationX = pose.x
                    translationY = pose.y
                    alpha = pose.alpha
                }.padding(horizontal = 24.dp, vertical = 18.dp)) {
                    GlassBox(
                        modifier = Modifier.fillMaxWidth().semantics { paneTitle = "帖子预览" }
                            // Claim touches within the panel, without consuming its child gestures.
                            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
                        shape = DeepCorners.Panel, elevation = 18.dp,
                        // Dense text stays legible; the soft lighting and beveled rim
                        // create the transparency cue instead of a washed-out face.
                        backgroundColor = colors.surface.copy(alpha = if (dark) .94f else .93f),
                    ) {
                        Column(Modifier.fillMaxWidth().glassFaceLighting(GlassPlane.Panel, dark, opticalGain = .40f)
                            .glassDepthEdges(dark, refracted = false, corner = DeepCorners.PanelRadius, tension = { 0f })) {
                            Row(Modifier.fillMaxWidth().draggable(dragState, Orientation.Vertical, enabled = active,
                                onDragStopped = { stop(it) }).padding(start = 20.dp, end = 8.dp, top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("快速预览", Modifier.weight(1f), color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                GlassIconButton(onClick = controller::close) { GlyphIcon(Icons.Default.Close, "关闭预览") }
                            }
                            Column(Modifier.weight(1f, fill = false).padding(start = 20.dp, end = 20.dp, bottom = 19.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(13.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(p.title, style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(p.authorNickname ?: p.authorUsername ?: p.author?.nickname ?: "居民",
                                            color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (showCover && cover != null) {
                                        AsyncImage(rememberSessionArtwork(cover), null, Modifier.size(width = 74.dp, height = 60.dp)
                                            .clip(DeepCorners.Media).background(colors.surfaceVariant),
                                            contentScale = ContentScale.Crop)
                                    }
                                }
                                Text(excerpt.ifBlank { "暂无文字节选，可打开查看。" },
                                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                                    maxLines = if (compressed) 2 else 3, overflow = TextOverflow.Ellipsis)
                            }
                            HorizontalDivider(color = colors.outlineVariant.copy(alpha = .48f), modifier = Modifier.padding(horizontal = 20.dp))
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                    .clickable(enabled = active, role = Role.Button,
                                        onClick = { if (active) host.open(peek) })
                                    .padding(horizontal = 20.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("打开全文", Modifier.weight(1f), color = colors.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelLarge)
                                GlyphIcon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(17.dp),
                                    tint = colors.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.unit.Dp.toPx(density: Float) = value * density
