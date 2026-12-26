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
    // Only the distinction above 19 rows matters. A single huge code or
    // rich-text paragraph must not spend a frame counting the unused tail.
    fun textRows(text: String): Int {
        var rows = 0
        for (line in text.lineSequence()) {
            var size = 0
            for (ch in line) {
                size += if (ch.code > 0xff) 2 else 1
                if (rows + (size + columns - 1) / columns > 19) return 20
            }
            rows += maxOf(1, (size + columns - 1) / columns)
            if (rows > 19) return 20
        }
        return rows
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
