package de.asdfghasdfgh.ie.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mudita.mmd.components.divider.HorizontalDividerMMD
import com.mudita.mmd.components.lazy.LazyColumnMMD
import com.mudita.mmd.components.switcher.SwitchMMD
import com.mudita.mmd.components.text.TextMMD
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD
import de.asdfghasdfgh.ie.BuildConfig
import de.asdfghasdfgh.ie.R
import de.asdfghasdfgh.ie.data.Device
import de.asdfghasdfgh.ie.data.DeviceKind
import de.asdfghasdfgh.ie.data.Failure
import de.asdfghasdfgh.ie.data.MediaCommand
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun ZuhauseApp(viewModel: HomeViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val connection = state.connection
    var settings by rememberSaveable { mutableStateOf(false) }
    var editingConnection by rememberSaveable { mutableStateOf(connection == null) }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var media by rememberSaveable { mutableStateOf(false) }
    var menu by rememberSaveable { mutableStateOf(false) }
    var about by rememberSaveable { mutableStateOf(false) }
    var group by rememberSaveable { mutableStateOf<String?>(null) }

    // Home Assistant is asked again while the screen is on; only a change in the answers
    // reaches the panel.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state.connection) {
        // The demo has a fixed list and no server, so there is nothing to poll.
        if (BuildConfig.DEMO) return@LaunchedEffect
        if (state.connection == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var first = true
            while (isActive) {
                viewModel.refresh(silent = !first)
                first = false
                delay(POLL_MS)
            }
        }
    }

    BackHandler(enabled = settings || selecting || editingConnection || media || menu || about || group != null) {
        when {
            group != null -> group = null
            menu -> menu = false
            media -> media = false
            selecting -> selecting = false
            editingConnection -> editingConnection = false
            about -> about = false
            else -> settings = false
        }
    }

    val mediaState by viewModel.media.collectAsStateWithLifecycle()
    val grouped = state.visibleDevices.filter { it.kind != DeviceKind.MEDIA }.groupBy { it.domain }
    val groupedMedia = state.visibleDevices.filter { it.kind == DeviceKind.MEDIA }
    when {
        group != null -> CategoryScreen(
            domain = group!!,
            devices = if (group == "media_player") groupedMedia else grouped[group] ?: emptyList(),
            onBack = { group = null },
            onToggle = viewModel::toggle,
            onMedia = viewModel::media,
        )
        menu -> MenuScreen(
            onBack = { menu = false },
            onMedia = { menu = false; viewModel.openMedia(); media = true },
            onSelectDevices = { menu = false; selecting = true },
            onRefresh = { menu = false; viewModel.refresh() },
            onAbout = { menu = false; about = true },
            updatedAt = state.updatedAt,
        )
        about -> AboutScreen(onBack = { about = false })
        media -> MediaScreen(
            state = mediaState,
            onBack = { media = false },
            onResetPlayer = viewModel::resetPlayer,
            onPlayer = viewModel::choosePlayer,
            onItem = viewModel::openItem,
            onPlay = viewModel::play,
            onUp = viewModel::mediaUp,
            onCommand = { command -> mediaState.player?.let { viewModel.media(it, command) } },
        )
        selecting -> SelectionScreen(
            state = state,
            onBack = { selecting = false },
            onSave = { ids ->
                viewModel.saveSelection(ids)
                selecting = false
                settings = false
            },
            onRefresh = { viewModel.refresh() },
        )
        editingConnection -> ConnectionScreen(
            connection = connection,
            onBack = { editingConnection = false },
            onConnected = { editingConnection = false },
            onConnect = { address, token, serverAddress ->
                viewModel.connect(address, token, serverAddress)
            },
        )
        settings && connection != null -> SettingsScreen(
            connection = connection,
            onBack = { settings = false },
            onEditConnection = { editingConnection = true },
            onSelectDevices = { selecting = true },
            selectedCount = state.visibleDevices.size,
            totalCount = state.devices.size,
            onDisconnect = {
                viewModel.disconnect()
                settings = false
                editingConnection = true
            },
        )
        else -> HomeScreen(
            state = state,
            onSettings = { settings = true },
            onSelectDevices = { selecting = true },
            onRefresh = { viewModel.refresh() },
            onToggle = viewModel::toggle,
            onMedia = viewModel::media,
            onOpenMedia = { viewModel.openMedia(); media = true },
            onMenu = { menu = true },
            onOpenGroup = { group = it },
        )
    }
}

