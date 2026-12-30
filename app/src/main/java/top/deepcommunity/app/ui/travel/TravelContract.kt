package top.deepcommunity.app.ui.travel

import kotlinx.serialization.Serializable
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.SendMessageRequest
import top.deepcommunity.app.data.model.UploadImageResponse

@Serializable data class TravelCity(val id: String, val name: String, val title: String,
    val place: String, val gift: String, val rare: String, val animal: String, val region: String, val story: String? = null, val second: String? = null)
@Serializable data class TravelStamp(val visits: Int = 0, val rare: Int = 0, val gift: Int = 0,
    val misses: Int = 0, val first: Long = 0, val second: Boolean = false, val marks: List<String> = emptyList())
@Serializable data class TravelTrip(val city: String, val start: Long, val end: Long, val hours: Int,
    val gear: List<String> = emptyList(), val queue: List<String> = emptyList(), val base: Int? = null,
    val ticket: Boolean = false, val companion: String? = null)
@Serializable data class TravelLetter(val city: String, val start: Long, val end: Long, val hours: Int,
    val number: Int, val story: String, val star: Boolean = false, val rare: Int = 0, val gift: Int = 0,
    val coins: Long = 0, val art: String? = null, val postmark: String? = null, val weather: String? = null, val companion: String? = null)
@Serializable data class TravelOfficeState(
    val version: Int, val now: Long, val balance: Long, val base: Int,
    val cities: Map<String, TravelCity> = emptyMap(), val routes: Map<String, String>, val prices: Map<String, Int>,
    val owned: List<String> = emptyList(), val meals: Int = 0, val stamps: Map<String, TravelStamp> = emptyMap(),
    val trip: TravelTrip? = null, val count: Int = 0, val tickets: Int = 0, val unread: Int = 0,
    val decor: List<String> = emptyList(), val display: List<String> = emptyList(), val letters: List<TravelLetter> = emptyList(),
    val bonds: Map<String, Int> = emptyMap()
)
@OptIn(ExperimentalSerializationApi::class)
@Serializable data class TravelAction(val op: String, val version: Int = -1, val item: String = "",
    val hours: Int = 2, val gear: Set<String> = emptySet(), val queue: List<String> = emptyList(), val ticket: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("has_catalog") val hasCatalog: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val companion: String = "")
@Serializable data class TravelShareRoom(val id: String, val name: String, @SerialName("is_member") val isMember: Boolean = false)

interface TravelApi {
    @POST("api/travel/office") suspend fun office(@Tag session: EditorSession, @Body action: TravelAction): Response<TravelOfficeState>
    @GET("api/travel/letters") suspend fun letters(@Tag session: EditorSession, @Query("before") before: Int,
        @Query("starred") starred: Boolean, @Query("city") city: String): Response<List<TravelLetter>>
    @GET("api/chat/groups") suspend fun rooms(@Tag session: EditorSession): Response<List<TravelShareRoom>>
    @Streaming @GET("assets/travel/{city}.webp") suspend fun artwork(@Tag session: EditorSession,
        @Path("city") city: String): Response<ResponseBody>
    @Streaming @GET("assets/travel/{city}-preview.webp") suspend fun preview(@Tag session: EditorSession,
        @Path("city") city: String): Response<ResponseBody>
    @Streaming @Headers("Cache-Control: no-store") @GET("api/travel/original/{art}") suspend fun original(@Tag session: EditorSession,
        @Path("art") art: String): Response<ResponseBody>
    @Multipart @POST("api/posts/upload-image") suspend fun upload(@Tag session: EditorSession, @Part file: MultipartBody.Part): Response<UploadImageResponse>
    @POST("api/chat/groups/{room}/messages") suspend fun send(@Tag session: EditorSession, @Path("room") room: String,
        @Body message: SendMessageRequest): Response<ChatMessageDto>
}

internal val travelHours = listOf(2, 4, 8, 12)
private val safeCity = Regex("^[a-z0-9-]{1,32}$")
internal fun travelArt(key: String, small: Boolean = true): String? =
    key.takeIf(safeCity::matches)?.let { Constants.BASE_URL + "assets/travel/" + it + (if (small) "-sm" else "") + ".webp" }
internal fun canTravel(state: TravelOfficeState, city: String): Boolean =
    state.trip == null && state.routes[city]?.let { it.isEmpty() || (it == "重游券" && state.tickets > 0) } == true
internal fun queuedTravelCities(state: TravelOfficeState): List<TravelCity> =
    state.cities.values.filter { state.routes[it.id] == "" && it.region !in setOf("元旦", "春节", "中秋") }
