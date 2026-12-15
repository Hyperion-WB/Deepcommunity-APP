package top.deepcommunity.app.ui.admin

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.Response
import retrofit2.Retrofit
import top.deepcommunity.app.data.api.AuthApi
import top.deepcommunity.app.data.api.MobileAnnouncement
import top.deepcommunity.app.data.api.MobileAnnouncementWrite
import top.deepcommunity.app.data.api.MobileModerationApi
import top.deepcommunity.app.data.api.RestoreCounts

@HiltViewModel
class MobileModerationController @Inject constructor(
    retrofit: Retrofit,
    private val auth: AuthApi,
    private val json: Json,
) : ViewModel() {
    private val api = retrofit.create(MobileModerationApi::class.java)

    internal suspend fun verifiedRole(): String? = auth.getCurrentUser().bodyOrFail("无法核实当前账号权限").role

    internal suspend fun listAnnouncements() =
        api.announcements().bodyOrFail("公告未能加载").distinctBy(MobileAnnouncement::id)

    internal suspend fun createAnnouncement(payload: MobileAnnouncementWrite) =
        api.publish(payload).bodyOrFail("公告未能保存")

    internal suspend fun toggleAnnouncement(id: Long, expected: Boolean): Boolean {
        // The web toggle is not compare-and-swap. Refuse known stale decisions before sending an update.
        val current = listAnnouncements().firstOrNull { it.id == id }
        if (current == null || current.active != expected) throw MobileAdminError(409, "公告状态已变化，请刷新后重新确认。")
        return api.toggle(id).bodyOrFail("公告状态未能更新").active
    }

    internal suspend fun recoveryAccounts(status: RecoveryAccountStatus, search: String, page: Int) =
        api.recoveryAccounts(status.wire, search.trim().takeIf { it.isNotEmpty() }, MOBILE_ADMIN_PAGE, page * MOBILE_ADMIN_PAGE)
            .bodyOrFail("账号列表未能加载")

    internal suspend fun previewRestore(id: String) =
        api.previewRestore(id).bodyOrFail("未能预览恢复影响")

    internal suspend fun confirmRestore(id: String, accepted: RestoreCounts): RestoreDecision {
        val current = previewRestore(id)
        if (current != accepted) return RestoreDecision.Changed(current)
        val result = api.restore(id).bodyOrFail("账号恢复未成功")
        if (!result.success) throw MobileAdminError(400, "账号恢复未成功")
        return RestoreDecision.Restored(result.counts)
    }

    internal suspend fun operationLog(filter: OpsFilter, before: Long?) =
        api.operations(filter.action, filter.operator.trim().trimStart('@').ifBlank { null },
            filter.from.trim().ifBlank { null }, filter.until.trim().ifBlank { null }, before, MOBILE_ADMIN_PAGE)
            .bodyOrFail("操作记录未能加载")

    private fun <T> Response<T>.bodyOrFail(fallback: String): T {
        if (isSuccessful) body()?.let { return it }
        // Do not retain raw JSON or unrelated audit fields in state.
        val detail = errorBody()?.use { raw ->
            runCatching {
                ((json.parseToJsonElement(raw.string()) as? JsonObject)?.get("detail") as? JsonPrimitive)
                    ?.takeIf { it.isString }?.content?.take(160)
            }.getOrNull()
        }
        throw MobileAdminError(code(), detail?.takeIf { it.isNotBlank() } ?: fallback)
    }
}

internal sealed interface RestoreDecision {
    data class Changed(val counts: RestoreCounts) : RestoreDecision
    data class Restored(val counts: RestoreCounts) : RestoreDecision
}
internal class MobileAdminError(val status: Int, message: String) : Exception(message)
internal fun Exception.mobileAdminMessage(fallback: String): String = (this as? MobileAdminError)?.message ?: fallback
internal fun Exception.isAuthorizationDenied(): Boolean = (this as? MobileAdminError)?.status in setOf(401, 403)
