package de.asdfghasdfgh.ie.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.InetAddress
import java.net.URI
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** What this app knows how to draw and press. */
enum class DeviceKind { SWITCH, LIGHT, MEDIA }

/** One entity from Home Assistant, reduced to what the one screen needs. */
data class Device(
    val entityId: String,
    val name: String,
    val kind: DeviceKind,
    val state: String,
    val volume: Float? = null,
    val muted: Boolean = false,
    val mediaTitle: String? = null,
    val mediaArtist: String? = null,
) {
    val domain: String get() = entityId.substringBefore('.')

    val available: Boolean get() = state != "unavailable" && state != "unknown"

    /** A switch, light or fan that is on. Media players report their own states. */
    val isOn: Boolean get() = state == "on"

    val volumePercent: Int? get() = volume?.let { (it * 100).roundToInt().coerceIn(0, 100) }
}

/** The five presses a media player gets here. */
enum class MediaCommand(val service: String) {
    PLAY("media_play"),
    PAUSE("media_pause"),
    STOP("media_stop"),
    QUIETER("volume_down"),
    LOUDER("volume_up"),
}

/** One entry of Home Assistant's media browser: a folder, or something a player can play. */
data class MediaItem(
    val id: String,
    val title: String,
    val type: String,
    val canPlay: Boolean,
    val canExpand: Boolean,
)

/** The signed-in user: the name to show, and the avatar path when one is set. */
data class HaUser(val name: String, val avatar: String?)

/** Enough to say what went wrong without putting German words in the network layer. */
sealed interface Failure {
    data object Unreachable : Failure
    data object Unauthorized : Failure
    data object NotHomeAssistant : Failure
    data class Http(val code: Int) : Failure
    data object InvalidAddress : Failure
    data object InvalidServerAddress : Failure
    data object MissingToken : Failure
    data object Unexpected : Failure
}

class HaException(val failure: Failure) : Exception()

/** `homeassistant.local:8123` becomes `http://homeassistant.local:8123`. */
fun normalizeBaseUrl(address: String): String {
    var value = address.trim()
    if (value.isEmpty()) return value
    if (!value.contains("://")) value = "http://$value"
    return value.trimEnd('/')
}

fun isValidBaseUrl(address: String): Boolean {
    val value = normalizeBaseUrl(address)
    return try {
        val uri = URI(value)
        (uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)) &&
            !uri.rawAuthority.isNullOrBlank()
    } catch (_: Exception) {
        false
    }
}

/**
 * An optional address to connect to instead of what the phone's DNS says for the name above.
 * The name is still the one in the URL, so its certificate is still checked: only the socket
 * is sent somewhere else. This is for a name that resolves differently inside and outside the
 * house, or for a Home Assistant reached by a local address while its public tunnel is down.
 */
fun isValidServerAddress(address: String): Boolean {
    val value = address.trim()
    if (value.isEmpty()) return false
    return runCatching {
        InetAddress.getByName(value)
        true
    }.getOrDefault(false)
}

