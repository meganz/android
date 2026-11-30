package mega.privacy.android.feature.mediaplayer.videoplayer.navigation

import android.content.pm.ActivityInfo
import android.os.Parcelable
import androidx.activity.compose.LocalActivity
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import mega.privacy.android.core.sharedcomponents.systemui.DarkSystemBarsEffect
import mega.privacy.android.core.sharedcomponents.systemui.TransparentNavigationBarEffect
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.SystemBarsVisibilityEffect
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.VideoPlayerScreen
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.VideoPlayerViewModel
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerOrientation
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerUiState
import mega.privacy.android.navigation.contract.NavigationHandler

/**
 * Navigation key for the revamped video player screen.
 *
 * Carries only a [launchId] so the back stack stays small; the launch payload itself is held by
 * [VideoPlayerLaunchSourceHolder], which hands it out once.
 *
 * The play queue and subtitle selection are not separate destinations: they are rendered as
 * in-place overlays, so they share this entry's [VideoPlayerViewModel] and therefore one player.
 */
@Serializable
@Parcelize
data class VideoPlayerScreenNavKey(val launchId: String) : NavKey, Parcelable

internal fun EntryProviderScope<NavKey>.videoPlayerScreen(
    navigationHandler: NavigationHandler,
) {
    entry<VideoPlayerScreenNavKey> { navKey ->
        VideoPlayerRoute(
            launchId = navKey.launchId,
            onClose = navigationHandler::back,
        )
    }
}

/**
 * The player for the launch stored under [launchId].
 *
 * @param onClose closes the player, when the user goes back or the launch cannot be played
 * @param onSaveToMegaClick saves the video to MEGA. Null for a video that has a node, which shows
 * its node actions instead.
 */
@Composable
internal fun VideoPlayerRoute(
    launchId: String,
    onClose: () -> Unit,
    onSaveToMegaClick: (() -> Unit)? = null,
) {
    // The picture is black whatever theme the app is in, and the window draws edge to edge,
    // so the bars have to be told; left alone they follow the theme.
    DarkSystemBarsEffect()
    TransparentNavigationBarEffect()

    val viewModel = hiltViewModel<VideoPlayerViewModel, VideoPlayerViewModel.Factory>(
        creationCallback = { factory -> factory.create(launchId) }
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Stop and start rather than pause and resume: the player keeps running behind a dialog or
    // the recents overlay, which is what pausing on every lost focus would wrongly interrupt.
    // Here rather than in the screen, which takes no ViewModel.
    // A configuration change runs this too, because it stops and starts the lifecycle: the
    // video pauses and starts again while the screen is rebuilt. A rotation test on a device
    // showed no interruption, so the round trip is accepted rather than special-cased.
    LifecycleStartEffect(viewModel) {
        viewModel.onScreenForegrounded()
        onStopOrDispose { viewModel.onScreenBackgrounded() }
    }

    // Leaving is the whole response to an unusable launch, and it belongs here rather than in
    // the screen: the screen never takes a navigation handler. Keyed on the decision rather
    // than on the state, so that adding a field that changes while playing does not restart
    // this effect on every emission.
    val launchWasUnusable = uiState is VideoPlayerUiState.InvalidLaunchSource
    LaunchedEffect(launchWasUnusable) {
        if (launchWasUnusable) onClose()
    }

    RequestedOrientationEffect((uiState as? VideoPlayerUiState.Data)?.requestedOrientation)

    // The bars go with the controls, so the picture is uninterrupted once the controls hide.
    // Before the launch resolves there are no controls to follow, and the bars stay.
    SystemBarsVisibilityEffect(
        visible = (uiState as? VideoPlayerUiState.Data)?.areControlsVisible ?: true
    )

    VideoPlayerScreen(
        uiState = uiState,
        onSurfaceReady = viewModel::onSurfaceReady,
        onSurfaceReleased = viewModel::onSurfaceReleased,
        onPlayPauseClick = viewModel::onPlayPauseClick,
        onSeekTo = viewModel::onSeekTo,
        onPreviousClick = viewModel::onPreviousClick,
        onRewindClick = viewModel::onRewindClick,
        onFastForwardClick = viewModel::onFastForwardClick,
        onNextClick = viewModel::onNextClick,
        onPlayerTap = viewModel::onPlayerTap,
        onBackClick = onClose,
        // The menu behind this is the node actions, which are not rebuilt yet. The button is
        // laid out so the bar matches the one that will ship, and does nothing until they are.
        onMoreActionsClick = {},
        onShuffleClick = viewModel::onShuffleClick,
        onRotateClick = viewModel::onRotateClick,
        onFullScreenClick = viewModel::onFullScreenClick,
        onMoreOptionsClick = viewModel::onMoreOptionsClick,
        onMoreOptionsDismiss = viewModel::onMoreOptionsDismissed,
        onPlayQueueClick = viewModel::onPlayQueueClick,
        onQueueBackClick = viewModel::onQueueBackClick,
        onQueueSelectClick = viewModel::onQueueSelectClick,
        onQueueRemoveClick = viewModel::onQueueRemoveClick,
        onQueueItemMove = viewModel::onQueueItemMove,
        onQueueSearchModeChange = viewModel::onQueueSearchModeChange,
        onQueueSearchQueryChange = viewModel::onQueueSearchQueryChange,
        onQueueItemClick = viewModel::onQueueItemClick,
        onSaveToMegaClick = onSaveToMegaClick,
    )
}

/**
 * Locks the activity to [orientation] after the rotate button sets one. When the player closes,
 * restores the orientation that the activity had before the player opened.
 *
 * The rotation recreates the activity, which also disposes this effect. The previous orientation is
 * therefore saved across the recreation, and it is not restored while the activity is destroyed,
 * so that the recreated activity keeps the lock.
 */
@VisibleForTesting
@Composable
internal fun RequestedOrientationEffect(orientation: VideoPlayerOrientation?) {
    val activity = LocalActivity.current ?: return
    val previousOrientation = rememberSaveable { activity.requestedOrientation }
    LaunchedEffect(activity, orientation) {
        orientation?.let { activity.requestedOrientation = it.toActivityOrientation() }
    }
    DisposableEffect(activity) {
        onDispose {
            val lifecycle = (activity as? LifecycleOwner)?.lifecycle
            if (lifecycle?.currentState != Lifecycle.State.DESTROYED) {
                activity.requestedOrientation = previousOrientation
            }
        }
    }
}

private fun VideoPlayerOrientation.toActivityOrientation() = when (this) {
    VideoPlayerOrientation.Portrait -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    VideoPlayerOrientation.Landscape -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
}
