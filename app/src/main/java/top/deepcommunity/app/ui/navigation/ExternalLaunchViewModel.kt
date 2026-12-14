package top.deepcommunity.app.ui.navigation

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Activity owner, deliberately not a SavedStateHandle: the body never enters a Bundle. */
internal class ExternalLaunchViewModel : ViewModel() {
    private val queue = ExternalLaunchQueue()
    private val _request = MutableStateFlow<LaunchRequest?>(null)
    val request = _request.asStateFlow()

    fun offer(launch: ExternalLaunch, generation: Long) {
        queue.offer(launch, generation)
        _request.value = queue.pending
    }

    fun discardStale(generation: Long) {
        queue.discardStale(generation)
        _request.value = queue.pending
    }

    fun complete(id: Long, generation: Long, loggedIn: Boolean, accept: (ExternalLaunch) -> Boolean) {
        queue.complete(id, generation, loggedIn, accept)
        _request.value = queue.pending
    }
}
