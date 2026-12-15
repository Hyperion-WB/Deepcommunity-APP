package top.deepcommunity.app.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import top.deepcommunity.app.core.common.MentionAllStatus
import top.deepcommunity.app.core.common.resolveMentionAllQuota
import top.deepcommunity.app.data.model.MentionAllQuota
import top.deepcommunity.app.data.repository.MentionLoad

internal data class MentionAllState(val status: MentionAllStatus, val retry: () -> Unit)

/** Query only for a visible, eligible group picker. Reopening rechecks the
 * Beijing daily quota; a still-open sheet never authorizes the send itself. */
@Composable
internal fun rememberMentionAllStatus(
    roomId: String?,
    active: Boolean,
    eligible: Boolean,
    refreshKey: Int = 0,
    sessionKey: Long? = null,
    load: suspend (String) -> MentionLoad<MentionAllQuota>
): MentionAllState {
    val request by rememberUpdatedState(load)
    val shouldCheck = active && eligible && !roomId.isNullOrBlank()
    var retry by remember(roomId, sessionKey, shouldCheck) { mutableIntStateOf(0) }
    var status by remember(roomId, sessionKey, shouldCheck, refreshKey, retry) {
        mutableStateOf<MentionAllStatus>(if (shouldCheck) MentionAllStatus.Loading else MentionAllStatus.Hidden)
    }
    LaunchedEffect(roomId, sessionKey, shouldCheck, refreshKey, retry) {
        if (!shouldCheck || roomId == null) return@LaunchedEffect
        status = when (val result = request(roomId)) {
            is MentionLoad.Failure -> MentionAllStatus.Unavailable(result.message, result.retryable)
            is MentionLoad.Success -> result.value.let {
                resolveMentionAllQuota(eligible, it.canUse, it.used, it.remaining, it.limit)
            }
        }
    }
    return MentionAllState(status) {
        if ((status as? MentionAllStatus.Unavailable)?.retryable == true) retry++
    }
}
