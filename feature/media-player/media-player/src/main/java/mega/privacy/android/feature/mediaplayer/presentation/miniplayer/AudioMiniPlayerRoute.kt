package mega.privacy.android.feature.mediaplayer.presentation.miniplayer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.privacy.android.feature.mediaplayer.presentation.AudioPlayerErrorDialog

/**
 * Stateful entry point of the Compose mini player.
 *
 * Renders nothing while no playback session exists, so a host can place it unconditionally.
 *
 * Announces a terminal playback error while it is on screen, because the player screen that owns
 * the same dialog only claims one while it is showing.
 *
 * Opening the full-screen player and closing the session are both left to the host: the
 * destination belongs to the app module, and ending a session means stopping
 * `AudioPlayerService`, which only the app module can reach.
 *
 * Compose this under an activity-scoped [androidx.lifecycle.ViewModelStoreOwner]. The ViewModel
 * is resolved with `hiltViewModel()`, so it follows the nearest owner, and each instance opens its
 * own `MediaController`. Placed inside a navigation entry it would be torn down and reconnected on
 * every destination change, where the `PlayerView` bar it replaces keeps one connection for the
 * whole activity.
 *
 * @param onPlayerClicked Called when the bar is tapped.
 * @param onCloseClicked Called when the close button is tapped; the host is expected to end the
 * playback session, not merely pause it, or the bar stays on screen.
 * @param modifier Modifier.
 * @param onVisibilityChanged Called whenever the bar appears or disappears, so a host can adjust
 * the layout around it.
 */
@Composable
fun AudioMiniPlayerRoute(
    onPlayerClicked: () -> Unit,
    onCloseClicked: () -> Unit,
    modifier: Modifier = Modifier,
    onVisibilityChanged: ((Boolean) -> Unit)? = null,
) {
    val viewModel = hiltViewModel<AudioMiniPlayerViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isVisible = state is AudioMiniPlayerUiState.Data

    LaunchedEffect(isVisible) { onVisibilityChanged?.invoke(isVisible) }

    // The session is already gone by the time the bar slides out, so the last rendered state is
    // kept to draw it during the exit.
    var lastData by remember { mutableStateOf<AudioMiniPlayerUiState.Data?>(null) }
    val currentData = state as? AudioMiniPlayerUiState.Data
    SideEffect { currentData?.let { lastData = it } }

    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically { it },
        exit = slideOutVertically { it },
        modifier = modifier,
    ) {
        (currentData ?: lastData)?.let { data ->
            AudioMiniPlayer(
                state = data,
                onPlayPauseClicked = viewModel::onPlayPauseClicked,
                onCloseClicked = onCloseClicked,
                onPlayerClicked = onPlayerClicked,
                onSwipeToNext = viewModel::onSwipedToNext,
                onSwipeToPrevious = viewModel::onSwipedToPrevious,
            )
        }
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.onBarResumed()
        onPauseOrDispose { viewModel.onBarPaused() }
    }

    val playbackError by viewModel.playbackError.collectAsStateWithLifecycle()
    playbackError?.let { error ->
        AudioPlayerErrorDialog(
            error = error,
            onDismiss = viewModel::onPlaybackErrorAcknowledged,
        )
    }
}
