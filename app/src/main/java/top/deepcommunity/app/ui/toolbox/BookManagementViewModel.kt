package top.deepcommunity.app.ui.toolbox

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.repository.WorkAuthoringRepository

@HiltViewModel
class BookManagementViewModel @Inject constructor(
    private val authoring: WorkAuthoringRepository,
) : ViewModel() {
    suspend fun changeCompletion(bookId: String, completed: Boolean): Resource<Boolean> =
        authoring.setCompleted(bookId, completed)
}
