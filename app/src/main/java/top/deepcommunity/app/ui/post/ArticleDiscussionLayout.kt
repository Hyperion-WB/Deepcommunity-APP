package top.deepcommunity.app.ui.post

import top.deepcommunity.app.core.designsystem.component.ArticleBlock
import top.deepcommunity.app.core.designsystem.component.ArticleContent
import top.deepcommunity.app.core.designsystem.component.ArticleParser

internal enum class ArticleDiscussionLayout { Inline, Drawer }

/** Estimate the size of the rendered article, not its HTML source, number of replies, or
 * image load state. The decision doesn't churn as comments/reactions or media arrive. */
internal fun articleDiscussionLayout(
    blocks: List<ArticleBlock>,
    album: List<String> = emptyList(),
    hasPoll: Boolean = false,
    fontScale: Float = 1f,
): ArticleDiscussionLayout {
    var height = if (hasPoll) 4 else 0
    val gallery = album.mapNotNull(ArticleParser::webUrl).toMutableSet()
    val columns = (52f / (fontScale.takeIf { it.isFinite() } ?: 1f).coerceIn(1f, 2f)).toInt()
    fun textRows(text: String): Int {
        return text.lineSequence().sumOf { line ->
            val size = line.sumOf { ch -> if (ch.code > 0xff) 2L else 1L }.coerceAtMost(100_000).toInt()
            maxOf(1, (size + columns - 1) / columns)
        }
    }
    for (block in blocks) {
        height += when (val content = block.content) {
            is ArticleContent.Paragraph -> {
                val text = content.runs.joinToString("") { it.text }
                if (text.isBlank()) 0 else textRows(text) + (if (content.heading > 0) 2 else 1)
            }
            is ArticleContent.Picture -> { gallery.remove(content.url); 6 }
            is ArticleContent.Code -> maxOf(3, textRows(content.code) + 2)
            is ArticleContent.TableRow -> 2
            ArticleContent.Divider -> 1
        }
        if (height > 19) return ArticleDiscussionLayout.Drawer
    }
    return if (height + gallery.size * 5 > 19) ArticleDiscussionLayout.Drawer else ArticleDiscussionLayout.Inline
}
