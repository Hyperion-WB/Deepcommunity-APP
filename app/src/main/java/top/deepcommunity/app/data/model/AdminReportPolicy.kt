package top.deepcommunity.app.data.model


internal enum class ReportPermission { Denied, Read, Decide }

internal fun reportPermission(role: String?): ReportPermission = when (role) {
    "super_admin", "admin", "moderator" -> ReportPermission.Decide
    "auditor" -> ReportPermission.Read
    else -> ReportPermission.Denied
}

internal enum class ReportQueue(val wire: String, val label: String) {
    Pending("pending", "待处理"), Resolved("resolved", "已处理"), Rejected("rejected", "已驳回")
}

internal enum class ReportDecision(val wire: String, val label: String, val expectedStatus: String) {
    RemoveContent("block_target", "下架内容", "resolved"),
    Reject("reject", "驳回举报", "rejected")
}

internal const val REPORT_PAGE_SIZE = 20
internal const val REPORT_NOTE_LIMIT = 500

internal data class ReportDecisionPrompt(val reportId: Long, val action: ReportDecision, val reason: String)

internal fun optionalReportNote(text: String): String? =
    text.trim().takeIf { it.codePointCount(0, it.length) <= REPORT_NOTE_LIMIT }

internal fun createReportDecision(
    permission: ReportPermission, exactDetail: AdminReportDto?, action: ReportDecision, text: String
): ReportDecisionPrompt? {
    val detail = exactDetail ?: return null
    if (permission != ReportPermission.Decide || detail.id <= 0 || detail.status != "pending" ||
        detail.targetType !in setOf("post", "comment")) return null
    return optionalReportNote(text)?.let { ReportDecisionPrompt(detail.id, action, it) }
}

internal fun reportReceiptStatus(prompt: ReportDecisionPrompt, receipt: AdminReportReceipt): ReportQueue? =
    ReportQueue.entries.firstOrNull {
        it != ReportQueue.Pending && it.wire == receipt.status &&
            (receipt.idempotent || it.wire == prompt.action.expectedStatus)
    }

internal fun moderationEffect(type: String, action: ReportDecision): String = when {
    action == ReportDecision.Reject -> "举报将归入已驳回，不会下架内容，举报人会收到处理结果。"
    type == "post" -> "帖子将下架；对应作者会扣除 50 经验。下架不会封禁账号。"
    type == "comment" -> "评论将不再展示，并从帖子的评论数中移除；已发放的问答采纳奖励可能被追回。"
    else -> "当前 App 不支持处置这类举报。"
}

private val uuid = Regex("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
internal fun reportPostId(row: AdminReportDto): String? =
    row.targetId.takeIf { row.targetType == "post" && uuid.matches(it) }

private val upload = Regex(
    "/uploads/(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_.-]+\\.(?:avif|webp|gif|png|jpe?g)", RegexOption.IGNORE_CASE
)
internal fun reportEvidenceUrl(path: String?): String? =
    path?.takeIf { it.length <= 512 && upload.matches(it) }?.let { "https://deepcommunity.top$it" }