/** How often the states are read again while the app is on screen. */
private const val POLL_MS = 5_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    state: HomeUiState,
    onSettings: () -> Unit,
    onSelectDevices: () -> Unit,
    onRefresh: () -> Unit,
    onToggle: (Device) -> Unit,
    onMedia: (Device, MediaCommand) -> Unit,
    onOpenMedia: () -> Unit,
    onMenu: () -> Unit,
    onOpenGroup: (String) -> Unit,
) {
    val visible = state.visibleDevices
    val switches = visible.filter { it.kind != DeviceKind.MEDIA }
    val media = visible.filter { it.kind == DeviceKind.MEDIA }
    val listState = rememberLazyListState()

    Screen(stringResource(R.string.app_name), actions = {
        BarIcon(BarIcons.More) { onMenu() }
        // The plus connects a device, as the app's own first step.
        BarIcon(BarIcons.Plus) { onSettings() }
        BarIcon(BarIcons.Settings) { onSettings() }
    }) {
        LazyColumnMMD(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            isScrollbarVisible = listState.canScrollBackward || listState.canScrollForward,
        ) {
            if (state.connection == null) {
                item {
                    Heading(stringResource(R.string.not_connected_title))
                    TextMMD(
                        text = stringResource(R.string.not_connected_body),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    HouseButton(
                        label = stringResource(R.string.connect),
                        onClick = onSettings,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        on = true,
                    )
                }
                return@LazyColumnMMD
            }

            if (state.loading && state.devices.isEmpty()) {
                item {
                    TextMMD(
                        text = stringResource(R.string.loading),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                    )
                }
            }

            state.failure?.let { failure ->
                item(key = "failure") {
                    FailureBlock(failure, onRefresh)
                }
            }

            val groups = switches.groupBy { it.domain }
            // What a home screen is looked at for, most used first.
            val order = listOf(
                "light", "switch", "media_player", "fan", "input_boolean", "scene",
                "script", "automation", "siren", "humidifier", "remote", "water_heater",
            )
            order.forEach { domain ->
                if (domain == "media_player") {
                    if (media.isNotEmpty()) {
                        item(key = "cat-media") {
                            CategoryRow(
                                title = stringResource(R.string.media_heading),
                                detail = stringResource(R.string.group_media_count, media.count { it.state == "playing" }, media.size),
                                onClick = { onOpenGroup("media_player") },
                            )
                        }
                    }
                } else groups[domain]?.let { devices ->
                    item(key = "cat-$domain") {
                        CategoryRow(
                            title = domainLabel(domain),
                            detail = stringResource(R.string.group_on_count, devices.count { it.isOn }, devices.size),
                            onClick = { onOpenGroup(domain) },
                        )
                    }
                }
            }
            (groups.keys - order).sorted().forEach { domain ->
                val devices = groups.getValue(domain)
                item(key = "cat-$domain") {
                    CategoryRow(
                        title = domainLabel(domain),
                        detail = stringResource(R.string.group_on_count, devices.count { it.isOn }, devices.size),
                        onClick = { onOpenGroup(domain) },
                    )
                }
            }

            if (!state.loading && state.failure == null && state.devices.isEmpty()) {
                item(key = "empty") {
                    TextMMD(
                        text = stringResource(R.string.empty),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            } else if (!state.loading && state.failure == null && state.hasSelection && visible.isEmpty()) {
                item(key = "nothing-chosen") {
                    Column(Modifier.padding(vertical = 18.dp)) {
                        TextMMD(
                            text = stringResource(R.string.no_devices_selected),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        HouseButton(
                            label = stringResource(R.string.select_devices_title),
                            onClick = onSelectDevices,
                            modifier = Modifier.padding(top = 10.dp),
                            compact = true,
                        )
                    }
                }
            }
        }

        // The Home Assistant user, in a plain row above the bottom edge.
        state.userName?.let { name ->
            UserRow(name = name, avatar = state.userAvatar)
        }
    }
}

/** A small row: the user's avatar, black and white, then the name beside it. */
@Composable
private fun UserRow(name: String, avatar: ByteArray?) {
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(avatar, name.trim().firstOrNull()?.uppercaseChar()?.toString().orEmpty())
        Spacer(Modifier.width(12.dp))
        TextMMD(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The avatar in the same grey the screen prints in, or a plain circle with the initial. */
@Composable
private fun Avatar(bytes: ByteArray?, initial: String) {
    val image = remember(bytes) {
        bytes?.let { data ->
            runCatching {
                BitmapFactory.decodeByteArray(data, 0, data.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
            modifier = Modifier.size(40.dp).clip(CircleShape),
        )
    } else {
        Box(
            modifier = Modifier.size(40.dp).border(1.dp, Color.Black, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            TextMMD(initial, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/**
 * One category on the home screen: its name and how much of it is on, on one line, so that
 * every category fits the screen without a scroll.
 */
@Composable
private fun CategoryRow(title: String, detail: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextMMD(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(8.dp))
        TextMMD(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    DottedDivider()
}

@Composable
private fun FailureBlock(failure: Failure, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        TextMMD(text = failureText(failure), style = MaterialTheme.typography.bodyMedium)
        HouseButton(
            label = stringResource(R.string.retry),
            onClick = onRetry,
            modifier = Modifier.padding(top = 8.dp),
            compact = true,
        )
    }
}

/** A switch, light, fan or helper: the whole row is the press, the switch says which way. */
@Composable
private fun SwitchRow(device: Device, onToggle: (Device) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clickable(enabled = device.available) { onToggle(device) }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            TextMMD(
                text = device.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextMMD(text = deviceStateText(device), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        }
        Spacer(Modifier.width(12.dp))
        SwitchMMD(
            checked = device.isOn,
            onCheckedChange = null,
            enabled = device.available,
        )
    }
    DottedDivider()
}

/** A media player: what it is doing, then the five presses this app offers. */
@Composable
private fun MediaRow(device: Device, onMedia: (Device, MediaCommand) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        TextMMD(
            text = device.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        TextMMD(text = mediaDetail(device), style = MaterialTheme.typography.bodyMedium, maxLines = 1)

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(HOUSE_GAP)) {
            HouseButton(
                label = stringResource(R.string.quieter),
                onClick = { onMedia(device, MediaCommand.QUIETER) },
                modifier = Modifier.weight(1f),
                compact = true,
                enabled = device.available,
            )
            HouseButton(
                label = stringResource(R.string.louder),
                onClick = { onMedia(device, MediaCommand.LOUDER) },
                modifier = Modifier.weight(1f),
                compact = true,
                enabled = device.available,
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(HOUSE_GAP)) {
            HouseButton(
                label = stringResource(R.string.play),
                onClick = { onMedia(device, MediaCommand.PLAY) },
                modifier = Modifier.weight(1f),
                on = device.state == "playing",
                compact = true,
                enabled = device.available,
            )
            HouseButton(
                label = stringResource(R.string.pause),
                onClick = { onMedia(device, MediaCommand.PAUSE) },
                modifier = Modifier.weight(1f),
                on = device.state == "paused",
                compact = true,
                enabled = device.available,
            )
            HouseButton(
                label = stringResource(R.string.stop),
                onClick = { onMedia(device, MediaCommand.STOP) },
                modifier = Modifier.weight(1f),
                compact = true,
                enabled = device.available,
            )
        }
    }
    HorizontalDividerMMD()
}

/** One category of the home screen: its devices, with the same rows as before. */
@Composable
private fun CategoryScreen(
    domain: String,
    devices: List<Device>,
    onBack: () -> Unit,
    onToggle: (Device) -> Unit,
    onMedia: (Device, MediaCommand) -> Unit,
) {
    Screen(domainLabel(domain), onBack) {
        val listState = rememberLazyListState()
        LazyColumnMMD(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 12.dp),
            state = listState,
            isScrollbarVisible = listState.canScrollBackward || listState.canScrollForward,
        ) {
            items(devices, key = { it.entityId }) { device ->
                if (device.kind == DeviceKind.MEDIA) MediaRow(device, onMedia) else SwitchRow(device, onToggle)
            }
        }
    }
}
