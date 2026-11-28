package de.asdfghasdfgh.ie.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.lazy.LazyColumnMMD
import com.mudita.mmd.components.text.TextMMD
import de.asdfghasdfgh.ie.R
import de.asdfghasdfgh.ie.data.Device
import de.asdfghasdfgh.ie.data.MediaCommand
import de.asdfghasdfgh.ie.data.MediaItem

/**
 * Choose a player, then something from Home Assistant's media browser and play it there.
 * One level at a time, as the browser gives it: a folder opens, a leaf plays.
 */
@Composable
fun MediaScreen(
    state: MediaUiState,
    onBack: () -> Unit,
    onResetPlayer: () -> Unit,
    onPlayer: (Device) -> Unit,
    onItem: (MediaItem) -> Unit,
    onPlay: (MediaItem) -> Unit,
    onUp: () -> Unit,
    onCommand: (de.asdfghasdfgh.ie.data.MediaCommand) -> Unit,
) {
    Screen(
        title = stringResource(R.string.media_title),
        onBack = onBack,
        actions = {
            if (state.playerId != null) {
                BarText(stringResource(R.string.media_choose_player), onResetPlayer)
            }
        },
    ) {
        val listState = rememberLazyListState()
        LazyColumnMMD(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            state = listState,
            isScrollbarVisible = listState.canScrollBackward || listState.canScrollForward,
        ) {
            if (state.playerId == null) {
                item { Heading(stringResource(R.string.media_choose_player)) }
                // Whatever is playing comes first, so the screen opens on it.
                items(
                    state.players.sortedByDescending { it.state == "playing" },
                    key = { it.entityId },
                ) { player ->
                    val playing = player.state == "playing"
                    val now = listOfNotNull(player.mediaTitle, player.mediaArtist).joinToString(" · ")
                    ListRow(
                        title = player.name,
                        detail = if (playing) {
                            listOfNotNull(now.ifEmpty { null }, stringResource(R.string.media_playing_now)).joinToString(" · ")
                        } else null,
                        bold = playing,
                        onClick = { onPlayer(player) },
                    )
                }
            } else {
                state.playerName?.let { name -> item { Heading(name) } }
                state.player?.let { player ->
                    item(key = "controls") { PlayerControls(player, onCommand) }
                }
                if (state.trail.isNotEmpty()) {
                    item { ListRow(stringResource(R.string.back), onClick = onUp) }
                }
                state.failure?.let { failure ->
                    item {
                        TextMMD(
                            text = failureText(failure),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
                if (state.loading && state.items.isEmpty()) {
                    item {
                        TextMMD(
                            text = stringResource(R.string.loading),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        )
                    }
                }
                if (!state.loading && state.failure == null && state.items.isEmpty()) {
                    item {
                        TextMMD(
                            text = stringResource(R.string.media_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        )
                    }
                }
                items(state.items, key = { it.id + it.title }) { item ->
                    ListRow(
                        title = item.title,
                        detail = if (item.canExpand) "›" else null,
                        onClick = { if (item.canPlay) onPlay(item) else onItem(item) },
                    )
                }
                state.playing?.let { title ->
                    item {
                        TextMMD(
                            text = stringResource(R.string.media_playing, title),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                }
            }
        }
    }
}

/** The five presses the home row also offers: quieter, louder, play, pause, stop. */
@Composable
private fun PlayerControls(device: Device, onCommand: (MediaCommand) -> Unit) {
    androidx.compose.foundation.layout.Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        TextMMD(text = mediaDetail(device), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        androidx.compose.foundation.layout.Row(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            HouseButton(stringResource(R.string.quieter), { onCommand(MediaCommand.QUIETER) }, Modifier.weight(1f), compact = true)
            HouseButton(stringResource(R.string.louder), { onCommand(MediaCommand.LOUDER) }, Modifier.weight(1f), compact = true)
        }
        androidx.compose.foundation.layout.Row(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            HouseButton(stringResource(R.string.play), { onCommand(MediaCommand.PLAY) }, Modifier.weight(1f), compact = true)
            HouseButton(stringResource(R.string.pause), { onCommand(MediaCommand.PAUSE) }, Modifier.weight(1f), compact = true)
            HouseButton(stringResource(R.string.stop), { onCommand(MediaCommand.STOP) }, Modifier.weight(1f), compact = true)
        }
    }
}
