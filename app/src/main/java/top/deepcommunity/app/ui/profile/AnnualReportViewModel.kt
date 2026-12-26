package top.deepcommunity.app.ui.profile

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.api.UserApi
import top.deepcommunity.app.data.model.AnnualArchiveEntry
import top.deepcommunity.app.data.model.AnnualScenes
import top.deepcommunity.app.data.repository.AuthRepository
import javax.inject.Inject

data class AnnualReportState(
    val year: Int? = null,
    val open: Boolean = false,
    val loading: Boolean = false,
    val busy: Boolean = false,
    val report: AnnualScenes? = null,
    val archived: Boolean = false,
    val archives: List<AnnualArchiveEntry> = emptyList(),
    val message: String? = null,
)

@HiltViewModel
class AnnualReportViewModel @Inject constructor(
    private val api: UserApi,
    private val auth: AuthRepository,
    private val tokens: TokenManager,
) : ViewModel() {
    private val owner = auth.getSavedUser()?.id
    private val generation = tokens.chatSessionGeneration.value
    private val _state = MutableStateFlow(AnnualReportState())
    val state = _state.asStateFlow()
    private var windowJob: Job? = null
    private var expiryJob: Job? = null
    private var contentJob: Job? = null
    private var archiveJob: Job? = null
    private var operation: Job? = null
    private var lastWindowCheck: Long = -1L
    private var expiresAt: Long = 0L
    private fun current() = owner != null && tokens.isLoggedIn.value &&
        generation == tokens.chatSessionGeneration.value && auth.getSavedUser()?.id == owner

    init {
        viewModelScope.launch {
            tokens.chatSessionGeneration.collect { if (!current()) {
                windowJob?.cancel(); expiryJob?.cancel(); contentJob?.cancel(); archiveJob?.cancel(); operation?.cancel()
                _state.value = AnnualReportState()
            } }
        }
    }

    fun checkAvailability(force: Boolean = false) {
        if (!current()) return
        val now = SystemClock.elapsedRealtime()
        if (!force && windowJob?.isActive == true) return
        if (!force && lastWindowCheck >= 0 && now-lastWindowCheck < 60_000 && now < expiresAt) return
        windowJob?.cancel()
        windowJob = viewModelScope.launch {
            try {
                val response = api.annualWindow()
                if (!current()) return@launch
                val window = response.body()
                if (!response.isSuccessful || window == null) {
                    if (SystemClock.elapsedRealtime() >= expiresAt) { close(); _state.update { it.copy(year=null) } }
                    return@launch
                }
                lastWindowCheck = SystemClock.elapsedRealtime()
                val remaining = window.remainingMillis()
                expiresAt = lastWindowCheck + remaining
                val available = window.availableYear()
                if (_state.value.year != available) { close(); _state.update { it.copy(year=available) } }
                expiryJob?.cancel()
                expiryJob = viewModelScope.launch {
                    delay(remaining.coerceAtLeast(1L))
                    if (current()) { close(); _state.update { it.copy(year=null) }; lastWindowCheck = -1L }
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) {
                if (current() && SystemClock.elapsedRealtime() >= expiresAt) { close(); _state.update { it.copy(year=null) } }
              }
        }
    }

    fun open() {
        val year = _state.value.year ?: return
        if (!current() || SystemClock.elapsedRealtime() >= expiresAt) { checkAvailability(true); return }
        if (_state.value.open) return
        _state.update { it.copy(open=true, archives=emptyList(), message=null) }
        load(year, false)
        readArchives()
    }

    fun load(year: Int, archived: Boolean) {
        val allowed = _state.value.year ?: return
        if (!current() || !_state.value.open || _state.value.busy || SystemClock.elapsedRealtime() >= expiresAt) return
        if (!archived && year !in (allowed-1)..allowed) return
        if (archived && _state.value.archives.none { it.year == year }) return
        contentJob?.cancel()
        _state.update { it.copy(loading=true, report=null, archived=archived, message=null) }
        contentJob = viewModelScope.launch {
            try {
                val result = if (archived) api.annualArchive(year) else api.annualScenes(year)
                if (!current() || !_state.value.open) return@launch
                if (result.isSuccessful && result.body()?.year == year) {
                    _state.update { it.copy(report=result.body(), loading=false) }
                } else {
                    _state.update { it.copy(loading=false, message="这份年度报告暂时无法读取，请重试") }
                    if (result.code()==404 && !archived) checkAvailability(true)
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { if (current() && _state.value.open) _state.update { it.copy(loading=false,message="网络不稳定，请重试") } }
        }
    }

    private fun readArchives() {
        archiveJob?.cancel()
        archiveJob = viewModelScope.launch {
            try {
                val result = api.annualArchives()
                if (current() && _state.value.open && result.isSuccessful) {
                    _state.update { it.copy(archives=result.body().orEmpty().filter { a -> a.year in 2000..2200 }.distinctBy { a -> a.year }.sortedByDescending { a -> a.year }.take(100)) }
                }
            } catch (e: CancellationException) { throw e } catch (_: Exception) { /* current report remains available */ }
        }
    }

    fun saveArchive() {
        val year = _state.value.report?.year ?: return
        if (!current() || !_state.value.open || _state.value.archived || _state.value.busy || SystemClock.elapsedRealtime()>=expiresAt) return
        _state.update { it.copy(busy=true, message=null) }
        operation = viewModelScope.launch {
            try {
                val result = api.saveAnnualArchive(year)
                if (current() && _state.value.open) {
                    _state.update { it.copy(message=if (result.isSuccessful && result.body()?.saved==year) "已保存到私人档案馆" else "存档结果未确认，请稍后核对") }
                    readArchives()
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { if (current() && _state.value.open) { _state.update { it.copy(message="存档结果未确认，已重新核对档案") }; readArchives() } }
            finally { if (current()) _state.update { it.copy(busy=false) } }
        }
    }

    fun close() {
        contentJob?.cancel(); archiveJob?.cancel(); operation?.cancel()
        _state.update { AnnualReportState(year=it.year) }
    }
}