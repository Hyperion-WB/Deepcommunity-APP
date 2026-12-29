package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class SocialThreadItem(
    val id: String,
    val content: String = "",
    val kind: String = "text",
    val author: String = "",
    val username: String = "",
    val created: String = "",
    val parent: String? = null,
    val replies: Boolean = false,
    val featured: Boolean = false,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val highlight: SocialHighlight? = null
)

@Serializable
internal data class SocialHighlight(
    val category: String = "general", val reason: String = "",
    val tags: List<String> = emptyList(), val revision: Int = 0,
    @SerialName("curated_at") val curatedAt: String? = null
)
@Serializable
internal data class SocialHighlightEdit(
    val category: String, val reason: String, val tags: List<String>,
    @SerialName("expected_revision") val expectedRevision: Int
)
@Serializable
internal data class SocialThreadPage(
    val head: SocialThreadItem? = null, val items: List<SocialThreadItem> = emptyList(),
    @SerialName("previous_cursor") val previous: String? = null,
    @SerialName("next_cursor") val next: String? = null,
    @SerialName("visible_tip") val tip: String? = null
)
@Serializable
internal data class SocialThreadMeta(
    val id: String,
    @SerialName("thread_parent_id") val parent: String? = null,
    @SerialName("thread_reply_count") val replies: Int = 0
)
@Serializable
internal data class SocialThreadMetaRequest(val ids: List<String>)
@Serializable
internal data class SocialThreadMetaPage(val items: List<SocialThreadMeta> = emptyList())

@Serializable
internal data class NotebookMark(
    val id: String,
    val author: String = "",
    val content: String = "",
    val folder: String? = null,
    @SerialName("remind_at") val remindAt: String? = null,
    val following: Boolean = false,
    val unread: Int = 0
)
@Serializable
internal data class NotebookMarks(val manager: Boolean = false, val items: List<NotebookMark> = emptyList(), val next: String? = null)
@Serializable
internal data class NotebookMarkWrite(
    val folder: String? = null,
    @SerialName("remind_at") val remindAt: String? = null,
    val following: Boolean = false
)
@Serializable
internal data class NotebookDraft(val body: String = "", val revision: String? = null)
@Serializable
internal data class NotebookCollection(val id: String, val title: String, val topic: Boolean = false, val removable: Boolean = false)
@Serializable
internal data class NotebookCollectionDetail(val title: String, val items: List<NotebookMessage> = emptyList())
@Serializable
internal data class NotebookMessage(val id: String, val author: String = "", val content: String = "")
@Serializable
internal data class NotebookCollectionWrite(
    val title: String, val ids: List<String>, val topic: Boolean,
    @SerialName("request_id") val requestId: String
)
@Serializable
internal data class NotebookEvent(
    val id: String, val title: String, @SerialName("starts_at") val startsAt: String,
    val participants: Int = 0, val joined: Boolean = false, val removable: Boolean = false
)
@Serializable
internal data class NotebookEventWrite(val title: String, @SerialName("starts_at") val startsAt: String,
    @SerialName("request_id") val requestId: String)
@Serializable
internal data class NotebookWriteReceipt(val id: String? = null, val revision: String? = null,
    val saved: Boolean = false, val removed: Boolean = false, val seen: Boolean = false,
    val joined: Boolean = false, val featured: Boolean = false)
@Serializable
internal data class NotebookWaiting(val room: String, val scope: String, val message: String,
    @SerialName("remind_at") val remindAt: String? = null, val following: Boolean = false)
@Serializable
internal data class NotebookClaim(val due: Int = 0, val followed: Int = 0, val waiting: List<NotebookWaiting> = emptyList())

@Serializable
internal data class SocialActionReceipt(val message: String? = null)

@Serializable
internal data class HighlightBatch(@SerialName("message_ids") val ids: List<String>)
@Serializable
internal data class HighlightReceipt(val added: Int, val existing: Int)
