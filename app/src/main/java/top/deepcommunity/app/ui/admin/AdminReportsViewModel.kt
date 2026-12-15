package top.deepcommunity.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.AdminReportDto
import top.deepcommunity.app.data.model.REPORT_PAGE_SIZE
import top.deepcommunity.app.data.model.ReportDecision
import top.deepcommunity.app.data.model.ReportDecisionPrompt
import top.deepcommunity.app.data.model.ReportPermission
import top.deepcommunity.app.data.model.ReportQueue
import top.deepcommunity.app.data.model.createReportDecision
import top.deepcommunity.app.data.model.reportReceiptStatus
import top.deepcommunity.app.data.repository.AdminReportsRepository
import top.deepcommunity.app.data.repository.AuthRepository
import javax.inject.Inject

internal data class AdminReportsUiState(
    val permission: ReportPermission = ReportPermission.Denied,
    val accessMessage: String? = null,
    val queue: ReportQueue = ReportQueue.Pending,
    val rows: List<AdminReportDto> = emptyList(),
    val offset: Int = 0,
    val hasMore: Boolean = false,
    val pendingCount: Int? = null,
    val pageLoading: Boolean = false,
    val pageError: String? = null,
    val selectedId: Long? = null,
    val detail: AdminReportDto? = null,
    val detailLoading: Boolean = false,
    val detailError: String? = null,
    val note: String = "",
    val confirmation: ReportDecisionPrompt? = null,
    val deciding: Boolean = false,
    val resultMessage: String? = null
) {
    val canDecide: Boolean get() = permission == ReportPermission.Decide &&
        detail?.id == selectedId && detail?.status == "pending" && !detailLoading && !deciding && detailError == null
}