/** The handful of REST calls this app makes. */
class HomeAssistant(
    baseUrl: String,
    private val token: String,
    serverAddress: String = "",
) {

    private val baseUrl = normalizeBaseUrl(baseUrl)
    private val targetHost = runCatching { URI(this.baseUrl).host }.getOrNull()
    private val pinnedAddress = serverAddress.trim()
        .takeIf { it.isNotEmpty() }
        ?.let { runCatching { InetAddress.getByName(it) }.getOrNull() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .apply {
            if (pinnedAddress != null) {
                dns(object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> =
                        if (hostname.equals(targetHost, ignoreCase = true)) {
                            listOf(pinnedAddress)
                        } else {
                            Dns.SYSTEM.lookup(hostname)
                        }
                })
            }
        }
        .build()

    /** Asks Home Assistant who it is, before the address and token are kept. */
    suspend fun ping() {
        request("api/")
    }

    suspend fun devices(): List<Device> = parseDevices(request("api/states"))

    suspend fun callService(domain: String, service: String, entityId: String) {
        val body = JSONObject().put("entity_id", entityId).toString()
        request("api/services/$domain/$service", body)
    }

    /**
     * One level of Home Assistant's media browser; null or "" is the top.
     *
     * The browser is a WebSocket command (`media_source/browse_media`), not a REST service:
     * the REST path answers 400. One socket, one command, then closed.
     */
    suspend fun browseMedia(parent: String? = null): List<MediaItem> = withContext(Dispatchers.IO) {
        val latch = CountDownLatch(1)
        var result: List<MediaItem>? = null
        var failed = false
        val url = baseUrl.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://") + "/api/websocket"
        val socket = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                when (JSONObject(text).optString("type")) {
                    "auth_required" -> webSocket.send(
                        JSONObject().put("type", "auth").put("access_token", token).toString(),
                    )
                    "auth_ok" -> webSocket.send(
                        JSONObject()
                            .put("id", 1)
                            .put("type", "media_source/browse_media")
                            .put("media_content_id", parent ?: "")
                            .toString(),
                    )
                    "auth_invalid" -> {
                        failed = true
                        webSocket.close(1000, null)
                        latch.countDown()
                    }
                    "result" -> {
                        try {
                            val answer = JSONObject(text)
                            if (answer.optBoolean("success")) {
                                val children = answer.getJSONObject("result").optJSONArray("children")
                                result = (0 until (children?.length() ?: 0)).mapNotNull { i ->
                                    val o = children?.optJSONObject(i) ?: return@mapNotNull null
                                    MediaItem(
                                        id = o.optString("media_content_id"),
                                        title = o.optString("title"),
                                        type = o.optString("media_content_type"),
                                        canPlay = o.optBoolean("can_play"),
                                        canExpand = o.optBoolean("can_expand"),
                                    )
                                }
                            } else {
                                failed = true
                            }
                        } finally {
                            webSocket.close(1000, null)
                            latch.countDown()
                        }
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                failed = true
                latch.countDown()
            }
        })
        try {
            latch.await(10, TimeUnit.SECONDS)
        } finally {
            socket.cancel()
        }
        if (failed || result == null) throw HaException(Failure.Unexpected)
        result!!
    }

    suspend fun playMedia(entityId: String, item: MediaItem) {
        val body = JSONObject()
            .put("entity_id", entityId)
            .put("media_content_id", item.id)
            .put("media_content_type", item.type)
            .toString()
        request("api/services/media_player/play_media", body)
    }

    /**
     * The user the token belongs to. Home Assistant has no REST path for this: right after
     * `auth_ok` the WebSocket answers `auth/current_user`. One socket, one question, then
     * closed; the caller keeps the answer and does not ask on every poll.
     */
    suspend fun currentUser(): HaUser? = withContext(Dispatchers.IO) {
        val latch = CountDownLatch(1)
        var user: HaUser? = null
        val url = baseUrl.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://") + "/api/websocket"
        val socket = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                when (JSONObject(text).optString("type")) {
                    "auth_required" -> webSocket.send(
                        JSONObject().put("type", "auth").put("access_token", token).toString(),
                    )
                    "auth_ok" -> webSocket.send(
                        JSONObject()
                            .put("id", 1)
                            .put("type", "auth/current_user")
                            .toString(),
                    )
                    "auth_invalid" -> {
                        webSocket.close(1000, null)
                        latch.countDown()
                    }
                    "result" -> {
                        try {
                            val answer = JSONObject(text)
                            if (answer.optBoolean("success")) {
                                val result = answer.optJSONObject("result")
                                val name = listOf("name", "display_name", "username")
                                    .firstNotNullOfOrNull { key ->
                                        result?.optString(key)?.takeIf { it.isNotBlank() }
                                    }
                                if (name != null) {
                                    user = HaUser(
                                        name = name,
                                        avatar = result?.optString("avatar")?.takeIf { it.isNotBlank() },
                                    )
                                }
                            }
                        } finally {
                            webSocket.close(1000, null)
                            latch.countDown()
                        }
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                latch.countDown()
            }
        })
        try {
            latch.await(10, TimeUnit.SECONDS)
        } finally {
            socket.cancel()
        }
        user
    }

    /** The avatar image behind a path from [currentUser]; the token is needed for it too. */
    suspend fun avatar(path: String): ByteArray? = withContext(Dispatchers.IO) {
        val url = if (path.startsWith("http://") || path.startsWith("https://")) {
            path
        } else {
            "$baseUrl/${path.trimStart('/')}"
        }
        try {
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.bytes() else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun request(path: String, body: String? = null): String = withContext(Dispatchers.IO) {
        if (baseUrl.isEmpty()) throw HaException(Failure.InvalidAddress)
        val builder = try {
            Request.Builder()
                .url("$baseUrl/$path")
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
        } catch (_: IllegalArgumentException) {
            throw HaException(Failure.InvalidAddress)
        }
        if (body == null) {
            builder.get()
        } else {
            builder.post(body.toRequestBody(JSON))
        }

        try {
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    throw HaException(
                        when (response.code) {
                            401, 403 -> Failure.Unauthorized
                            404 -> Failure.NotHomeAssistant
                            else -> Failure.Http(response.code)
                        },
                    )
                }
                response.body?.string().orEmpty()
            }
        } catch (e: HaException) {
            throw e
        } catch (_: IOException) {
            throw HaException(Failure.Unreachable)
        }
    }

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}

