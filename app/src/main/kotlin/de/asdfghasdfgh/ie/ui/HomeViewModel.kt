package de.asdfghasdfgh.ie.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.asdfghasdfgh.ie.BuildConfig
import de.asdfghasdfgh.ie.data.Connection
import de.asdfghasdfgh.ie.data.Demo
import de.asdfghasdfgh.ie.data.Device
import de.asdfghasdfgh.ie.data.DeviceKind
import de.asdfghasdfgh.ie.data.MediaItem
import de.asdfghasdfgh.ie.data.Failure
import de.asdfghasdfgh.ie.data.HaException
import de.asdfghasdfgh.ie.data.HomeAssistant
import de.asdfghasdfgh.ie.data.MediaCommand
import de.asdfghasdfgh.ie.data.Prefs
import de.asdfghasdfgh.ie.data.isValidBaseUrl
import de.asdfghasdfgh.ie.data.isValidServerAddress
import de.asdfghasdfgh.ie.data.normalizeBaseUrl
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

data class HomeUiState(
    val connection: Connection? = null,
    val devices: List<Device> = emptyList(),
    val loading: Boolean = false,
    val failure: Failure? = null,
    val updatedAt: Long? = null,
    /** The name of the Home Assistant user, or null until it was read or if it cannot be. */
    val userName: String? = null,
    /** The user's avatar as cached bytes; null when there is none. */
    val userAvatar: ByteArray? = null,
    /** The chosen entity ids; [hasSelection] is false while every supported one is shown. */
    val selectedIds: Set<String> = emptySet(),
    val hasSelection: Boolean = false,
) {
    /** What the one screen shows: all supported devices, or only those chosen. */
    /** Only the entities that were ticked in Select devices; an empty choice shows nothing. */
    val visibleDevices: List<Device>
        get() = devices.filter { it.entityId in selectedIds }
}

