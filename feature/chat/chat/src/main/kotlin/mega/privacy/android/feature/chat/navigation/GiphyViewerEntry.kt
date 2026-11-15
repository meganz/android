package mega.privacy.android.feature.chat.navigation

import androidx.compose.runtime.remember
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.feature.chat.components.message.giphy.giphyUrl
import mega.privacy.android.feature.chat.giphy.view.GiphyViewerScreen
import mega.privacy.android.navigation.destination.GiphyViewerNavKey

/**
 * Registers the [GiphyViewerNavKey] destination, which shows the giphy of a chat message full
 * screen.
 *
 * The source goes through [giphyUrl] again, because any caller can create the key and the
 * sender's client writes the source. A source that is not on the MEGA Giphy endpoint shows no
 * image. The screen is always dark, the same as the legacy giphy viewer.
 */
fun EntryProviderScope<NavKey>.giphyViewerScreen() {
    entry<GiphyViewerNavKey> { key ->
        val imageUrl = remember(key.src) { giphyUrl(key.src) }
        AndroidTheme(isDark = true, useLegacyStatusBarColor = false) {
            GiphyViewerScreen(
                imageUrl = imageUrl,
                title = key.title,
                showSendButton = false,
                onSend = {},
            )
        }
    }
}
