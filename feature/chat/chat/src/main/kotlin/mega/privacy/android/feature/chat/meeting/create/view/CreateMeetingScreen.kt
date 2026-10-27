package mega.privacy.android.feature.chat.meeting.create.view

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import mega.privacy.android.feature.chat.meeting.create.model.CreateMeetingUiState
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState
import mega.privacy.android.feature.chat.meeting.onboarding.view.MeetingOnboardingContent
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Screen where the user names a new meeting, sets the microphone, the camera and the speaker, and
 * starts the meeting.
 *
 * @param uiState The state from the create meeting view model.
 * @param onboardingUiState The state from the meeting onboarding view model.
 * @param localVideoFrames The frames of the local camera preview.
 * @param meetingName The text in the meeting name field.
 * @param onMeetingNameChange Called with the new text of the meeting name field.
 * @param onBack Called when the user taps the back button.
 * @param onStartMeetingClick Called with the name of the meeting when the user taps the start
 * button. The name is the default meeting name if the field is blank.
 * @param onMicChange Called with the new microphone state.
 * @param onCameraChange Called with the new camera state.
 * @param onSpeakerChange Called with true to route the call audio to the speaker.
 * @param onPermissionsEducationShown Called when the user closes the permission education.
 * @param onAudioOutputChangedEventConsumed Called when the screen has shown the snackbar of
 * [MeetingOnboardingUiState.Data.audioOutputChangedEvent].
 * @param modifier [Modifier] for the screen.
 */
@Composable
internal fun CreateMeetingScreen(
    uiState: CreateMeetingUiState,
    onboardingUiState: MeetingOnboardingUiState,
    localVideoFrames: Flow<ChatVideoUpdate>,
    meetingName: String,
    onMeetingNameChange: (String) -> Unit,
    onBack: () -> Unit,
    onStartMeetingClick: (meetingName: String) -> Unit,
    onMicChange: (Boolean) -> Unit,
    onCameraChange: (Boolean) -> Unit,
    onSpeakerChange: (Boolean) -> Unit,
    onPermissionsEducationShown: () -> Unit,
    onAudioOutputChangedEventConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val defaultMeetingName = (uiState as? CreateMeetingUiState.Data)?.myFullName
        ?.let { stringResource(sharedR.string.type_meeting_name, it) }
    val resolvedMeetingName = meetingName.ifBlank { defaultMeetingName.orEmpty() }

    MegaScaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag(CREATE_MEETING_SCREEN_TAG),
        topBar = {
            MegaTopAppBar(
                title = stringResource(sharedR.string.new_meeting),
                navigationType = AppBarNavigationType.Back(onBack),
            )
        },
    ) { paddingValues ->
        MeetingOnboardingContent(
            uiState = onboardingUiState,
            localVideoFrames = localVideoFrames,
            primaryActionText = stringResource(sharedR.string.btn_start_meeting),
            onPrimaryActionClick = {
                keyboardController?.hide()
                onStartMeetingClick(resolvedMeetingName)
            },
            onMicChange = onMicChange,
            onCameraChange = onCameraChange,
            onSpeakerChange = onSpeakerChange,
            onPermissionsEducationShown = onPermissionsEducationShown,
            onAudioOutputChangedEventConsumed = onAudioOutputChangedEventConsumed,
            modifier = Modifier
                .padding(paddingValues)
                .imePadding(),
            isPrimaryActionEnabled = resolvedMeetingName.isNotBlank(),
        ) {
            TextInputField(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(CREATE_MEETING_NAME_FIELD_TAG),
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                capitalization = KeyboardCapitalization.Sentences,
                text = meetingName,
                placeholder = defaultMeetingName,
                maxCharLimit = MAX_MEETING_NAME_LENGTH,
                onValueChanged = onMeetingNameChange,
            )
        }
    }
}

/**
 * Maximum number of characters in a meeting name. MEGA clients use the same limit for chat titles.
 */
internal const val MAX_MEETING_NAME_LENGTH = 28

internal const val CREATE_MEETING_SCREEN_TAG = "create_meeting:screen"
internal const val CREATE_MEETING_NAME_FIELD_TAG = "create_meeting:name_field"

@CombinedThemePreviews
@Composable
private fun CreateMeetingScreenPreview() {
    AndroidThemeForPreviews {
        CreateMeetingScreen(
            uiState = CreateMeetingUiState.Data(myFullName = "Jane Doe"),
            onboardingUiState = MeetingOnboardingUiState.Data(
                isMicEnabled = true,
                isCameraEnabled = false,
                audioOutput = MeetingAudioOutput.Speaker,
                avatar = MeetingOnboardingAvatar.User(
                    imageFile = null,
                    name = "Jane Doe",
                    color = null,
                ),
                isPermissionsEducationRequired = false,
                enterCallEvent = consumed(),
                audioOutputChangedEvent = consumed(),
            ),
            localVideoFrames = emptyFlow(),
            meetingName = "",
            onMeetingNameChange = {},
            onBack = {},
            onStartMeetingClick = {},
            onMicChange = {},
            onCameraChange = {},
            onSpeakerChange = {},
            onPermissionsEducationShown = {},
            onAudioOutputChangedEventConsumed = {},
        )
    }
}
