package mega.privacy.android.feature.mediaplayer.videoplayer.navigation

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.dialogs.BasicSpinnerDialog
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.ExternalVideoPlayerViewModel
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.ExternalVideoPlayerNavKey
import mega.privacy.android.navigation.destination.LoginNavKey
import mega.privacy.android.navigation.destination.ShareFilesToMegaNavKey
import mega.privacy.android.navigation.destination.contentKey
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Plays a video that another app sent to MEGA, as a destination of the MegaActivity that received
 * it, as the image viewer does.
 *
 * Login and "Save to MEGA" are destinations of the same back stack, so that Back from them returns
 * to the video. Back from the video closes the activity, so that the user returns to the app that
 * sent the video.
 */
internal fun EntryProviderScope<NavKey>.externalVideoPlayerScreen(
    navigationHandler: NavigationHandler,
) {
    entry<ExternalVideoPlayerNavKey>(clazzContentKey = ExternalVideoPlayerNavKey::contentKey) { key ->
        val activity = LocalActivity.current
        val context = LocalContext.current
        val viewModel =
            hiltViewModel<ExternalVideoPlayerViewModel, ExternalVideoPlayerViewModel.Factory>(
                creationCallback = {
                    it.create(
                        key = key,
                        fileProviderAuthority = context.packageName + FILE_PROVIDER_SUFFIX,
                    )
                }
            )
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val closePlayer: () -> Unit = { activity?.finish() ?: navigationHandler.back() }

        BackHandler(onBack = closePlayer)

        VideoPlayerRoute(
            launchId = uiState.launchId,
            onClose = closePlayer,
            onSaveToMegaClick = viewModel::onSaveToMegaClick,
        )

        if (uiState.isPreparingSave) {
            BasicSpinnerDialog(
                contentText = stringResource(sharedR.string.video_editor_preparing_dialog_title),
                // The copy of a large video can take a long time, so Back must stop it.
                dismissOnBackPress = true,
                onDismiss = viewModel::onCancelSave,
            )
        }

        EventEffect(
            event = uiState.saveEvent,
            onConsumed = viewModel::onSaveEventConsumed,
        ) { request ->
            navigationHandler.navigate(ShareFilesToMegaNavKey(listOf(UriPath(request.copyUri))))
            // The navigation handler queues the upload while the user is logged out, but it
            // shows login only when the back stack is empty. Login must be pushed here, so that
            // Back from login returns to the video.
            if (!request.isLoggedIn) navigationHandler.navigate(LoginNavKey())
        }
    }
}

private const val FILE_PROVIDER_SUFFIX = ".providers.fileprovider"
