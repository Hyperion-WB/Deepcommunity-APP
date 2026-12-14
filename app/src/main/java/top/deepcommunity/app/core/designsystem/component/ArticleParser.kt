package top.deepcommunity.app.core.designsystem.component

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.HtmlRenderer
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import top.deepcommunity.app.core.common.Constants

internal data class ArticleStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strike: Boolean = false,
    val underline: String? = null,
    val font: String? = null,
    val size: Int? = null,
    val foreground: String? = null,
    val highlight: String? = null,
    val code: Boolean = false,
    val link: String? = null
)

internal data class ArticleRun(val text: String, val style: ArticleStyle = ArticleStyle())

internal sealed interface ArticleContent {
    data class Paragraph(val runs: List<ArticleRun>, val heading: Int = 0, val align: String? = null) : ArticleContent
    data class Picture(val url: String, val alt: String, val link: String?) : ArticleContent
    data class Code(val code: String, val language: String) : ArticleContent
    data object Divider : ArticleContent
    data class TableRow(val cells: List<List<ArticleRun>>, val header: Boolean) : ArticleContent
}

internal data class ArticleBlock(
    val content: ArticleContent,
    val quoteDepth: Int = 0,
    val listDepth: Int = 0,
    val marker: String? = null
)

/**
 * The website saves rich typography as inline spans in content_md, not rendered content_html.
 * CommonMark handles escaping and code before jsoup reads the mixed markup. Only the native
 * values below survive; neither the fragment nor any attribute is passed to a browser.
 */
internal object ArticleParser {
    private val extensions = listOf(StrikethroughExtension.create(), TablesExtension.builder().maxCells(4096).build())
    private val parser = Parser.builder().extensions(extensions).maxOpenBlockParsers(32).maxInlineNesting(32).build()
    private val renderer = HtmlRenderer.builder().extensions(extensions).softbreak("<br>").sanitizeUrls(true).build()
    private val base = Constants.BASE_URL.toHttpUrl()
    private val scheme = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")
    private val imageExtensions = setOf("png", "webp", "jpg", "jpeg", "gif", "avif")
    private val alignments = setOf("left", "center", "right", "justify")
    private val sizes = setOf(12, 14, 16, 18, 20, 24, 28, 32)
    private val hex = Regex("#[0-9a-fA-F]{6}")
    private val skipped = setOf("script", "style", "iframe", "object", "embed", "svg", "math", "template", "noscript")
    private val paragraphs = setOf("p", "div", "section", "article", "summary", "details", "figure", "figcaption")
    private val headings = setOf("h1", "h2", "h3", "h4", "h5", "h6")

