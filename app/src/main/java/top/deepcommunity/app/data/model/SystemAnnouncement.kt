package top.deepcommunity.app.data.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement

/** FastAPI's latest-announcement route returns an integer ID or literal null.
 * Some older responses used strings. Never conflate an invalid body with null. */
internal fun Json.decodeSystemAnnouncement(payload: JsonElement?): SystemAnnouncementDto? {
    if (payload == null || payload == JsonNull) return null
    require(payload is JsonObject)
    val id = payload["id"]
    return decodeFromJsonElement<SystemAnnouncementDto>(
        if (id is JsonPrimitive && id != JsonNull && !id.isString)
            JsonObject(payload + ("id" to JsonPrimitive(id.content))) else payload
    )
}