internal fun TravelOfficeState.passportAvailable(): Boolean = cities.values.any { !it.second.isNullOrBlank() }
internal fun TravelOfficeState.companions(): List<String> = stamps.entries.filter { it.value.visits > 0 }
    .mapNotNull { cities[it.key]?.animal?.takeIf(String::isNotBlank) }.distinct().sorted()
internal fun TravelOfficeState.knownCompanion(name: String): Boolean = passportAvailable() && name in companions()
internal fun TravelOfficeState.withCatalog(previous: TravelOfficeState?): TravelOfficeState =
    if (cities.isNotEmpty() || previous == null || routes.keys != previous.cities.keys) this else copy(cities = previous.cities)
internal fun TravelOfficeState.payload(action: TravelAction): TravelAction = action.copy(
    version = version, hasCatalog = passportAvailable() && action.op != "sync",
    companion = action.companion.takeIf { action.op == "go" && knownCompanion(it) }.orEmpty())
internal fun letterArt(city: TravelCity, letter: TravelLetter): String =
    if (letter.art == "${city.id}-return" && !city.second.isNullOrBlank()) letter.art else city.id
internal fun cardTitle(city: TravelCity, art: String): String =
    if (art == "${city.id}-return") city.second ?: city.title else city.title
internal fun TravelOfficeState.canDownload(art: String): Boolean {
    if (!passportAvailable() || !safeCity.matches(art)) return false
    val city = cities[art] ?: cities[art.removeSuffix("-return")]?.takeIf { art == "${it.id}-return" && !it.second.isNullOrBlank() } ?: return false
    val stamp = stamps[city.id] ?: return false
    return stamp.visits > 0 && (art == city.id || stamp.second)
}
internal fun travelPreview(key: String): String? = key.takeIf(safeCity::matches)?.let {
    Constants.BASE_URL + "assets/travel/" + it + "-preview.webp"
}
internal fun passportCards(state: TravelOfficeState): Int = state.cities.values.sumOf { if (it.second.isNullOrBlank()) 1 else 2 }
internal fun collectedCards(state: TravelOfficeState): Int = state.cities.values.sumOf {
    val stamp = state.stamps[it.id]
    if (stamp == null || stamp.visits <= 0) 0 else if (stamp.second && !it.second.isNullOrBlank()) 2 else 1
}
internal fun passportSearch(cities: Collection<TravelCity>, query: String, region: String = "全部"): List<TravelCity> {
    val terms = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return cities.filter { city ->
        (region == "全部" || city.region == region) && terms.all { term ->
            listOf(city.name, city.place, city.animal, city.gift, city.rare, city.title, city.second.orEmpty(), city.id)
                .any { it.contains(term, ignoreCase = true) }
        }
    }
}
internal fun publicTravelMessage(city: TravelCity, letter: TravelLetter, art: String): String =
    "【D小妹旅行邮局 · ${city.name}】${cardTitle(city, letterArt(city, letter))}\n${letter.story}\n$art"

internal val travelShop = linkedMapOf(
    "meal" to ("蜂蜜便当" to "一次性饮食 · 野餐日记"),
    "bag" to ("双层背包" to "永久用品 · 特产翻倍"),
    "charm" to ("风铃护符" to "永久用品 · 风铃寄语"),
    "case" to ("贴纸行李箱" to "小屋装饰"),
    "cloth" to ("野餐桌布" to "小屋装饰"),
    "window" to ("星光窗景" to "小屋装饰"),
    "lagoon" to ("海风来信" to "收藏主题 · 三亚海岸"),
    "sakura" to ("花见小径" to "收藏主题 · 京都春樱"),
    "dusk" to ("大漠晚星" to "收藏主题 · 敦煌暮色"),
)
internal val travelDecor = setOf("case", "cloth", "window", "lagoon", "sakura", "dusk")
internal val travelTheme = mapOf("lagoon" to "sanya", "sakura" to "kyoto", "dusk" to "dunhuang")

internal fun isTravelPng(bytes: ByteArray): Boolean =
    bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(byteArrayOf(
        0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a))

internal fun passportTitle(count: Int): String = when {
    count >= 100 -> "百城邮差"
    count >= 50 -> "远方收藏家"
    count >= 20 -> "环游信使"
    count >= 5 -> "见习邮差"
    else -> "初次启程"
}
internal fun nextTravelCandidates(state: TravelOfficeState): List<TravelCity> {
    val available = queuedTravelCities(state)
    return available.filter { (state.stamps[it.id]?.visits ?: 0) == 0 }.ifEmpty { available }
}
