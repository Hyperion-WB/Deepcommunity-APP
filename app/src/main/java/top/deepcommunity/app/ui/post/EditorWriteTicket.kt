package top.deepcommunity.app.ui.post

import top.deepcommunity.app.data.model.PostActionReceipt
import java.util.UUID

internal enum class EditorWriteKind { PUBLISH, SAVE_DRAFT }

/** Only opaque identifiers and protocol state go to SavedStateHandle. Never store the article. */
internal data class EditorWriteTicket(
    val owner: String, val id: String, val kind: EditorWriteKind, val supportedAtSend: Boolean,
) {
    fun pack() = arrayListOf(owner, id, kind.name, supportedAtSend.toString())

    companion object {
        fun restore(raw: List<String>?): EditorWriteTicket? {
            if (raw == null || raw.size != 4 || raw[0].isBlank()) return null
            val id = runCatching { UUID.fromString(raw[1]).toString() }.getOrNull()?.takeIf { it == raw[1] } ?: return null
            val kind = EditorWriteKind.entries.firstOrNull { it.name == raw[2] } ?: return null
            return EditorWriteTicket(raw[0], id, kind, raw[3].toBooleanStrictOrNull() ?: return null)
        }
    }
}

internal enum class EditorReconcile { PUBLISHED, SAVED, CHANGED, CHECKED_MISSING, UNKNOWN }

/** A missing row only authorizes an explicit retry when BOTH sides of the attempt spoke receipts. */
internal fun EditorWriteTicket.classify(
    http: Int?, receipt: PostActionReceipt?, supportsNow: Boolean
): EditorReconcile {
    if (http == 404 && supportedAtSend && supportsNow) return EditorReconcile.CHECKED_MISSING
    if (http == null || http !in 200..299 || receipt == null || receipt.id != id) return EditorReconcile.UNKNOWN
    return when (receipt.status) {
        "published" -> if (kind == EditorWriteKind.PUBLISH) EditorReconcile.PUBLISHED else EditorReconcile.CHANGED
        "draft" -> if (kind == EditorWriteKind.SAVE_DRAFT) EditorReconcile.SAVED else EditorReconcile.CHANGED
        "scheduled", "deleted" -> EditorReconcile.CHANGED
        else -> EditorReconcile.UNKNOWN
    }
}

internal fun isDefiniteEditorRejection(status: Int?) =
    status in setOf(400, 401, 403, 404, 413, 415, 422, 429)
