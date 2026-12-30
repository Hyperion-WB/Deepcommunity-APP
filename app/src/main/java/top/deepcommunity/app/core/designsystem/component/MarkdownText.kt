package top.deepcommunity.app.core.designsystem.component

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.HorizontalDivider
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import top.deepcommunity.app.core.navigation.LocalExternalLinks
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.CachePolicy
import top.deepcommunity.app.core.media.sessionMedia
import top.deepcommunity.app.core.media.artworkThumbnailUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.deepcommunity.app.core.designsystem.theme.CodeBackground
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** Key by source, not by post: likes, polls and comment changes must not reparse a chapter. */
@Composable
internal fun rememberArticleBlocks(
    markdown: String?, html: String? = null, type: String? = null
): List<ArticleBlock>? = key(markdown, html, type) {
    produceState<List<ArticleBlock>?>(null) {
        value = withContext(Dispatchers.Default) { ArticleParser.parse(markdown, html, type) }
    }.value
}

@Composable
fun MarkdownContent(
    markdown: String,
    modifier: Modifier = Modifier,
    contentType: String? = null
) {
    var preview by remember(markdown) { mutableStateOf<String?>(null) }
    val blocks = rememberArticleBlocks(markdown, type = contentType)
    Column(modifier.fillMaxWidth()) {
        if (blocks == null) Spacer(Modifier.height(24.dp))
        else blocks.forEach { block -> ArticleBlockView(block) { preview = it } }
    }
    if (preview != null) ImageViewerDialog(imageUrl = preview, cacheSessionMedia = true, onDismissRequest = { preview = null })
}

internal data class ArticleReadingTypography(val fontSizeSp: Int, val lineSpacing: Float)

