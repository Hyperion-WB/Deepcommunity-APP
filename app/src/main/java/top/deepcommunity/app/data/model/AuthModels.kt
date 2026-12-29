package top.deepcommunity.app.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    @SerialName("username_or_email")
    val usernameOrEmail: String,
    @SerialName("password")
    val password: String,
    @SerialName("captcha_token")
    val captchaToken: String? = null
)

@Serializable
data class LoginResponse(
    @SerialName("access_token")
    val accessToken: String,
    @SerialName("refresh_token")
    val refreshToken: String? = null,
    @SerialName("token_type")
    val tokenType: String = "bearer"
)

@Immutable
@Serializable
data class UserDto(
    val id: String,
    val username: String,
    val nickname: String? = null,
    val email: String? = null,
    val role: String? = null,
    val level: Int = 1,
    @SerialName("avatar_url")
    val avatarUrl: String? = null,
    @SerialName("is_online")
    val isOnline: Boolean = false,
    val bio: String? = null,
    @SerialName("followers_count")
    val followersCount: Int = 0,
    @SerialName("following_count")
    val followingCount: Int = 0,
    @SerialName("notification_prefs")
    val notificationPrefs: UserNoticePreferences? = null,
    @SerialName("hide_favorites") val hideFavorites: Boolean? = null,
    @SerialName("dnd_enabled") val dndEnabled: Boolean? = null,
    @SerialName("hide_ip_location") val hideIpLocation: Boolean? = null,
    @SerialName("hide_following") val hideFollowing: Boolean? = null,
    @SerialName("hide_followers") val hideFollowers: Boolean? = null,
    @SerialName("hide_online_status") val hideOnlineStatus: Boolean? = null
)

@Serializable
data class ErrorResponse(
    val detail: String? = null,
    val message: String? = null
)

@Serializable
data class MessageResponse(
    val message: String
)

@Serializable
data class DailyCheckinReceipt(
    val success: Boolean? = null,
    val message: String? = null,
    @SerialName("exp_gained") val expGained: Int? = null
)

@Serializable
data class CheckinStatusDetailDto(
    val today: String? = null,
    @SerialName("checked_today")
    val checkedToday: Boolean = false,
    val streak: Int = 0,
    @SerialName("best_streak")
    val bestStreak: Int = 0,
    @SerialName("makeup_earned")
    val makeupEarned: Int = 0,
    @SerialName("makeup_used")
    val makeupUsed: Int = 0,
    @SerialName("makeup_left")
    val makeupLeft: Int = 0
)

@Serializable
data class AchievementDto(
    val code: String,
    val name: String,
    val subtitle: String? = null,
    val description: String? = null,
    val icon: String = "🏅",
    val rarity: String = "common",
    @SerialName("unlocked_at")
    val unlockedAt: String? = null
)

@Serializable
data class FollowUserItemDto(
    val id: String = "",
    val username: String = "",
    val nickname: String? = null,
    @SerialName("avatar_url")
    val avatarUrl: String? = null,
    val level: Int = 1,
    val bio: String? = null,
    @SerialName("is_following")
    val isFollowing: Boolean = false
)

@Serializable
data class FollowListResponseDto(
    val hidden: Boolean,
    val total: Int,
    val items: List<FollowUserItemDto>
)

@Serializable
data class PublicUserProfileDto(
    val id: String = "",
    val username: String = "",
    val nickname: String? = null,
    @SerialName("avatar_url")
    val avatarUrl: String? = null,
    val bio: String? = null,
    val level: Int = 1,
    val exp: Int = 0,
    @SerialName("followers_count")
    val followersCount: Int = 0,
    @SerialName("following_count")
    val followingCount: Int = 0,
    @SerialName("post_count")
    val postCount: Int = 0,
    @SerialName("is_following")
    val isFollowing: Boolean = false,
    @SerialName("created_at")
    val createdAt: String? = null
)

@Serializable
data class UpdatePrivacyRequest(
    @SerialName("hide_posts")
    val hidePosts: Boolean = false,
    @SerialName("hide_collections")
    val hideCollections: Boolean = false
)

@Serializable
data class UpdateDndRequest(
    @SerialName("dnd_enabled")
    val dndEnabled: Boolean = false,
    @SerialName("dnd_start")
    val dndStart: String = "23:00",
    @SerialName("dnd_end")
    val dndEnd: String = "08:00"
)
