package mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model

import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed

/**
 * UI state of the video player for a video that another app sent to MEGA.
 *
 * @property launchId the id of the launch source that the player plays
 * @property isPreparingSave whether the video is being copied before it is saved to MEGA
 * @property saveEvent sent when the copy is ready, to start the upload of the copy
 */
internal data class ExternalVideoPlayerUiState(
    val launchId: String,
    val isPreparingSave: Boolean = false,
    val saveEvent: StateEventWithContent<ExternalVideoSaveRequest> = consumed(),
)

/**
 * The upload of the copy of an external video.
 *
 * @property copyUri the app FileProvider uri of the copy. The upload reads the copy, because the
 * read grant of the original uri can be removed before the upload completes.
 * @property isLoggedIn whether the user was logged in when the copy was ready. A logged out user
 * must log in before the upload starts.
 */
internal data class ExternalVideoSaveRequest(
    val copyUri: String,
    val isLoggedIn: Boolean,
)