@Composable
internal fun ArticleBlockView(
    block: ArticleBlock,
    modifier: Modifier = Modifier,
    reading: ArticleReadingTypography? = null,
    onImageClick: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val inset = (block.listDepth - 1).coerceIn(0, 4) * 12
    val quote = if (block.quoteDepth == 0) Modifier else Modifier
        .padding(start = (block.quoteDepth - 1).coerceAtMost(4).times(8).dp)
        .background(colors.primary.copy(alpha = .055f))
        .drawBehind { drawLine(colors.primary, Offset.Zero, Offset(0f, size.height), 4.dp.toPx()) }
        .padding(horizontal = 12.dp, vertical = 2.dp)
    Row(modifier.fillMaxWidth().padding(start = inset.dp).then(quote)) {
        if (block.listDepth > 0) {
            Text(block.marker.orEmpty(), Modifier.padding(top = 4.dp, end = 7.dp),
                style = MaterialTheme.typography.bodyLarge, color = colors.primary)
        }
        Column(Modifier.weight(1f)) {
            when (val body = block.content) {
                is ArticleContent.Paragraph -> {
                    val size = when (body.heading) {
                        1 -> 26; 2 -> 23; 3 -> 20; 4 -> 18; 5 -> 17; else -> 16
                    }
                    val alignment = when (body.align) {
                        "center" -> TextAlign.Center
                        "right" -> TextAlign.Right
                        "left" -> TextAlign.Left
                        "justify" -> TextAlign.Justify
                        else -> TextAlign.Start
                    }
                    val title = body.heading > 0
                    val paragraphSize = reading?.let { (size * it.fontSizeSp / 16.0).toInt() } ?: size
                    val space = if (block.listDepth > 0) 4.dp else 6.dp
                    ArticleText(body.runs, Modifier.fillMaxWidth()
                        .padding(top = if (title) 14.dp else space, bottom = space)
                        .then(if (title) Modifier.semantics { heading() } else Modifier),
                        paragraphSize, title, alignment, reading)
                }
                is ArticleContent.Code -> CodeBlock(body.code, body.language)
                ArticleContent.Divider -> HorizontalDivider(Modifier.padding(vertical = 12.dp), color = DeepTheme.extended.border)
                is ArticleContent.Picture -> {
                    MarkdownNetworkImage(body.url, body.alt, onImageClick)
                    if (body.link != null) ArticleText(
                        listOf(ArticleRun("打开图片链接", ArticleStyle(link = body.link))),
                        Modifier.padding(bottom = 6.dp), 14
                    )
                }
                is ArticleContent.TableRow -> {
                    val wide = body.cells.size > 3
                    Row(Modifier.fillMaxWidth()
                        .then(if (wide) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                        .background(if (body.header) colors.primary.copy(alpha = .08f) else Color.Transparent)) {
                        body.cells.forEach { cell ->
                            val cellWidth = if (wide) Modifier.width(124.dp) else Modifier.weight(1f)
                            ArticleText(cell, cellWidth.padding(8.dp), 14, body.header)
                        }
                    }
                    HorizontalDivider(color = DeepTheme.extended.border)
                }
            }
        }
    }
}

private fun articleColor(value: String?, dark: Boolean): Color = when (value) {
    null -> Color.Unspecified
    "red" -> if (dark) Color(0xffff9999) else Color(0xffba222c)
    "orange" -> if (dark) Color(0xffffb86d) else Color(0xffae4d0e)
    "blue" -> if (dark) Color(0xff8dc3ff) else Color(0xff175ab9)
    "green" -> if (dark) Color(0xff72d4a7) else Color(0xff146b49)
    "purple" -> if (dark) Color(0xffcdb0ff) else Color(0xff7139b1)
    "gray" -> if (dark) Color(0xffb7c1cf) else Color(0xff596476)
    "yellow" -> Color(0xffffc32d)
    "pink" -> Color(0xffff7fa5)
    else -> Color(value.removePrefix("#").toInt(16) or 0xff000000.toInt())
}

@Composable
private fun ArticleText(
    runs: List<ArticleRun>, modifier: Modifier, size: Int, bold: Boolean = false,
    alignment: TextAlign = TextAlign.Start,
    reading: ArticleReadingTypography? = null
) {
    val externalLink = LocalExternalLinks.current
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .45f
    fun adjusted(runSize: Int): Int = reading?.let { (runSize * it.fontSizeSp / 16.0).toInt() } ?: runSize
    val text = remember(runs, colors, externalLink, dark, reading) {
        buildAnnotatedString {
            for ((value, style) in runs) {
                val foreground = articleColor(style.foreground, dark)
                val highlight = articleColor(style.highlight, dark)
                val decoration = when {
                    style.strike && (style.underline == "straight" || style.link != null) ->
                        TextDecoration.combine(listOf(TextDecoration.LineThrough, TextDecoration.Underline))
                    style.strike -> TextDecoration.LineThrough
                    style.underline == "straight" || style.link != null -> TextDecoration.Underline
                    else -> null
                }
                withStyle(SpanStyle(
                    fontWeight = if (style.bold) FontWeight.Bold else null,
                    fontStyle = if (style.italic) FontStyle.Italic else null,
                    fontFamily = when {
                        style.code || style.font == "mono" -> FontFamily.Monospace
                        style.font == "serif" -> FontFamily.Serif
                        style.font == "sans" -> FontFamily.SansSerif
                        else -> null
                    },
                    fontSize = style.size?.let { adjusted(it).sp } ?: TextUnit.Unspecified,
                    textDecoration = decoration,
                    color = when {
                        foreground != Color.Unspecified -> {
                            // Keep an author's custom hex color legible on the opposite theme.
                            if (kotlin.math.abs(foreground.luminance() - colors.surface.luminance()) < .15f)
                                lerp(foreground, colors.onSurface, .5f) else foreground
                        }
                        style.link != null || style.code -> colors.primary
                        else -> Color.Unspecified
                    },
                    background = when {
                        highlight != Color.Unspecified -> highlight.copy(alpha = .3f)
                        style.code -> colors.onSurface.copy(alpha = .08f)
                        else -> Color.Unspecified
                    }
                )) {
                    val start = length
                    val destination = style.link
                    if (destination == null) append(value)
                    else withLink(LinkAnnotation.Url(destination, linkInteractionListener = {
                        externalLink(destination, false)
                    })) { append(value) }
                    if (style.underline == "wavy") addStringAnnotation("wave", "", start, length)
                }
            }
        }
    }
    val largest = maxOf(size, runs.maxOfOrNull { run -> run.style.size?.let(::adjusted) ?: 0 } ?: 0)
    val hasWave = text.hasStringAnnotations("wave", 0, text.length)
    var layout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val wave = if (!hasWave) Modifier else Modifier.drawWithCache {
        val path = Path()
        layout?.let { result ->
            for (span in text.getStringAnnotations("wave", 0, text.length)) {
                if (span.start >= span.end) continue
                for (line in result.getLineForOffset(span.start)..result.getLineForOffset(span.end - 1)) {
                    val start = maxOf(span.start, result.getLineStart(line))
                    val end = minOf(span.end, result.getLineEnd(line, visibleEnd = true))
                    if (start >= end) continue
                    val bounds = result.getPathForRange(start, end).getBounds()
                    val y = result.getLineBottom(line) - 2.dp.toPx()
                    var x = bounds.left
                    val step = 2.dp.toPx()
                    path.moveTo(x, y)
                    while (x < bounds.right) {
                        path.lineTo(minOf(x + step, bounds.right), y - 1.3.dp.toPx())
                        x += 2 * step
                        path.lineTo(minOf(x, bounds.right), y)
                    }
                }
            }
        }
        onDrawBehind { drawPath(path, colors.primary, style = Stroke(1.dp.toPx())) }
    }
    Text(
        text, modifier.then(wave), color = colors.onSurface, fontSize = size.sp,
        lineHeight = (reading?.let { largest * it.lineSpacing } ?: (largest + 10).toFloat()).sp,
        textAlign = alignment,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        onTextLayout = { if (hasWave) layout = it }
    )
}


@Composable
private fun CodeBlock(code: String, language: String = "") {
    val context = LocalContext.current
    Spacer(modifier = Modifier.height(6.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CodeBackground)
            .border(0.6.dp, DeepTheme.extended.border, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 代码块顶部语言标签与复制代码按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = language.ifBlank { "CODE" }.uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.ui.graphics.Color(0xFF888888)
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("code", code))
                            Toast.makeText(context, "代码已复制", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "复制代码",
                        tint = androidx.compose.ui.graphics.Color(0xFFAAAAAA),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "复制",
                        fontSize = 10.sp,
                        color = androidx.compose.ui.graphics.Color(0xFFAAAAAA)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = code,
                color = androidx.compose.ui.graphics.Color(0xFFE6E6E6),
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
private fun MarkdownNetworkImage(
    url: String,
    alt: String,
    onImageClick: (String) -> Unit
) {
    val context = LocalContext.current
    val model = remember(context, url) {
        ImageRequest.Builder(context).data(url).sessionMedia(context).crossfade(false).build()
    }
    val preview = remember(context, url) {
        artworkThumbnailUrl(url)?.let {
            ImageRequest.Builder(context).data(it).sessionMedia(context).size(320, 320)
                .networkCachePolicy(CachePolicy.DISABLED).crossfade(false).build()
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
    SubcomposeAsyncImage(
        model = model,
        contentDescription = alt,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DeepTheme.extended.surfaceElevated)
            .clickable { onImageClick(url) },
        contentScale = ContentScale.FillWidth,
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                var previewReady by remember(url) { mutableStateOf(false) }
                if (preview != null) AsyncImage(preview, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                    onSuccess = { previewReady = true }, onError = { previewReady = false })
                if (!previewReady) GlassWaitingMark(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
        },
        error = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .background(DeepTheme.extended.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "图片加载失败: $alt",
                    fontSize = 12.sp,
                    color = DeepTheme.extended.textTertiary,
                    textAlign = TextAlign.Center
                )
            }
        }
    )
    Spacer(modifier = Modifier.height(6.dp))
}
