package de.asdfghasdfgh.ie.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.asdfghasdfgh.ie.R

/** The three-dot menu as a screen of its own, as the stock apps have it. */
@Composable
fun MenuScreen(
    onBack: () -> Unit,
    onMedia: () -> Unit,
    onSelectDevices: () -> Unit,
    onRefresh: () -> Unit,
) {
    Screen(stringResource(R.string.menu_title), onBack) {
        ListRow(stringResource(R.string.media_title), onClick = onMedia)
        ListRow(stringResource(R.string.menu_select_devices), onClick = onSelectDevices)
        ListRow(stringResource(R.string.menu_refresh), onClick = onRefresh)
    }
}