/** One screen's worth of state, and the handful of calls that change it. */
class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val start =
        if (BuildConfig.DEMO) Demo.connection else Prefs.load(application).takeIf { it.usable }
    // The demo pre-ticks every invented entity: the screen draws only the chosen ones, and a
    // stored choice from the real app's install must not leak in.
    private val savedSelection = if (BuildConfig.DEMO) null else Prefs.selection(application)
    private val demoIds = if (BuildConfig.DEMO) Demo.devices.map { it.entityId }.toSet() else emptySet()
    private val _state = MutableStateFlow(
        HomeUiState(
            connection = start,
            devices = if (BuildConfig.DEMO) Demo.devices else emptyList(),
            selectedIds = if (BuildConfig.DEMO) demoIds else savedSelection.orEmpty(),
            hasSelection = savedSelection != null,
            updatedAt = if (BuildConfig.DEMO) System.currentTimeMillis() else null,
            userName = if (BuildConfig.DEMO) {
                Demo.USER_NAME
            } else {
                if (start == null) null else Prefs.userName(application)
            },
            userAvatar = if (BuildConfig.DEMO) {
                null
            } else {
                if (start == null) null else Prefs.avatar(application)
            },
        ),
    )
    val state = _state.asStateFlow()

    init {
        // One socket per start, not one per poll: the row can wait for the first read while
        // the cached name and avatar are already on screen. The demo has neither to read.
        if (start != null && !BuildConfig.DEMO) readUser(start)
    }

    /** One request at a time: a poll and a press must not race each other. */
    private val gate = Mutex()

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch { fetch(showSpinner = !silent) }
    }

    /**
     * Checks the address and token against Home Assistant, and keeps them only if it answers.
     * Returns the failure to show in the form, or null when the connection is good.
     */
    suspend fun connect(address: String, token: String, serverAddress: String): Failure? {
        // Nothing to check against: the demo keeps its own invented connection.
        if (BuildConfig.DEMO) return null

        val baseUrl = normalizeBaseUrl(address)
        if (!isValidBaseUrl(baseUrl)) return Failure.InvalidAddress
        val secret = token.trim()
        if (secret.isEmpty()) return Failure.MissingToken
        val pin = serverAddress.trim()
        if (pin.isNotEmpty() && !isValidServerAddress(pin)) return Failure.InvalidServerAddress

        return try {
            HomeAssistant(baseUrl, secret, pin).ping()
            val connection = Connection(baseUrl, secret, pin)
            Prefs.save(getApplication(), connection)
            _state.update {
                it.copy(
                    connection = connection,
                    devices = emptyList(),
                    loading = true,
                    failure = null,
                    updatedAt = null,
                )
            }
            fetch(showSpinner = false)
            readUser(connection)
            null
        } catch (e: Exception) {
            failureOf(e)
        }
    }

    /** Reads the user and the avatar once; a failure leaves the cached pair in place. */
    private fun readUser(connection: Connection) {
        viewModelScope.launch {
            val home = HomeAssistant(connection.baseUrl, connection.token, connection.serverAddress)
            val user = runCatching { home.currentUser() }.getOrNull() ?: return@launch
            Prefs.saveUserName(getApplication(), user.name)
            _state.update { it.copy(userName = user.name) }

            val avatarPath = user.avatar
            if (avatarPath == null) {
                Prefs.clearAvatar(getApplication())
                _state.update { it.copy(userAvatar = null) }
            } else {
                val bytes = runCatching { home.avatar(avatarPath) }.getOrNull() ?: return@launch
                Prefs.saveAvatar(getApplication(), bytes)
                _state.update { it.copy(userAvatar = bytes) }
            }
        }
    }

    fun disconnect() {
        Prefs.clearConnection(getApplication())
        // The choice of entities is kept: signing in again to the same house restores it.
        _state.update {
            it.copy(
                connection = null,
                devices = emptyList(),
                loading = false,
                failure = null,
                updatedAt = null,
                userName = null,
                userAvatar = null,
            )
        }
    }

    /** Keeps the chosen entities and shows only those on the one screen from now on. */
    fun saveSelection(entityIds: Set<String>) {
        Prefs.saveSelection(getApplication(), entityIds)
        _state.update { it.copy(selectedIds = entityIds, hasSelection = true) }
    }

    /** A switch, light, fan or input_boolean: immediately the other way, then told to be. */
    fun toggle(device: Device) {
        // The demo only flips its own copy; there is nothing to tell.
        if (BuildConfig.DEMO) {
            replaceState(device.entityId, if (device.state == "on") "off" else "on")
            return
        }

        val connection = _state.value.connection ?: return
        val before = device.state
        val after = if (before == "on") "off" else "on"
        replaceState(device.entityId, after)

        viewModelScope.launch {
            try {
                HomeAssistant(connection.baseUrl, connection.token, connection.serverAddress)
                    .callService(device.domain, "toggle", device.entityId)
                delay(450)
                fetch(showSpinner = false)
            } catch (e: Exception) {
                replaceState(device.entityId, before)
                _state.update { it.copy(failure = failureOf(e)) }
            }
        }
    }

    fun media(device: Device, command: MediaCommand) {
        if (BuildConfig.DEMO) {
            demoMedia(device, command)
            return
        }

        val connection = _state.value.connection ?: return
        val before = device.state
        // Play, pause and stop can be shown at once; volume is left to Home Assistant, which
        // knows the step its player takes.
        val optimistic = when (command) {
            MediaCommand.PLAY -> "playing"
            MediaCommand.PAUSE -> "paused"
            MediaCommand.STOP -> "idle"
            MediaCommand.QUIETER, MediaCommand.LOUDER -> null
        }
        if (optimistic != null) replaceState(device.entityId, optimistic)

        viewModelScope.launch {
            try {
                HomeAssistant(connection.baseUrl, connection.token, connection.serverAddress)
                    .callService("media_player", command.service, device.entityId)
                delay(400)
                fetch(showSpinner = false)
            } catch (e: Exception) {
                if (optimistic != null) replaceState(device.entityId, before)
                _state.update { it.copy(failure = failureOf(e)) }
            }
        }
    }

    private suspend fun fetch(showSpinner: Boolean) {
        // The demo's list is fixed; neither a poll nor a refresh may reach out.
        if (BuildConfig.DEMO) return

        val connection = _state.value.connection ?: return
        gate.withLock {
            if (showSpinner) _state.update { it.copy(loading = true) }
            try {
                val devices = HomeAssistant(connection.baseUrl, connection.token, connection.serverAddress).devices()
                _state.update {
                    it.copy(
                        devices = devices,
                        loading = false,
                        failure = null,
                        updatedAt = System.currentTimeMillis(),
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, failure = failureOf(e)) }
            }
        }
    }

    // --- Media, from Home Assistant's media browser ---

    private val _media = MutableStateFlow(MediaUiState())
    val media = _media.asStateFlow()

    fun openMedia() {
        _media.value = MediaUiState(players = _state.value.devices.filter { it.kind == DeviceKind.MEDIA })
    }

    fun choosePlayer(device: Device) {
        _media.update { it.copy(player = device, playerId = device.entityId, playerName = device.name, trail = emptyList(), items = emptyList()) }
        browseTo(null)
    }

    fun openItem(item: MediaItem) = browseTo(item)

    fun mediaUp() {
        val trail = _media.value.trail.dropLast(1)
        _media.update { it.copy(trail = trail) }
        browseTo(trail.lastOrNull())
    }

    fun resetPlayer() {
        _media.update { it.copy(player = null, playerId = null, playerName = null, trail = emptyList(), items = emptyList()) }
        if (BuildConfig.DEMO) {
            _media.update { it.copy(players = _state.value.devices.filter { d -> d.kind == DeviceKind.MEDIA }) }
            return
        }
        // The player list is a snapshot; read the states again so what plays is marked at once.
        viewModelScope.launch {
            fetch(showSpinner = false)
            _media.update { it.copy(players = _state.value.devices.filter { d -> d.kind == DeviceKind.MEDIA }) }
        }
    }

    fun play(item: MediaItem) {
        val current = _media.value
        val player = current.playerId ?: return
        if (BuildConfig.DEMO) {
            _media.update { it.copy(playing = item.title, failure = null) }
            updateDemoPlayer(player) { it.copy(state = "playing", mediaTitle = item.title) }
            return
        }
        val connection = _state.value.connection ?: return
        viewModelScope.launch {
            _media.update { it.copy(playing = item.title, failure = null) }
            try {
                HomeAssistant(connection.baseUrl, connection.token, connection.serverAddress)
                    .playMedia(player, item)
                delay(400)
                fetch(showSpinner = false)
            } catch (e: Exception) {
                _media.update { it.copy(playing = null, failure = failureOf(e)) }
            }
        }
    }

    private fun browseTo(item: MediaItem?) {
        if (BuildConfig.DEMO) {
            if (item != null) _media.update { it.copy(trail = it.trail + item) }
            _media.update { it.copy(items = Demo.browse(item?.id), loading = false, failure = null) }
            return
        }

        val connection = _state.value.connection ?: return
        if (item != null) _media.update { it.copy(trail = it.trail + item) }
        _media.update { it.copy(loading = true, failure = null) }
        viewModelScope.launch {
            try {
                val items = HomeAssistant(connection.baseUrl, connection.token, connection.serverAddress)
                    .browseMedia(item?.id)
                _media.update { it.copy(items = items, loading = false) }
            } catch (e: Exception) {
                _media.update { it.copy(loading = false, failure = failureOf(e)) }
            }
        }
    }

    // --- The demo's own presses ---

    /** A press in the demo: the invented state moves, no service is called. */
    private fun demoMedia(device: Device, command: MediaCommand) {
        when (command) {
            MediaCommand.PLAY -> updateDemoPlayer(device.entityId) { it.copy(state = "playing") }
            MediaCommand.PAUSE -> updateDemoPlayer(device.entityId) { it.copy(state = "paused") }
            MediaCommand.STOP -> updateDemoPlayer(device.entityId) { it.copy(state = "idle") }
            MediaCommand.QUIETER, MediaCommand.LOUDER -> {
                val current = _state.value.devices.firstOrNull { it.entityId == device.entityId }
                val step = if (command == MediaCommand.LOUDER) DEMO_VOLUME_STEP else -DEMO_VOLUME_STEP
                val volume = ((current?.volume ?: 0.5f) + step).coerceIn(0f, 1f)
                updateDemoPlayer(device.entityId) { it.copy(volume = volume) }
            }
        }
    }

    /** Demo only: one entity changes in the home list and in the media screen's snapshots. */
    private fun updateDemoPlayer(entityId: String, change: (Device) -> Device) {
        _state.update { current ->
            current.copy(devices = current.devices.map { if (it.entityId == entityId) change(it) else it })
        }
        _media.update { current ->
            current.copy(
                players = current.players.map { if (it.entityId == entityId) change(it) else it },
                player = current.player?.let { if (it.entityId == entityId) change(it) else it },
            )
        }
    }

    private fun replaceState(entityId: String, state: String) {
        _state.update { current ->
            current.copy(
                devices = current.devices.map {
                    if (it.entityId == entityId) it.copy(state = state) else it
                },
            )
        }
    }

    private fun failureOf(e: Throwable): Failure = when (e) {
        is HaException -> e.failure
        is IllegalArgumentException -> Failure.InvalidAddress
        is IOException -> Failure.Unreachable
        else -> Failure.Unexpected
    }

    private companion object {
        /** One press of Quieter or Louder in the demo, the step Home Assistant usually takes. */
        const val DEMO_VOLUME_STEP = 0.05f
    }
}

/** What the media screen shows: a player, then one level of Home Assistant's browser. */
data class MediaUiState(
    val players: List<Device> = emptyList(),
    val playerId: String? = null,
    val playerName: String? = null,
    val player: Device? = null,
    val items: List<MediaItem> = emptyList(),
    val trail: List<MediaItem> = emptyList(),
    val loading: Boolean = false,
    val failure: Failure? = null,
    val playing: String? = null,
)
