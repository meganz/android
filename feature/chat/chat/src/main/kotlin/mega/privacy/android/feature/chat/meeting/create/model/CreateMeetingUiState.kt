package mega.privacy.android.feature.chat.meeting.create.model

import androidx.compose.runtime.Stable

/**
 * State of the create meeting screen.
 */
@Stable
sealed interface CreateMeetingUiState {

    /**
     * The name of the user is not loaded yet.
     */
    data object Loading : CreateMeetingUiState

    /**
     * @property myFullName The full name of the user, which the default meeting name contains.
     * Null if the name is not available, so that the screen has no default meeting name.
     */
    data class Data(
        val myFullName: String?,
    ) : CreateMeetingUiState
}