/**
 * The states Home Assistant publishes, keeping the four kinds of thing this app can use and
 * leaving the rest (sensors, scripts, automations, the phone it runs on) out of the list.
 */
/** Domains whose entities take turn_on and turn_off. */
private val TOGGLE_DOMAINS = setOf(
    "switch", "light", "fan", "input_boolean", "automation", "script", "scene",
    "siren", "humidifier", "remote", "water_heater", "media_player",
)

fun parseDevices(json: String): List<Device> {
    val array = JSONArray(json)
    val devices = ArrayList<Device>(array.length())
    for (i in 0 until array.length()) {
        val entity = array.optJSONObject(i) ?: continue
        val id = entity.optString("entity_id")
        if (id.isBlank() || '.' !in id) continue

        val domain = id.substringBefore('.')
        val state = entity.optString("state", "unknown")
        // Anything Home Assistant switches on and off; sensors and trackers say on/off too,
        // but take no turn_on, so they stay out by domain.
        val kind = when {
            domain == "media_player" -> DeviceKind.MEDIA
            domain in TOGGLE_DOMAINS && (state == "on" || state == "off") ->
                if (domain == "light") DeviceKind.LIGHT else DeviceKind.SWITCH
            else -> continue
        }

        val attributes = entity.optJSONObject("attributes")
        val name = attributes?.optString("friendly_name")?.takeIf { it.isNotBlank() } ?: id
        val volume = if (kind == DeviceKind.MEDIA) {
            attributes?.optDouble("volume_level", Double.NaN)?.takeUnless { it.isNaN() }?.toFloat()
        } else {
            null
        }
        val muted = attributes?.optBoolean("is_volume_muted", false) ?: false
        val mediaTitle = attributes?.optString("media_title")?.takeIf { it.isNotBlank() }
        val mediaArtist = attributes?.optString("media_artist")?.takeIf { it.isNotBlank() }

        devices += Device(
            entityId = id,
            name = name,
            kind = kind,
            state = state,
            volume = volume,
            muted = muted,
            mediaTitle = mediaTitle,
            mediaArtist = mediaArtist,
        )
    }
    return devices.sortedBy { it.name.lowercase(Locale.GERMAN) }
}
