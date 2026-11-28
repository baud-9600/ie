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

/** One library the app is built from; names stay as they are in every language. */
private data class Library(val name: String, val licence: String)

private val LIBRARIES = listOf(
    Library("Kotlin stdlib", "Apache-2.0"),
    Library("kotlinx.coroutines", "Apache-2.0"),
    Library("OkHttp", "Apache-2.0"),
    Library("Okio", "Apache-2.0"),
    Library("AndroidX Core", "Apache-2.0"),
    Library("AndroidX Activity", "Apache-2.0"),
    Library("AndroidX Lifecycle", "Apache-2.0"),
    Library("Jetpack Compose", "Apache-2.0"),
    Library("Material 3", "Apache-2.0"),
    Library("Mudita MMD", "Apache-2.0"),
)

/** Licences, the libraries behind the app, and where the data goes. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val listState = rememberLazyListState()
    Screen(stringResource(R.string.about_title), onBack) {
        LazyColumnMMD(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            state = listState,
            isScrollbarVisible = listState.canScrollBackward || listState.canScrollForward,
        ) {
            item(key = "app-heading") {
                Heading(stringResource(R.string.about_app_heading))
                TextMMD(
                    text = stringResource(R.string.about_app_licence),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item(key = "libraries-heading") {
                AboutHeading(stringResource(R.string.about_libraries_heading))
            }
            items(LIBRARIES, key = { it.name }) { library ->
                ListRow(title = library.name, detail = library.licence, bold = false)
            }
            item(key = "privacy-heading") {
                AboutHeading(stringResource(R.string.about_privacy_heading))
            }
            item(key = "privacy-body") {
                TextMMD(
                    text = stringResource(R.string.about_privacy_body),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun AboutHeading(text: String) {
    TextMMD(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}