@HiltViewModel
class AdminReportsViewModel @Inject constructor(
    private val reports: AdminReportsRepository,
    auth: AuthRepository
) : ViewModel() {

    private val account = auth.getSavedUser()?.id
    private val epoch = reports.generation.value
    private var pageJob: Job? = null
    private var detailJob: Job? = null
    private var countJob: Job? = null
    private val current = MutableStateFlow(AdminReportsUiState(permission = reports.permission(account, epoch)))
    internal val state = current.asStateFlow()

    init {
        if (current.value.permission == ReportPermission.Denied) {
            revoke("当前账号无权查看管理举报队列")
        } else {
            loadPage(ReportQueue.Pending, 0)
            loadPendingCount()
        }
        viewModelScope.launch {
            reports.generation.collect { generation ->
                if (generation != epoch) revoke("账号已切换，请重新进入管理工作台")
            }
        }
    }

    internal fun selectQueue(queue: ReportQueue) {
        val state = current.value
        if (state.queue == queue || state.deciding || !canRead()) return
        closeDetail()
        loadPage(queue, 0)
    }

    internal fun stepPage(forward: Boolean) {
        val state = current.value
        if (state.pageLoading || state.deciding || !canRead()) return
        if (forward && (!state.hasMore || state.offset > Int.MAX_VALUE - REPORT_PAGE_SIZE)) return
        if (!forward && state.offset == 0) return
        closeDetail()
        loadPage(state.queue, state.offset + if (forward) REPORT_PAGE_SIZE else -REPORT_PAGE_SIZE)
    }

    internal fun refreshPage() {
        val state = current.value
        if (!state.pageLoading && !state.deciding && canRead()) {
            loadPage(state.queue, state.offset)
            loadPendingCount()
        }
    }

    internal fun openReport(id: Long) {
        val state = current.value
        if (!canRead() || state.deciding || id <= 0 || state.rows.none { it.id == id }) return
        current.update { it.copy(selectedId = id, detail = null, note = "", confirmation = null,
            resultMessage = null, detailError = null) }
        loadDetail(id)
    }

    internal fun closeDetail() {
        if (current.value.deciding) return
        detailJob?.cancel()
        current.update { it.copy(selectedId = null, detail = null, note = "", confirmation = null,
            detailError = null, detailLoading = false, resultMessage = null) }
    }

    internal fun refreshDetail() {
        val state = current.value
        if (!state.detailLoading && !state.deciding && canRead()) state.selectedId?.let(::loadDetail)
    }

    internal fun editNote(text: String) {
        current.update { if (it.canDecide) it.copy(note = text.take(1000)) else it }
    }

    internal fun stageDecision(action: ReportDecision) {
        val state = current.value
        if (!state.canDecide || !canRead()) return
        val permission = reports.permission(account, epoch)
        val confirmation = createReportDecision(permission, state.detail, action, state.note) ?: return
        current.update { it.copy(confirmation = confirmation) }
    }

    internal fun cancelDecision() {
        current.update { it.copy(confirmation = null) }
    }

    internal fun confirmDecision() {
        val state = current.value
        val prompt = state.confirmation ?: return
        if (!state.canDecide || state.selectedId != prompt.reportId || !canRead() ||
            createReportDecision(reports.permission(account, epoch), state.detail, prompt.action, state.note) != prompt) {
            cancelDecision()
            return
        }
        current.update { it.copy(confirmation = null, deciding = true, resultMessage = null) }
        viewModelScope.launch {
            when (val result = reports.decide(account, epoch, prompt)) {
                is Resource.Success -> {
                    if (!canRead()) return@launch
                    val terminal = reportReceiptStatus(prompt, result.data)
                    // Do not invent an audit result when somebody else already
                    // handled it. The following GET obtains the actual decision.
                    val message = when {
                        terminal == null -> "服务端未返回终态，正在核对详情。"
                        result.data.idempotent -> "此举报已被处理，本次未重复执行。"
                        else -> "处置已提交，网站会发送回执并记录审计。"
                    }
                    current.update {
                        it.copy(deciding = false, detailLoading = true, resultMessage = message,
                            detail = it.detail?.let { detail ->
                                if (terminal == null) detail else detail.copy(status = terminal.wire,
                                    statusLabel = terminal.label,
                                    resolveNote = if (result.data.idempotent) "" else prompt.reason)
                            })
                    }
                    loadDetail(prompt.reportId)
                    refreshPage()
                }
                is Resource.Error -> {
                    if (denied(result)) return@launch
                    val message = if (result.code == 404) "这条举报可能已不存在，正在核对。"
                        else "尚未确认处置结果。先核对详情，不会自动重复提交。"
                    current.update { it.copy(deciding = false, detailLoading = true, resultMessage = message) }
                    loadDetail(prompt.reportId)
                }
                is Resource.Loading -> Unit
            }
        }
    }

    private fun loadPage(queue: ReportQueue, offset: Int) {
        if (!canRead()) return
        pageJob?.cancel()
        val before = current.value
        current.update {
            it.copy(queue = queue, offset = offset, pageLoading = true, pageError = null,
                rows = if (before.queue == queue && before.offset == offset) before.rows else emptyList(),
                hasMore = false)
        }
        pageJob = viewModelScope.launch {
            when (val result = reports.page(account, epoch, queue, offset)) {
                is Resource.Success -> {
                    if (!canRead()) return@launch
                    if (result.data.isEmpty() && offset > 0) {
                        loadPage(queue, offset - REPORT_PAGE_SIZE)
                        return@launch
                    }
                    current.update {
                        it.copy(pageLoading = false, rows = result.data.take(REPORT_PAGE_SIZE)
                            .filter { row -> row.id > 0 && row.status == queue.wire }.distinctBy { row -> row.id },
                            hasMore = result.data.size > REPORT_PAGE_SIZE)
                    }
                }
                is Resource.Error -> if (!denied(result)) {
                    current.update { it.copy(pageLoading = false, pageError = result.message) }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    private fun loadPendingCount() {
        countJob?.cancel()
        countJob = viewModelScope.launch {
            when (val result = reports.pending(account, epoch)) {
                is Resource.Success -> if (canRead()) current.update {
                    it.copy(pendingCount = result.data.count.coerceAtLeast(0))
                }
                is Resource.Error -> denied(result)
                is Resource.Loading -> Unit
            }
        }
    }

    private fun loadDetail(id: Long) {
        if (!canRead()) return
        detailJob?.cancel()
        current.update { it.copy(detailLoading = true, detailError = null, confirmation = null) }
        detailJob = viewModelScope.launch {
            val result = reports.detail(account, epoch, id)
            if (current.value.selectedId != id || !canRead()) return@launch
            when (result) {
                is Resource.Success -> {
                    if (result.data.id != id) {
                        current.update { it.copy(detailLoading = false, detail = null, detailError = "举报详情与所选条目不符") }
                    } else {
                        val reporter = current.value.rows.firstOrNull { it.id == id }?.reporterUsername
                        current.update {
                            it.copy(detailLoading = false, detail = result.data.copy(reporterUsername = reporter),
                                note = if (result.data.status == "pending") it.note else "")
                        }
                    }
                }
                is Resource.Error -> if (!denied(result)) current.update {
                    it.copy(detailLoading = false, detail = it.detail.takeUnless { result.code == 404 }, detailError = result.message)
                }
                is Resource.Loading -> Unit
            }
        }
    }

    private fun canRead(): Boolean {
        if (current.value.accessMessage != null) return false
        val permission = reports.permission(account, epoch)
        if (permission == ReportPermission.Denied) {
            revoke("账号或管理权限已变更，请重新进入")
            return false
        }
        current.update { it.copy(permission = permission) }
        return true
    }

    private fun denied(error: Resource.Error): Boolean {
        if (error.code != 401 && error.code != 403) return false
        revoke(error.message)
        return true
    }

    private fun revoke(message: String) {
        pageJob?.cancel()
        detailJob?.cancel()
        countJob?.cancel()
        current.value = AdminReportsUiState(accessMessage = message)
    }
}
