package top.deepcommunity.app.ui.update

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.update.Release
import top.deepcommunity.app.core.update.UpdateClient

internal sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Current : UpdateState
    data object Unofficial : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val progress: Int) : UpdateState
    data class Verified(val apk: File, val needsPermission: Boolean = false) : UpdateState
    data class Failed(val message: String, val retry: Release? = null) : UpdateState
}

internal class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    private val client = UpdateClient(app)
    private val display = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state = display.asStateFlow()
    private var task: Job? = null

    init { checkForUpdates(manual = false) }

    fun checkForUpdates(manual: Boolean = true) {
        if (manual && (display.value == UpdateState.Idle || display.value is UpdateState.Failed)) display.value = UpdateState.Checking
        if (task?.isActive == true) return
        task = viewModelScope.launch {
            try {
                val release = client.checkForRelease(manual)
                display.value = when {
                    release != null -> UpdateState.Available(release)
                    display.value == UpdateState.Checking -> UpdateState.Current
                    else -> UpdateState.Idle
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: UnsupportedOperationException) {
                if (display.value == UpdateState.Checking) display.value = UpdateState.Unofficial
            } catch (_: Exception) {
                if (display.value == UpdateState.Checking) {
                    display.value = UpdateState.Failed("无法读取或验证 GitHub 发布信息，请稍后重试。")
                }
            }
        }
    }

    fun download(release: Release) {
        if (task?.isActive == true) return
        display.value = UpdateState.Downloading(release, 0)
        task = viewModelScope.launch {
            try {
                val file = client.download(release) { percent ->
                    display.update { if (it is UpdateState.Downloading && it.release == release) it.copy(progress = percent) else it }
                }
                display.value = UpdateState.Verified(file)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                display.value = UpdateState.Failed("下载或安全校验失败，未启动安装。请检查网络和存储空间。", release)
            }
        }
    }

    fun requestPermission() {
        val verified = display.value as? UpdateState.Verified ?: return
        display.value = verified.copy(needsPermission = true)
    }

    fun permissionResult(allowed: Boolean) {
        val verified = display.value as? UpdateState.Verified ?: return
        if (allowed) display.value = verified.copy(needsPermission = false)
    }

    fun installFailed() {
        display.value = UpdateState.Failed("系统未能打开安装页面。请检查安装权限或设备限制后重试。")
    }

    fun dismiss() {
        task?.cancel()
        display.value = UpdateState.Idle
    }
}