    fun webUrl(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty() || value.startsWith("#") || value.startsWith("//") ||
            value.any { it == '\\' || it.isISOControl() }) return null
        if (scheme.containsMatchIn(value) &&
            !value.startsWith("https://", true) && !value.startsWith("http://", true)) return null
        val url = base.resolve(value) ?: return null
        return url.takeIf { it.username.isEmpty() && it.password.isEmpty() }?.toString()
    }

    fun parse(markdown: String?, html: String? = null, type: String? = null): List<ArticleBlock> {
        val source = markdown?.takeIf(String::isNotBlank) ?: html.orEmpty()
        if (source.isBlank()) return emptyList()
        if (type == "plain") return literal(source)
        return try {
            val markup = if (markdown.isNullOrBlank() || type == "html") source else renderer.render(parser.parse(source))
            Collector().read(Jsoup.parseBodyFragment(markup).body())
        } catch (_: IllegalArgumentException) {
            // e.g. a table bigger than the parser budget: keep the entire readable source.
            literal(source)
        }
    }

    // Split very long plain-text chapters into lazy rows without breaking UTF-16 pairs.
    private fun literal(text: String): List<ArticleBlock> = buildList {
        var offset = 0
        while (offset < text.length) {
            var end = (offset + 4096).coerceAtMost(text.length)
            if (end < text.length && text[end - 1].isHighSurrogate()) end--
            add(ArticleBlock(ArticleContent.Paragraph(listOf(ArticleRun(text.substring(offset, end))))))
            offset = end
        }
    }

    private fun typography(element: Element, inherited: ArticleStyle): ArticleStyle {
        var result = inherited
        for (name in element.classNames()) {
            if (!name.startsWith("wb-typography-")) continue
            val option = name.removePrefix("wb-typography-")
            val value = option.substringAfter('-')
            when (option.substringBefore('-')) {
                "underline" -> if (value in setOf("straight", "wavy")) result = result.copy(underline = value)
                "font" -> if (value in setOf("serif", "sans", "mono")) result = result.copy(font = value)
                "size" -> value.toIntOrNull()?.takeIf { it in sizes }?.let { result = result.copy(size = it) }
                "color" -> if (value in setOf("red", "orange", "green", "blue", "purple", "gray"))
                    result = result.copy(foreground = value)
                "highlight" -> if (value in setOf("yellow", "green", "blue", "purple", "pink"))
                    result = result.copy(highlight = value)
            }
        }
        for (entry in element.attr("style").split(';')) {
            val value = entry.substringAfter(':').trim()
            if (!hex.matches(value)) continue
            when (entry.substringBefore(':').trim().lowercase()) {
                "color" -> result = result.copy(foreground = value)
                "background-color" -> result = result.copy(highlight = value)
            }
        }
        return result
    }

    private class Collector {
        private val blocks = mutableListOf<ArticleBlock>()
        private val runs = mutableListOf<ArticleRun>()
        private var heading = 0
        private var alignment: String? = null
        private var quote = 0
        private var depth = 0
        private var marker: String? = null

        fun read(root: Element): List<ArticleBlock> {
            visit(root, ArticleStyle(), 0)
            flush()
            return blocks
        }

        private fun emit(content: ArticleContent) {
            blocks.add(ArticleBlock(content, quote, depth, marker))
            marker = null
            alignment = null
        }

        private fun flush() {
            if (runs.isEmpty()) return
            if (runs.any { it.text.isNotBlank() }) {
                val only = runs.singleOrNull()
                val text = only?.text?.trim().orEmpty()
                val bare = if (only?.style == ArticleStyle() &&
                    (text.startsWith("/uploads/") || text.startsWith("https://") || text.startsWith("http://")) &&
                    text.none(Char::isWhitespace)) webUrl(text) else null
                if (bare != null && bare.toHttpUrl().encodedPath.substringAfterLast('.').lowercase() in imageExtensions)
                    emit(ArticleContent.Picture(bare, "配图", null))
                else if (bare != null)
                    emit(ArticleContent.Paragraph(listOf(ArticleRun(text, ArticleStyle(link = bare))), heading, alignment))
                else if (runs.size == 1 && text.length > 4096) {
                    // Some serials contain a whole chapter on one line. Keep the original style.
                    val align = alignment
                    for (part in literal(runs.single().text)) {
                        val chunk = (part.content as ArticleContent.Paragraph).runs.single().text
                        emit(ArticleContent.Paragraph(listOf(runs.single().copy(text = chunk)), heading, align))
                    }
                } else emit(ArticleContent.Paragraph(runs.toList(), heading, alignment))
            }
            runs.clear()
        }

        private fun visit(node: Node, inherited: ArticleStyle, level: Int) {
            if (node is TextNode) {
                // CommonMark adds a source newline after <br />; the break itself already emits it.
                val text = if ((node.previousSibling() as? Element)?.normalName() == "br")
                    node.wholeText.removePrefix("\n") else node.wholeText
                if (text.isNotEmpty() && !(text.isBlank() && '\n' in text)) runs.add(ArticleRun(text, inherited))
                return
            }
            if (node !is Element) return
            val tag = node.normalName()
            if (tag in skipped) return
            if (level >= 64) {
                runs.add(ArticleRun(node.text(), inherited))
                return
            }
            fun children(style: ArticleStyle = inherited) {
                for (child in node.childNodes()) visit(child, style, level + 1)
            }
            when (tag) {
                "br" -> if (runs.size >= 128) flush() else runs.add(ArticleRun("\n", inherited))
                "hr" -> { flush(); emit(ArticleContent.Divider) }
                "img" -> {
                    val url = webUrl(node.attr("src"))
                    val alt = node.attr("alt").ifBlank { "配图" }
                    if (url == null) runs.add(ArticleRun(alt, inherited))
                    else { flush(); emit(ArticleContent.Picture(url, alt, inherited.link)) }
                }
                "pre" -> {
                    flush()
                    val code = node.children().firstOrNull { it.normalName() == "code" } ?: node
                    val language = code.classNames().firstOrNull { it.startsWith("language-") }
                        ?.removePrefix("language-")?.take(32).orEmpty()
                    emit(ArticleContent.Code(code.wholeText().removeSuffix("\n"), language))
                }
                in headings -> {
                    flush(); heading = tag.last().digitToInt()
                    children(); flush(); heading = 0
                }
                in paragraphs -> { flush(); children(); flush() }
                "blockquote" -> { flush(); quote++; children(); flush(); quote-- }
                "ol", "ul" -> {
                    flush()
                    var number = node.attr("start").toLongOrNull() ?: 1L
                    depth++
                    for (li in node.children()) {
                        if (li.normalName() == "li") {
                            marker = if (tag == "ol") "${number++}." else "•"
                            visit(li, inherited, level + 1)
                            flush()
                            marker = null
                        }
                    }
                    depth--
                }
                "tr" -> {
                    flush()
                    val cells = mutableListOf<List<ArticleRun>>()
                    var header = false
                    for (cell in node.children()) {
                        if (cell.normalName() !in setOf("th", "td")) continue
                        header = header || cell.normalName() == "th"
                        for (child in cell.childNodes()) visit(child, inherited, level + 1)
                        cells.add(runs.toList())
                        runs.clear()
                    }
                    if (cells.isNotEmpty()) emit(ArticleContent.TableRow(cells, header))
                }
                "strong", "b" -> children(inherited.copy(bold = true))
                "em", "i" -> children(inherited.copy(italic = true))
                "del", "strike", "s" -> children(inherited.copy(strike = true))
                "u" -> children(inherited.copy(underline = "straight"))
                "code", "kbd" -> children(inherited.copy(code = true))
                "a" -> children(inherited.copy(link = webUrl(node.attr("href"))))
                "span" -> {
                    node.classNames().firstOrNull { it.startsWith("wb-typography-align-") }
                        ?.removePrefix("wb-typography-align-")?.takeIf { it in alignments }?.let { alignment = it }
                    children(typography(node, inherited))
                }
                else -> children()
            }
        }
    }
}
