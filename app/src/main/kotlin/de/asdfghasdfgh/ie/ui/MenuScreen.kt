package de.asdfghasdfgh.ie.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import de.asdfghasdfgh.ie.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The three-dot menu as a screen of its own, as the stock apps have it. */
@Composable
fun MenuScreen(
    onBack: () -> Unit,
    onMedia: () -> Unit,
    onSelectDevices: () -> Unit,
    onRefresh: () -> Unit,
    onAbout: () -> Unit,
    updatedAt: Long?,
) {
    // The time of the last read lives here: the home screen has no room for it.
    val time = updatedAt?.let { at ->
        remember(at) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(at)) }
    }
    Screen(stringResource(R.string.menu_title), onBack) {
        ListRow(stringResource(R.string.media_title), onClick = onMedia)
        ListRow(stringResource(R.string.menu_select_devices), onClick = onSelectDevices)
        ListRow(
            title = stringResource(R.string.menu_refresh),
            detail = time?.let { stringResource(R.string.last_updated, it) },
            onClick = onRefresh,
        )
        ListRow(stringResource(R.string.menu_about), onClick = onAbout)
    }
}
