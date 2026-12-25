package top.deepcommunity.app.core.common

import java.util.regex.Pattern

data class ParsedChatContent(
    val pureText: String,
    val imageUrls: List<String>,
    val isPureImage: Boolean,
    val isDice: Boolean,
    val dicePoints: Int? = null,
    val isCheckin: Boolean,
    val isChain: Boolean = false,
    val isFortune: Boolean = false,
    val isPoll: Boolean = false,
    val isFeihua: Boolean = false,
    val envelope: FireworksEnvelope? = null,
    val articleShare: ChatArticleShare? = null,
    val fishShare: ChatFishShare? = null,
    val farmBulletin: ChatFarmBulletin? = null
) {
    val drawStandaloneMedia: Boolean get() = envelope == null && pureText.isBlank() && imageUrls.isNotEmpty()
}

object ChatContentParser {

    // 匹配站内 uploads 图片与常见图片链接
    private val IMAGE_REGEX = Pattern.compile(
        """(?:https?://[^\s/]+)?/uploads/[\w/.\-]+\.(?:webp|gif|png|jpe?g)(?:\?\S*)?|https?://[^\s]+\.(?:webp|gif|png|jpe?g)(?:\?\S*)?""",
        Pattern.CASE_INSENSITIVE
    )

    private val DICE_POINTS_REGEX = Pattern.compile(""""points"\s*:\s*(\d+)""")
    private val JSON_TEXT_REGEX = Pattern.compile("\"text\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"")

    /**
     * 格式化完整的消息显示，分离文本与图片列表
     */
    fun parse(content: String, msgType: String = "text"): ParsedChatContent {
        val trimmed = content.trim()

        if (msgType == ARTIST_MESSAGE_TYPE) {
            val artist = parseArtistMessage(trimmed)
            val url = artist?.imageUrl
            return ParsedChatContent(
                pureText = artist?.text ?: "绘图状态暂不可用",
                imageUrls = listOfNotNull(url), isPureImage = url != null && artist?.text.isNullOrBlank(),
                isDice = false, isCheckin = false
            )
        }

        if (msgType == "post_share" || msgType == "text") {
            val article = parseChatArticleShare(trimmed, structured = msgType == "post_share")
            if (article != null || msgType == "post_share") {
                return ParsedChatContent(
                    pureText = article?.link ?: "文章分享已不可用", imageUrls = emptyList(),
                    isPureImage = false, isDice = false, isCheckin = false,
                    articleShare = article
                )
            }
        }

        if (msgType == "farm_notice" || msgType == "farm_apology") {
            val bulletin = parseChatFarmBulletin(trimmed, msgType)
            return ParsedChatContent(
                pureText = bulletin.title + (bulletin.body?.let { " · $it" } ?: ""),
                imageUrls = emptyList(), isPureImage = false, isDice = false, isCheckin = false,
                farmBulletin = bulletin
            )
        }

        if (msgType == "farm_river") {
            val fish = parseChatFishShare(trimmed)
            return ParsedChatContent(
                pureText = fish?.let { "[鱼获分享] " + it.name } ?: "[鱼获分享]",
                imageUrls = emptyList(), isPureImage = false, isDice = false, isCheckin = false,
                fishShare = fish
            )
        }

        if (msgType == FireworksEnvelope.TYPE) {
            val envelope = FireworksEnvelope.parse(trimmed)
            return ParsedChatContent(
                pureText = envelope.preview, imageUrls = emptyList(), isPureImage = false,
                isDice = false, isCheckin = false, envelope = envelope
            )
        }

        if (msgType == "dice") {
            val matcher = DICE_POINTS_REGEX.matcher(trimmed)
            val points = if (matcher.find()) matcher.group(1)?.toIntOrNull()?.takeIf { it in 1..6 } else null
            return ParsedChatContent(
                pureText = if (points == null) "骰子结果无法读取" else "掷出了 $points 点",
                imageUrls = emptyList(),
                isPureImage = false,
                isDice = points != null,
                dicePoints = points,
                isCheckin = false
            )
        }

        if (msgType == "checkin") {
            return ParsedChatContent(
                pureText = trimmed,
                imageUrls = emptyList(),
                isPureImage = false,
                isDice = false,
                dicePoints = null,
                isCheckin = true
            )
        }

        // 成语接龙 / 飞花令 / 每日求签 / 投票或群事件机器人的结构化 JSON 消息
        if (msgType in listOf("chain", "feihua", "fortune", "poll") || (trimmed.startsWith("{") && trimmed.contains("\"text\""))) {
            val textMatcher = JSON_TEXT_REGEX.matcher(trimmed)
            if (textMatcher.find()) {
                val extracted = textMatcher.group(1)?.replace("\\\"", "\"")?.replace("\\n", "\n") ?: ""
                if (extracted.isNotBlank()) {
                    val isFeihua = msgType == "feihua" || extracted.contains("飞花令")
                    val isChain = !isFeihua && (msgType == "chain" || extracted.contains("成语接龙") || extracted.contains("接龙"))
                    val isFortune = msgType == "fortune" || extracted.contains("签文") || extracted.contains("求签")
                    val isPoll = msgType == "poll" || extracted.contains("投票")
                    return ParsedChatContent(
                        pureText = extracted,
                        imageUrls = emptyList(),
                        isPureImage = false,
                        isDice = false,
                        dicePoints = null,
                        isCheckin = false,
                        isChain = isChain,
                        isFortune = isFortune,
                        isPoll = isPoll,
                        isFeihua = isFeihua
                    )
                }
            }
        }

        val matcher = IMAGE_REGEX.matcher(trimmed)
        val urls = mutableListOf<String>()
        val sb = StringBuffer()

        while (matcher.find()) {
            val matchedUrl = matcher.group()
            urls.add(matchedUrl)
            matcher.appendReplacement(sb, "")
        }
        matcher.appendTail(sb)

        val cleanText = sb.toString().replace("\\n", "\n").trim()
        val isPureImage = (msgType == "image" || msgType == "sticker") || (cleanText.isEmpty() && urls.isNotEmpty())

        return ParsedChatContent(
            pureText = cleanText,
            imageUrls = urls,
            isPureImage = isPureImage,
            isDice = false,
            dicePoints = null,
            isCheckin = false
        )
    }

    /**
     * 将引用内容转换为干净的人类可读文本，将图片地址折叠为 [图片]，绝对不显示裸露路径
     */
    fun formatReplySnippet(snippet: String?, rawContent: String? = null, isGroup: Boolean = false): String {
        val target = snippet?.takeIf { it.isNotBlank() } ?: rawContent?.takeIf { it.isNotBlank() } ?: ""
        if (target.isBlank()) return ""

        val trimmed = target.trim()
        parseChatArticleShare(trimmed, structured = false)?.let { return "[文章分享]" }
        if (isGroup && trimmed.startsWith('{') && trimmed.contains("\"post_id\"")) {
            parseChatArticleShare(trimmed, structured = true)?.let { return "[文章分享]" }
        }
        if (isGroup) FireworksEnvelope.groupSnapshot(trimmed)?.let { return it }
        if (looksLikeArtistSnapshot(trimmed)) return artistPreview(trimmed)
        if (trimmed.startsWith("{") && trimmed.contains("\"text\"")) {
            val m = JSON_TEXT_REGEX.matcher(trimmed)
            if (m.find()) {
                val txt = m.group(1)?.replace("\\\"", "\"")?.replace("\\n", " ") ?: ""
                if (txt.isNotBlank()) return txt.take(30)
            }
        }

        if (trimmed.contains("points") && trimmed.contains("{")) {
            val m = DICE_POINTS_REGEX.matcher(trimmed)
            if (m.find()) {
                return "[骰子: 掷出 ${m.group(1)} 点]"
            }
        }

        val matcher = IMAGE_REGEX.matcher(trimmed)
        if (matcher.find()) {
            val hasText = matcher.replaceAll("").replace("\\n", " ").trim()
            return if (hasText.isBlank()) {
                "[图片]"
            } else {
                "${hasText.take(24)} [图片]"
            }
        }

        return target.replace("\n", " ").take(30)
    }

    /**
     * 将图片相对路径转换为完整 URL
     */
    fun toFullImageUrl(url: String): String {
        return if (url.startsWith("http://") || url.startsWith("https://")) {
            url
        } else {
            Constants.BASE_URL.trimEnd('/') + "/" + url.trimStart('/')
        }
    }
}
