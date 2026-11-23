package mega.privacy.android.feature.mediaplayer.presentation.model

/**
 * UI state of the audio player for an audio file that another app sent to MEGA.
 *
 * @property launchId the id of the launch that the player plays
 */
internal data class ExternalAudioPlayerUiState(
    val launchId: String,
)

/**
 * The upload of the copy of an external audio file.
 *
 * @property copyUri the app FileProvider uri of the copy. The upload rejects a file in app private
 * storage, so it reads the copy through the provider.
 * @property isLoggedIn whether the user was logged in when the save was requested. A logged out
 * user must log in before the upload starts.
 */
internal data class ExternalAudioSaveRequest(
    val copyUri: String,
    val isLoggedIn: Boolean,
)
