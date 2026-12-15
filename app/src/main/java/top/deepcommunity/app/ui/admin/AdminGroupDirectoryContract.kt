package top.deepcommunity.app.ui.admin

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header

/** Deliberately excludes descriptions, member identities, announcements, unread counts and messages. */
@Serializable
internal data class AdminGroupDirectoryRow(
    val id: String,
    val name: String,
    @SerialName("is_public") val public: Boolean,
    @SerialName("is_member") val member: Boolean,
    @SerialName("member_count") val members: Int = 0,
) {
    val canOpenConversation get() = member && id.isNotBlank()
}

internal interface AdminGroupDirectoryApi {
    @GET("api/auth/me")
    suspend fun me(@Header("Authorization") bearer: String): Response<AdminMemberIdentity>

    @GET("api/chat/groups")
    suspend fun groups(@Header("Authorization") bearer: String): Response<List<AdminGroupDirectoryRow>>
}

internal sealed interface AdminGroupDirectoryLoad {
    data object Loading : AdminGroupDirectoryLoad
    data object Denied : AdminGroupDirectoryLoad
    data object Failed : AdminGroupDirectoryLoad
    data class Ready(val rooms: List<AdminGroupDirectoryRow>) : AdminGroupDirectoryLoad
}

internal suspend fun loadAdminGroupDirectory(
    api: AdminGroupDirectoryApi,
    actor: AdminMemberSession,
    current: () -> Boolean,
): AdminGroupDirectoryLoad {
    if (!current()) return AdminGroupDirectoryLoad.Denied
    return try {
        val proof = api.me(actor.authorization)
        proof.errorBody()?.close()
        if (!current() || proof.code() in setOf(401, 403)) return AdminGroupDirectoryLoad.Denied
        val user = proof.body()
        if (!proof.isSuccessful || user == null) return AdminGroupDirectoryLoad.Failed
        if (user.id != actor.owner || user.mustChangePassword || mobileAdminScope(user.role) != MobileAdminScope.Super) {
            return AdminGroupDirectoryLoad.Denied
        }
        val response = api.groups(actor.authorization)
        response.errorBody()?.close()
        when {
            !current() || response.code() in setOf(401, 403) -> AdminGroupDirectoryLoad.Denied
            !response.isSuccessful -> AdminGroupDirectoryLoad.Failed
            else -> response.body()?.let { rows ->
                AdminGroupDirectoryLoad.Ready(rows.filter { it.id.isNotBlank() }.distinctBy { it.id })
            } ?: AdminGroupDirectoryLoad.Failed
        }
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: Exception) {
        if (current()) AdminGroupDirectoryLoad.Failed else AdminGroupDirectoryLoad.Denied
    }
}
