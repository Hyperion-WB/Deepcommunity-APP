package top.deepcommunity.app.ui.post

import top.deepcommunity.app.data.model.CategoryDto
import top.deepcommunity.app.data.model.CreatePostRequest
import top.deepcommunity.app.data.model.DraftItemDto
import top.deepcommunity.app.data.model.InlinePoll
import top.deepcommunity.app.data.model.PollDraft
import top.deepcommunity.app.data.model.SaveDraftRequest
import top.deepcommunity.app.ui.navigation.POST_BODY_LIMIT

data class CreatePostUiState(
    val title: String = "",
    val categories: List<CategoryDto> = emptyList(),
    val categoryId: Int? = null,
    val categoryChanged: Boolean = false,
    val tagsText: String = "",
    val declaration: String = "",
    val contentType: String = "markdown",
    val draftError: String? = null,
    val loadingDrafts: Boolean = false,
    val loadingCategories: Boolean = false,
    val categoryError: String? = null,
    val pollDays: Int = 7,
    val content: String = "",
    val imageUrls: List<String> = emptyList(),
    val currentDraftId: String? = null,
    val drafts: List<DraftItemDto> = emptyList(),
    val showDraftsSheet: Boolean = false,
    val isUploadingImage: Boolean = false,
    val isSavingDraft: Boolean = false,
    val isSubmitting: Boolean = false,
    val postSubmitted: Boolean = false,
    val errorMessage: String? = null,
    // 随帖投票配置
    val attachPoll: Boolean = false,
    val pollTitle: String = "",
    val pollOptions: List<String> = listOf("", ""),
    val pollIsMultiple: Boolean = false,
    val pollMaxChoices: Int = 2
) {
    val busy get() = isSubmitting || isSavingDraft || isUploadingImage || postSubmitted

    private val tags get() = tagsText.split(',', '，').map { it.trim().removePrefix("#").trim() }
        .filter { it.isNotBlank() }.distinct()

    val hasContent get() = title.isNotBlank() || content.isNotBlank() || imageUrls.isNotEmpty() ||
        tagsText.isNotBlank() || attachPoll || pollTitle.isNotBlank() || pollOptions.any { it.isNotBlank() }

    private val hasShareConflict get() = currentDraftId != null || hasContent || content.isNotEmpty() ||
        title.isNotEmpty() || tagsText.isNotEmpty() || declaration.isNotBlank() || categoryChanged ||
        contentType != "markdown" || pollTitle.isNotEmpty() || pollOptions != listOf("", "") ||
        pollIsMultiple || pollMaxChoices != 2 || pollDays != 7

    internal fun sharedTextPlan(text: String): ShareImportPlan = when {
        busy || showDraftsSheet -> ShareImportPlan.WAIT
        !hasShareConflict -> ShareImportPlan.PREFILL
        content.length + shareSeparator().length + text.length > POST_BODY_LIMIT -> ShareImportPlan.TOO_LONG
        else -> ShareImportPlan.CONFIRM_APPEND
    }

    internal fun importSharedText(text: String, appendConfirmed: Boolean): CreatePostUiState? {
        if (text.isBlank() || text.length > POST_BODY_LIMIT) return null
        return when (sharedTextPlan(text)) {
            ShareImportPlan.PREFILL -> copy(content = text)
            ShareImportPlan.CONFIRM_APPEND -> if (appendConfirmed) copy(content = content + shareSeparator() + text) else null
            ShareImportPlan.WAIT, ShareImportPlan.TOO_LONG -> null
        }
    }

    private fun shareSeparator(): String = when {
        content.isEmpty() || content.endsWith("\n\n") -> ""
        content.endsWith('\n') -> "\n"
        else -> "\n\n"
    }

    fun restore(draft: DraftItemDto): CreatePostUiState {
        val poll = draft.pollDraft ?: PollDraft()
        return copy(
            title = draft.title.orEmpty(), content = draft.contentMd.orEmpty(),
            currentDraftId = draft.id, categoryId = draft.categoryId,
            imageUrls = draft.imageUrls, tagsText = draft.tags.joinToString("，"),
            declaration = draft.declaration, contentType = draft.contentType,
            attachPoll = poll.enabled, pollTitle = poll.title, pollOptions = poll.options,
            pollIsMultiple = poll.isMultiple, pollMaxChoices = poll.maxChoices,
            pollDays = poll.durationDays, showDraftsSheet = false
        )
    }

    private val options get() = pollOptions.map { it.trim() }.filter { it.isNotBlank() }
    private val ballotTitle get() = pollTitle.trim().ifBlank { title.trim() }

    fun validationError(publish: Boolean): String? = when {
        !hasContent -> "请先填写内容"
        title.length > 200 -> "标题不能超过 200 字"
        content.length > POST_BODY_LIMIT -> "正文不能超过 20 万字"
        publish && title.isBlank() -> "请输入标题"
        publish && content.isBlank() -> "请输入动态正文"
        tags.size > 10 || tags.any { it.length > 30 } -> "最多 10 个标签，每个不超过 30 字"
        imageUrls.size > 10 -> "最多添加 10 张图片"
        pollTitle.length > 200 || pollOptions.any { it.length > 100 } -> "投票标题最多 200 字，每个选项最多 100 字"
        publish && attachPoll && options.size < 2 -> "请至少填写两个有效投票选项"
        publish && attachPoll && ballotTitle.length < 2 -> "投票主题至少 2 个字"
        else -> null
    }

    fun draftRequest() = SaveDraftRequest(
        draftId = currentDraftId, title = title, contentMd = content, categoryId = categoryId,
        declaration = declaration, contentType = contentType, imageUrls = imageUrls, tags = tags,
        pollDraft = PollDraft(attachPoll, pollTitle, pollOptions, pollIsMultiple, pollMaxChoices, pollDays)
    )

    fun publishRequest() = CreatePostRequest(
        title = title.trim(), contentMd = content.trim(), categoryId = categoryId, tags = tags,
        imageUrls = imageUrls, declaration = declaration, contentType = contentType,
        // Existing drafts do not return comment_policy in the list. PUT null preserves it.
        commentPolicy = if (currentDraftId == null) "open" else null,
        poll = if (!attachPoll) null else InlinePoll(
            ballotTitle, options, pollIsMultiple,
            if (pollIsMultiple) pollMaxChoices.coerceIn(2, options.size) else 1, pollDays
        )
    )
}

internal enum class ShareImportPlan { WAIT, PREFILL, CONFIRM_APPEND, TOO_LONG }
