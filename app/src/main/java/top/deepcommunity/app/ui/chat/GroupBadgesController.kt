package top.deepcommunity.app.ui.chat

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.Response
import retrofit2.Retrofit
import top.deepcommunity.app.data.api.GrantGroupBadge
import top.deepcommunity.app.data.api.GroupBadgesApi
import top.deepcommunity.app.data.api.MemberBadgesDto
import top.deepcommunity.app.data.api.WearGroupBadge

@HiltViewModel
class GroupBadgesController @Inject constructor(retrofit: Retrofit, private val json: Json) : ViewModel() {
    private val api = retrofit.create(GroupBadgesApi::class.java)

    internal suspend fun badges(roomId: String, userId: String): MemberBadgesDto =
        api.memberBadges(roomId, userId).badgeBody("铭牌未能加载").let { data ->
            data.copy(items = data.items.distinctBy { it.id })
        }

    internal suspend fun grant(roomId: String, userId: String, raw: String): Boolean {
        val name = requireNotNull(validGroupBadgeName(raw))
        val reply = api.grant(roomId, userId, GrantGroupBadge(name)).badgeBody("未能授予铭牌")
        if (!reply.ok) throw GroupBadgeError("未能授予铭牌")
        return reply.created
    }

    internal suspend fun revoke(roomId: String, badgeId: String) {
        if (!api.revoke(roomId, badgeId).badgeBody("未能收回铭牌").ok) throw GroupBadgeError("未能收回铭牌")
    }

    internal suspend fun wear(roomId: String, badgeId: String?): String? {
        val reply = api.wear(roomId, WearGroupBadge(badgeId)).badgeBody("未能更换佩戴的铭牌")
        if (!reply.ok) throw GroupBadgeError("未能更换佩戴的铭牌")
        return reply.specialBadgeName
    }

    private fun <T> Response<T>.badgeBody(fallback: String): T {
        if (isSuccessful) body()?.let { return it }
        val detail = errorBody()?.use { raw ->
            runCatching {
                ((json.parseToJsonElement(raw.string()) as? JsonObject)?.get("detail") as? JsonPrimitive)
                    ?.takeIf { it.isString }?.content?.take(120)
            }.getOrNull()
        }
        throw GroupBadgeError(detail?.takeIf { it.isNotBlank() } ?: fallback)
    }
}

internal class GroupBadgeError(message: String) : Exception(message)
