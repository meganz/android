package mega.privacy.android.feature.mediaplayer.navigation

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.mediaplayer.presentation.ExternalAudioPlayerViewModel
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.ExternalAudioPlayerNavKey
import mega.privacy.android.navigation.destination.contentKey

/**
 * Plays an audio file that another app sent to MEGA, as a destination of the MegaActivity that
 * received it, as the video player does.
 *
 * Login and "Save to MEGA" are destinations of the same back stack, so that Back from them returns
 * to the player. Closing the player closes the activity, so that the user returns to the app that
 * sent the file. Playback continues in the background, with the notification controls.
 */
internal fun EntryProviderScope<NavKey>.externalAudioPlayerScreen(
    navigationHandler: NavigationHandler,
    launchSourceHolder: AudioPlayerLaunchSourceHolder,
    onTransfer: (TransferTriggerEvent) -> Unit,
) {
    entry<ExternalAudioPlayerNavKey>(clazzContentKey = ExternalAudioPlayerNavKey::contentKey) { key ->
        val activity = LocalActivity.current
        val viewModel =
            hiltViewModel<ExternalAudioPlayerViewModel, ExternalAudioPlayerViewModel.Factory>(
                creationCallback = { it.create(key) }
            )
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        AudioPlayerRoute(
            launchId = uiState.launchId,
            navigationHandler = navigationHandler,
            launchSourceHolder = launchSourceHolder,
            onTransfer = onTransfer,
            onClose = { activity?.finish() ?: navigationHandler.back() },
            isExternalLaunch = true,
        )
    }
}
