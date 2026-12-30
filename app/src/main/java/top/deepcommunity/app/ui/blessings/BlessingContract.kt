package top.deepcommunity.app.ui.blessings

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.*
import top.deepcommunity.app.core.network.EditorSession
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Serializable data class BlessingEvent(
    val id: String, val title: String, val subtitle: String = "", val style: String = "festive",
    @SerialName("starts_at") val startsAt: String, @SerialName("ends_at") val endsAt: String,
    val enabled: Boolean = false, @SerialName("allow_wishes") val allowWishes: Boolean = true,
    @SerialName("show_danmu") val showDanmu: Boolean = true, val speed: String = "normal",
    val revision: Int, val active: Boolean = false, @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("closed_at") val closedAt: String? = null, @SerialName("quick_wishes") val quickWishes: List<String> = emptyList(),
)
@Serializable data class BlessingWish(val id: Long, val content: String, val author: String,
    @SerialName("created_at") val createdAt: String, val hidden: Boolean = false)
@Serializable data class BlessingActive(
    @SerialName("server_now") val serverNow: String, @SerialName("next_start") val nextStart: String? = null,
    val event: BlessingEvent? = null, val wishes: List<BlessingWish> = emptyList()
)
@Serializable data class BlessingEvents(val items: List<BlessingEvent>, @SerialName("has_more") val hasMore: Boolean)
@Serializable data class BlessingWishes(val event: BlessingEvent? = null, val items: List<BlessingWish>,
    @SerialName("next_before") val nextBefore: Long? = null)
@Serializable data class BlessingCreateWish(val content: String, @SerialName("request_id") val requestId: String)
@Serializable data class BlessingQuickWish(@SerialName("request_id") val requestId: String)
@Serializable data class BlessingModeration(val hidden: Boolean)
@Serializable data class BlessingModerationResult(val id: Long, val hidden: Boolean)
@Serializable data class BlessingEventInput(
    val title: String, val subtitle: String, val style: String,
    @SerialName("starts_at") val startsAt: String, @SerialName("ends_at") val endsAt: String,
    val enabled: Boolean, @SerialName("allow_wishes") val allowWishes: Boolean,
    @SerialName("show_danmu") val showDanmu: Boolean, val speed: String,
    @SerialName("quick_wishes") val quickWishes: List<String>, val revision: Int? = null
)

interface BlessingApi {
    @GET("api/site-blessings/active") suspend fun active(@Tag session: EditorSession): Response<BlessingActive>
    @GET("api/site-blessings/history") suspend fun history(@Tag session: EditorSession, @Query("offset") offset: Int): Response<BlessingEvents>
    @GET("api/site-blessings/events/{event}/wishes") suspend fun wishes(@Tag session: EditorSession, @Path("event") event: String, @Query("before") before: Long?): Response<BlessingWishes>
    @POST("api/site-blessings/events/{event}/wishes") suspend fun wish(@Tag session: EditorSession, @Path("event") event: String, @Body body: BlessingCreateWish): Response<BlessingWish>
    @POST("api/site-blessings/events/{event}/quick-wish") suspend fun quick(@Tag session: EditorSession, @Path("event") event: String, @Body body: BlessingQuickWish): Response<BlessingWish>
    @GET("api/site-blessings/admin/events") suspend fun admin(@Tag session: EditorSession, @Query("offset") offset: Int): Response<BlessingEvents>
    @POST("api/site-blessings/admin/events") suspend fun create(@Tag session: EditorSession, @Body body: BlessingEventInput): Response<BlessingEvent>
    @PUT("api/site-blessings/admin/events/{event}") suspend fun update(@Tag session: EditorSession, @Path("event") event: String, @Body body: BlessingEventInput): Response<BlessingEvent>
    @GET("api/site-blessings/admin/events/{event}/wishes") suspend fun adminWishes(@Tag session: EditorSession, @Path("event") event: String, @Query("before") before: Long?): Response<BlessingWishes>
    @PATCH("api/site-blessings/admin/events/{event}/wishes/{wish}") suspend fun moderate(@Tag session: EditorSession, @Path("event") event: String, @Path("wish") wish: Long, @Body body: BlessingModeration): Response<BlessingModerationResult>
}

internal val blessingThemes = linkedMapOf("festive" to "喜庆", "sakura" to "樱花", "starlight" to "星光", "lantern" to "元宵",
    "cozy" to "暖心", "wedding" to "婚礼 · 囍", "birthday" to "生日", "newyear" to "新年",
    "summer" to "夏日", "midautumn" to "中秋", "winter" to "雪夜", "christmas" to "圣诞")
private val beijing = ZoneId.of("Asia/Shanghai")
private val dateFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(java.time.format.ResolverStyle.STRICT)
internal fun blessingInstant(value: String?): Instant? = value?.let { runCatching { java.time.OffsetDateTime.parse(it).toInstant() }.getOrNull() }
internal fun blessingDate(value: String?): String = blessingInstant(value)?.let { dateFormat.withZone(beijing).format(it) }.orEmpty()
internal fun blessingDateInput(value: String): String? =
    runCatching { LocalDateTime.parse(value.trim(), dateFormat).atZone(beijing).toOffsetDateTime().toString() }.getOrNull()
internal fun blessingPeriod(start: String, end: String): Boolean {
    val a = blessingDateInput(start)?.let(::blessingInstant) ?: return false
    val b = blessingDateInput(end)?.let(::blessingInstant) ?: return false
    val duration = Duration.between(a, b)
    return duration >= Duration.ofMinutes(1) && duration <= Duration.ofDays(60)
}
internal fun quickBlessings(raw: String): List<String> = raw.split('\n', ';', '；').map { it.trim() }
    .filter { it.isNotEmpty() }.distinct().take(20)
internal fun visibleWishes(rows: List<BlessingWish>) = rows.filterNot { it.hidden }.distinctBy { it.id }
