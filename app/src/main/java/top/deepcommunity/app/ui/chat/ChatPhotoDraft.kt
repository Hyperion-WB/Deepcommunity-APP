package top.deepcommunity.app.ui.chat

import android.net.Uri

/** Temporarily owns the system photo pick in its account/conversation ViewModel.
 * The independent caption never overwrites the persistent text draft. */
data class ChatPhotoDraft(
    val source: Uri,
    val caption: String,
    val readyUploadPath: String? = null,
    val error: String? = null
)
