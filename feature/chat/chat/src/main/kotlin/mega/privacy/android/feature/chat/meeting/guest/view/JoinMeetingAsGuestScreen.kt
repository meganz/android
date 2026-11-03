package mega.privacy.android.feature.chat.meeting.guest.view

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import de.palm.composestateevents.consumed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.inputfields.TextInputField
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatVideoUpdate
import mega.privacy.android.feature.chat.meeting.guest.model.JoinMeetingAsGuestUiState
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState
import mega.privacy.android.feature.chat.meeting.onboarding.view.MeetingOnboardingContent
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Screen where a user without an account types a first name and a last name, sets the microphone,
 * the camera and the speaker, and joins a meeting as a guest.
 *
 * @param uiState The state from the join meeting as guest view model.
 * @param onboardingUiState The state from the meeting onboarding view model.
 * @param localVideoFrames The frames of the local camera preview.
 * @param meetingName The name of the meeting, shown as the title.
 * @param meetingLink The meeting link, shown as the subtitle.
 * @param firstName The text in the first name field.
 * @param lastName The text in the last name field.
 * @param onFirstNameChange Called with the new text of the first name field.
 * @param onLastNameChange Called with the new text of the last name field.
 * @param onClose Called when the user taps the close button.
 * @param onJoinClick Called when the user taps the join button. The button is enabled only when
 * both names have text and [uiState] is [JoinMeetingAsGuestUiState.Ready].
 * @param onMicChange Called with the new microphone state.
 * @param onCameraChange Called with the new camera state.
 * @param onSpeakerChange Called with true to route the call audio to the speaker.
 * @param onPermissionsEducationShown Called when the user closes the permission education.
 * @param onAudioOutputChangedEventConsumed Called when the screen has shown the snackbar of
 * [MeetingOnboardingUiState.Data.audioOutputChangedEvent].
 * @param modifier [Modifier] for the screen.
 */
@Composable
internal fun JoinMeetingAsGuestScreen(
    uiState: JoinMeetingAsGuestUiState,
    onboardingUiState: MeetingOnboardingUiState,
    localVideoFrames: Flow<ChatVideoUpdate>,
    meetingName: String,
    meetingLink: String,
    firstName: String,
    lastName: String,
    onFirstNameChange: (String) -> Unit,
    onLastNameChange: (String) -> Unit,
    onClose: () -> Unit,
    onJoinClick: () -> Unit,
    onMicChange: (Boolean) -> Unit,
    onCameraChange: (Boolean) -> Unit,
    onSpeakerChange: (Boolean) -> Unit,
    onPermissionsEducationShown: () -> Unit,
    onAudioOutputChangedEventConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    MegaScaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag(JOIN_MEETING_AS_GUEST_SCREEN_TAG),
        topBar = {
            MegaTopAppBar(
                title = meetingName,
                subtitle = meetingLink,
                navigationType = AppBarNavigationType.Close(onClose),
            )
        },
    ) { paddingValues ->
        MeetingOnboardingContent(
            uiState = onboardingUiState,
            localVideoFrames = localVideoFrames,
            primaryActionText = stringResource(sharedR.string.btn_join_meeting_as_guest),
            onPrimaryActionClick = {
                keyboardController?.hide()
                onJoinClick()
            },
            onMicChange = onMicChange,
            onCameraChange = onCameraChange,
            onSpeakerChange = onSpeakerChange,
            onPermissionsEducationShown = onPermissionsEducationShown,
            onAudioOutputChangedEventConsumed = onAudioOutputChangedEventConsumed,
            modifier = Modifier
                .padding(paddingValues)
                .imePadding(),
            isPrimaryActionEnabled = uiState is JoinMeetingAsGuestUiState.Ready
                    && firstName.isNotBlank()
                    && lastName.isNotBlank(),
        ) {
            TextInputField(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(JOIN_MEETING_AS_GUEST_FIRST_NAME_FIELD_TAG),
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next,
                capitalization = KeyboardCapitalization.Words,
                text = firstName,
                placeholder = stringResource(sharedR.string.general_first_name),
                maxCharLimit = MAX_GUEST_NAME_LENGTH,
                contentType = ContentType.PersonFirstName,
                onValueChanged = onFirstNameChange,
            )
            TextInputField(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(JOIN_MEETING_AS_GUEST_LAST_NAME_FIELD_TAG),
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                capitalization = KeyboardCapitalization.Words,
                text = lastName,
                placeholder = stringResource(sharedR.string.general_last_name),
                maxCharLimit = MAX_GUEST_NAME_LENGTH,
                contentType = ContentType.PersonLastName,
                onValueChanged = onLastNameChange,
            )
        }
    }
}

/**
 * Maximum number of characters in the first name and in the last name of a guest.
 */
internal const val MAX_GUEST_NAME_LENGTH = 50

internal const val JOIN_MEETING_AS_GUEST_SCREEN_TAG = "join_meeting_as_guest:screen"
internal const val JOIN_MEETING_AS_GUEST_FIRST_NAME_FIELD_TAG =
    "join_meeting_as_guest:first_name_field"
internal const val JOIN_MEETING_AS_GUEST_LAST_NAME_FIELD_TAG =
    "join_meeting_as_guest:last_name_field"

@CombinedThemePreviews
@Composable
private fun JoinMeetingAsGuestScreenPreview() {
    AndroidThemeForPreviews {
        JoinMeetingAsGuestScreen(
            uiState = JoinMeetingAsGuestUiState.Ready,
            onboardingUiState = MeetingOnboardingUiState.Data(
                isMicEnabled = true,
                isCameraEnabled = false,
                audioOutput = MeetingAudioOutput.Speaker,
                avatar = MeetingOnboardingAvatar.Guest,
                isPermissionsEducationRequired = false,
                enterCallEvent = consumed(),
                audioOutputChangedEvent = consumed(),
            ),
            localVideoFrames = emptyFlow(),
            meetingName = "Team sync",
            meetingLink = "https://mega.app/chat/abcdefgh#0123456789abcdef",
            firstName = "Jane",
            lastName = "",
            onFirstNameChange = {},
            onLastNameChange = {},
            onClose = {},
            onJoinClick = {},
            onMicChange = {},
            onCameraChange = {},
            onSpeakerChange = {},
            onPermissionsEducationShown = {},
            onAudioOutputChangedEventConsumed = {},
        )
    }
}
