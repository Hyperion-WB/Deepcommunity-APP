package top.deepcommunity.app.data.repository

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import retrofit2.Retrofit
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.api.ChatMentionsApi
import top.deepcommunity.app.data.model.AnchoredMentionContext
import top.deepcommunity.app.data.model.ChatMention
import top.deepcommunity.app.data.model.MentionAllQuota
import top.deepcommunity.app.data.model.exactMentionContext

internal sealed interface MentionLoad<out T> {
    data class Success<T>(val value: T) : MentionLoad<T>
    data class Failure(val message: String, val retryable: Boolean = true) : MentionLoad<Nothing>
}

@Singleton
class ChatMentionsRepository @Inject constructor(retrofit: Retrofit, private val tokens: TokenManager) {
    private val api = retrofit.create(ChatMentionsApi::class.java)
    internal val sessionGeneration get() = tokens.chatSessionGeneration

    internal suspend fun getMentions(extended: Boolean = false): MentionLoad<List<ChatMention>> =
        request("暂时无法读取 @我 的消息") {
            // The site has no cursor here. A deliberately requested wider
            // window is bounded at its documented caps, not offset pagination.
            api.mentions(limit = if (extended) 100 else 30, days = if (extended) 180 else 30)
        }.let { result ->
            if (result is MentionLoad.Success) {
                MentionLoad.Success(result.value.filter { it.id.isNotBlank() && it.roomId.isNotBlank() }
                    .distinctBy { it.roomId to it.id })
            } else result
        }

    internal suspend fun getContext(mention: ChatMention): MentionLoad<AnchoredMentionContext> {
        val unavailable = "这条消息已撤回或不可见"
        return when (val result = request("暂时无法定位消息", notFound = unavailable) {
            api.context(mention.roomId, mention.id)
        }) {
            is MentionLoad.Failure -> result
            is MentionLoad.Success -> exactMentionContext(mention.roomId, mention.id, result.value)
                ?.let { MentionLoad.Success(it) } ?: MentionLoad.Failure(unavailable, retryable = false)
        }
    }

    internal suspend fun getAllQuota(roomId: String): MentionLoad<MentionAllQuota> =
        request("暂时无法查询今日额度") { api.allQuota(roomId) }

    private suspend fun <T> request(
        error: String,
        notFound: String = error,
        fetch: suspend () -> Response<T>
    ): MentionLoad<T> {
        val session = sessionGeneration.value
        fun isCurrentAccount() = tokens.isLoggedIn.value && sessionGeneration.value == session
        if (!isCurrentAccount()) return MentionLoad.Failure("请登录后再试", retryable = false)

        return try {
            val response = fetch()
            if (!isCurrentAccount()) return MentionLoad.Failure("账号已切换，请重新打开", retryable = false)
            if (response.isSuccessful) {
                response.body()?.let { MentionLoad.Success(it) } ?: MentionLoad.Failure(error)
            } else when (response.code()) {
                401 -> MentionLoad.Failure("登录已过期，请重新登录", retryable = false)
                403 -> MentionLoad.Failure("当前账号没有访问权限", retryable = false)
                404 -> MentionLoad.Failure(notFound, retryable = false)
                429 -> MentionLoad.Failure("请求过于频繁，请稍后重试")
                else -> MentionLoad.Failure(error)
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            if (isCurrentAccount()) MentionLoad.Failure(error)
            else MentionLoad.Failure("账号已切换，请重新打开", retryable = false)
        }
    }
}
