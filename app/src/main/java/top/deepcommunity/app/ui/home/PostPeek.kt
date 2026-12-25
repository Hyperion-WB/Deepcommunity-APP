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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.GlyphIcon
import top.deepcommunity.app.core.designsystem.component.glassFaceLighting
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

internal data class PostPeekSelection(val post: PostItemDto, val source: Rect?, val home: Boolean)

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

@Composable
internal fun PostPeekOverlay(host: PostPeekHost) {
    val controller = host.controller
    val peek = controller.last ?: return
    val active = controller.selection != null
    val motion = rememberThemeMotionAllowed()
    val progress by animateFloatAsState(if (active) 1f else 0f,
        if (motion) tween(if (active) 315 else 205, easing = DeepMotion.glide) else snap(),
        label = "post-peek-lift")
    val density = LocalDensity.current.density
    val friction by animateFloatAsState((controller.dy * .43f).coerceIn(-104.dp.toPx(density), 104.dp.toPx(density)),
        if (controller.dy == 0f && motion) tween(180, easing = DeepMotion.glide) else snap(), label = "post-peek-drag")
    BackHandler(enabled = active) { controller.close() }
    val source = peek.source?.takeIf { it.width >= 32f && it.height >= 24f }
    LaunchedEffect(active, progress >= .999f, progress <= .001f) {
        if (!active && progress <= .001f && controller.last === peek) controller.clear()
    }
    if (!active && progress <= .001f) return
    Box(Modifier.fillMaxSize()) {
        val backdropTap = remember { MutableInteractionSource() }
        val darkBackdrop = DeepTheme.extended.dark
        // A soft vignette anchors the preview without sampling or re-blurring
        // the moving feed. The single existing layer controls its reveal.
        val backdrop = remember(darkBackdrop) {
            val edge = if (darkBackdrop) .52f else .34f
            val center = if (darkBackdrop) .38f else .20f
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = edge),
                .28f to Color.Black.copy(alpha = center),
                .72f to Color.Black.copy(alpha = center),
                1f to Color.Black.copy(alpha = edge),
            )
        }
        Box(Modifier.matchParentSize().graphicsLayer { alpha = progress }
            .background(backdrop)
            .clickable(backdropTap, null, onClickLabel = "关闭帖子预览") { controller.close() })
        var panel by remember { mutableStateOf<Rect?>(null) }
        var frame by remember { mutableStateOf<Rect?>(null) }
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
        val colors = MaterialTheme.colorScheme
        val dark = DeepTheme.extended.dark
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp)
            .onGloballyPositioned { frame = it.boundsInWindow() }, contentAlignment = Alignment.Center) {
            val compressed = maxHeight < 315.dp
            val showCover = cover != null && maxWidth >= 230.dp && !compressed
            Box(Modifier.widthIn(max = 396.dp).fillMaxWidth().offset {
                val position = frame
                val anchor = source
                val height = panel?.height ?: 0f
                val shift = if (position != null && anchor != null && height > 0f) {
                    val available = ((position.height - height) / 2f).coerceIn(0f, 68.dp.toPx())
                    ((anchor.center.y - position.center.y) * .36f).coerceIn(-available, available)
                } else 0f
                IntOffset(0, shift.toInt())
            }.onGloballyPositioned { panel = it.boundsInWindow() }) {
                GlassBox(
                    modifier = Modifier.fillMaxWidth().graphicsLayer {
                        val start = source
                        val end = panel
                        if (start != null && end != null && motion) {
                            val from = 1f - progress
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = 1f + ((start.width / end.width.coerceAtLeast(1f)).coerceIn(.45f, 1.15f) - 1f) * from
                            scaleY = 1f + ((start.height / end.height.coerceAtLeast(1f)).coerceIn(.40f, 1.15f) - 1f) * from
                            translationX = (start.left - end.left) * from
                            translationY = (start.top - end.top) * from + friction
                        } else translationY = friction
                        alpha = (progress * 2.5f).coerceIn(0f, 1f)
                    }.semantics { paneTitle = "帖子预览" }
                        // Claim touches within the panel, without consuming its child gestures.
                        .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
                    shape = DeepCorners.Card, elevation = 18.dp,
                    // This is a brief excerpt, not the near-opaque full reading surface.
                    backgroundColor = colors.surface.copy(alpha = if (dark) .95f else .93f),
                ) {
                    Column(Modifier.fillMaxWidth().glassFaceLighting(GlassPlane.Panel, dark, opticalGain = .54f)) {
                        Row(Modifier.fillMaxWidth().draggable(dragState, Orientation.Vertical, enabled = active,
                            onDragStopped = { stop(it) }).padding(start = 18.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("快速预览", Modifier.weight(1f), color = colors.primary,
                                style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            GlassIconButton(onClick = controller::close) { GlyphIcon(Icons.Default.Close, "关闭预览") }
                        }
                        Column(Modifier.weight(1f, fill = false).padding(start = 18.dp, end = 18.dp, bottom = 15.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(p.title, style = MaterialTheme.typography.titleMedium,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(p.authorNickname ?: p.authorUsername ?: p.author?.nickname ?: "居民",
                                        color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (showCover) {
                                    AsyncImage(cover, null, Modifier.size(width = 72.dp, height = 57.dp)
                                        .clip(DeepCorners.Media).background(colors.surfaceVariant),
                                        contentScale = ContentScale.Crop)
                                }
                            }
                            Text(excerpt.ifBlank { "暂无文字节选，可打开查看。" },
                                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                                maxLines = if (compressed) 2 else 3, overflow = TextOverflow.Ellipsis)
                        }
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = .65f), modifier = Modifier.padding(horizontal = 17.dp))
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clickable(enabled = active, role = Role.Button,
                                    onClick = { if (active) host.open(peek) })
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("打开全文", Modifier.weight(1f), color = colors.primary,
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

private fun androidx.compose.ui.unit.Dp.toPx(density: Float) = value * density
