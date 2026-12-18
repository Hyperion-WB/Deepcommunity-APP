package top.deepcommunity.app.ui.navigation

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal class SharedImageIntakeViewModel : ViewModel() {
    var staged by mutableStateOf<StagedSharedImage?>(null)
        private set
    var handoff by mutableStateOf<SharedImageHandoff?>(null)
        private set
    private var transfer: Job? = null
    private var request = 0L

    fun begin(context: Context, uri: Uri, generation: Long, stillCurrent: () -> Boolean) {
        if (staged != null || transfer?.isActive == true) {
            Toast.makeText(context, "请先处理上一张分享的图片", Toast.LENGTH_SHORT).show()
            return
        }
        val id = ++request
        transfer = viewModelScope.launch {
            val result = try { withTimeoutOrNull(10_000) { stageSharedImage(context, uri, generation, id) } }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { null }
            if (!stillCurrent() || id != request) {
                result?.delete()
                return@launch
            }
            if (result == null) Toast.makeText(context, "无法导入这张图片。请确认格式受支持且不超过 16 MB", Toast.LENGTH_SHORT).show()
            else staged = result
        }
    }

    fun offer(image: StagedSharedImage, target: SharedImageTarget): Boolean {
        if (staged !== image) return false
        handoff = SharedImageHandoff(image.id, image.uri, target) {
            if (handoff?.id == image.id) {
                handoff = null
                // Receiver may still be previewing/compressing this URI.
                staged = null
            }
        }
        return true
    }

    fun clear() {
        request++
        transfer?.cancel()
        transfer = null
        handoff?.discard()
        staged?.delete()
        staged = null
        handoff = null
    }

    override fun onCleared() { clear() }
}
