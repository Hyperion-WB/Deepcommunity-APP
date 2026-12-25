package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import top.deepcommunity.app.core.common.Constants

@Serializable
data class ArtistProfileDto(
    val enabled: Boolean = false,
    val id: String? = null,
    val username: String? = null,
    val nickname: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("group_remaining") val groupRemaining: Int? = null,
    @SerialName("person_remaining") val personRemaining: Int? = null,
    val exempt: Boolean = false,
    val reason: String? = null,
    @SerialName("intent_enabled") val intentEnabled: Boolean = false,
    @SerialName("image_to_image_enabled") val imageToImageEnabled: Boolean = false
) {
    val finalAvatarUrl: String? get() = avatarUrl?.takeIf(String::isNotBlank)?.let {
        if (it.startsWith("https://")) it else Constants.BASE_URL.trimEnd('/') + "/" + it.trimStart('/')
    }
    val hint: String get() = reason ?: if(exempt) "超管免额度" else "群剩 ${groupRemaining ?: "—"} · 个人剩 ${personRemaining ?: "—"} · 00:00 恢复"
}
