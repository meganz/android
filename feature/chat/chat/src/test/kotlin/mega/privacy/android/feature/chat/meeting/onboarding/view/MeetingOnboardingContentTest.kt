package mega.privacy.android.feature.chat.meeting.onboarding.view

import android.Manifest
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.robolectric.Shadows.shadowOf
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class MeetingOnboardingContentTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `test that the avatar is shown when the camera is off`() {
        setContent(data())

        composeRule.onNodeWithTag(MEETING_ONBOARDING_AVATAR_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(MEETING_ONBOARDING_VIDEO_PREVIEW_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the video preview is shown when the camera is on`() {
        setContent(data(isCameraEnabled = true))

        composeRule.onNodeWithTag(MEETING_ONBOARDING_VIDEO_PREVIEW_TAG).assertExists()
        composeRule.onNodeWithTag(MEETING_ONBOARDING_AVATAR_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the buttons are disabled while the state is loading`() {
        setContent(MeetingOnboardingUiState.Loading)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_MIC_BUTTON_TAG).assertIsNotEnabled()
        composeRule.onNodeWithTag(MEETING_ONBOARDING_CAMERA_BUTTON_TAG).assertIsNotEnabled()
        composeRule.onNodeWithTag(MEETING_ONBOARDING_SPEAKER_BUTTON_TAG).assertIsNotEnabled()
        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that onMicChange is invoked with true when the permission is granted`() {
        grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        val onMicChange = mock<(Boolean) -> Unit>()
        setContent(data(isMicEnabled = false), onMicChange = onMicChange)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_MIC_BUTTON_TAG).performClick()

        verify(onMicChange).invoke(true)
    }

    @Test
    fun `test that onMicChange is not invoked when the permission is missing`() {
        val onMicChange = mock<(Boolean) -> Unit>()
        setContent(data(isMicEnabled = false), onMicChange = onMicChange)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_MIC_BUTTON_TAG).performClick()

        verify(onMicChange, never()).invoke(true)
    }

    @Test
    fun `test that onMicChange is invoked with false when the microphone is on`() {
        val onMicChange = mock<(Boolean) -> Unit>()
        setContent(data(isMicEnabled = true), onMicChange = onMicChange)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_MIC_BUTTON_TAG).performClick()

        verify(onMicChange).invoke(false)
    }

    @Test
    fun `test that onCameraChange is invoked with true when the permission is granted`() {
        grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        val onCameraChange = mock<(Boolean) -> Unit>()
        setContent(data(), onCameraChange = onCameraChange)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_CAMERA_BUTTON_TAG).performClick()

        verify(onCameraChange).invoke(true)
    }

    @Test
    fun `test that onSpeakerChange is invoked with false when the speaker is on`() {
        val onSpeakerChange = mock<(Boolean) -> Unit>()
        setContent(data(audioOutput = MeetingAudioOutput.Speaker), onSpeakerChange = onSpeakerChange)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_SPEAKER_BUTTON_TAG).performClick()

        verify(onSpeakerChange).invoke(false)
    }

    @Test
    fun `test that onSpeakerChange is invoked with true when the call audio uses headphones`() {
        val onSpeakerChange = mock<(Boolean) -> Unit>()
        setContent(
            data(audioOutput = MeetingAudioOutput.Headphones),
            onSpeakerChange = onSpeakerChange,
        )

        composeRule.onNodeWithTag(MEETING_ONBOARDING_SPEAKER_BUTTON_TAG).performClick()

        verify(onSpeakerChange).invoke(true)
    }

    @Test
    fun `test that the headphones label is shown when the call audio uses headphones`() {
        setContent(data(audioOutput = MeetingAudioOutput.Headphones))

        composeRule.onNodeWithTag(MEETING_ONBOARDING_SPEAKER_BUTTON_TAG)
            .assertContentDescriptionEquals(fromId(sharedR.string.general_headphone))
    }

    @Test
    fun `test that the speaker button is disabled when the call audio is unavailable`() {
        setContent(data(audioOutput = MeetingAudioOutput.Unavailable))

        composeRule.onNodeWithTag(MEETING_ONBOARDING_SPEAKER_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that onPrimaryActionClick is invoked when the microphone permission is granted`() {
        grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        val onPrimaryActionClick = mock<() -> Unit>()
        setContent(data(), onPrimaryActionClick = onPrimaryActionClick)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).performClick()

        verify(onPrimaryActionClick).invoke()
    }

    @Test
    fun `test that the permission education is shown when it is required and permissions are missing`() {
        setContent(data(isPermissionsEducationRequired = true))

        composeRule.onNodeWithText(fromId(sharedR.string.meeting_permission_info_message))
            .assertIsDisplayed()
    }

    @Test
    fun `test that onPermissionsEducationShown is invoked when the education is confirmed`() {
        val onPermissionsEducationShown = mock<() -> Unit>()
        setContent(
            data(isPermissionsEducationRequired = true),
            onPermissionsEducationShown = onPermissionsEducationShown,
        )

        composeRule.onNodeWithText(fromId(sharedR.string.button_permission_info)).performClick()

        verify(onPermissionsEducationShown).invoke()
    }

    @Test
    fun `test that the permission education is not shown when the permissions are granted`() {
        grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        setContent(data(isPermissionsEducationRequired = true))

        composeRule.onNodeWithText(fromId(sharedR.string.meeting_permission_info_message))
            .assertDoesNotExist()
    }

    @Test
    fun `test that a snackbar shows the new audio output when the audio output changed event is triggered`() {
        val snackbarHostState = SnackbarHostState()
        setContent(
            data(
                audioOutput = MeetingAudioOutput.Headphones,
                audioOutputChangedEvent = triggered(MeetingAudioOutput.Headphones),
            ),
            snackbarHostState = snackbarHostState,
        )

        composeRule.waitUntil { snackbarHostState.currentSnackbarData != null }
        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message)
            .isEqualTo(fromId(sharedR.string.general_headphone_on))
    }

    @Test
    fun `test that onAudioOutputChangedEventConsumed is invoked when the audio output changed event is triggered`() {
        val onAudioOutputChangedEventConsumed = mock<() -> Unit>()
        setContent(
            data(
                audioOutput = MeetingAudioOutput.Earpiece,
                audioOutputChangedEvent = triggered(MeetingAudioOutput.Earpiece),
            ),
            onAudioOutputChangedEventConsumed = onAudioOutputChangedEventConsumed,
        )

        composeRule.waitForIdle()
        verify(onAudioOutputChangedEventConsumed).invoke()
    }

    @Test
    fun `test that no snackbar shows when the audio output changed event is consumed`() {
        val snackbarHostState = SnackbarHostState()
        setContent(data(), snackbarHostState = snackbarHostState)

        composeRule.waitForIdle()
        assertThat(snackbarHostState.currentSnackbarData).isNull()
    }

    private fun grantPermissions(vararg permissions: String) {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(*permissions)
    }

    private fun data(
        isMicEnabled: Boolean = false,
        isCameraEnabled: Boolean = false,
        audioOutput: MeetingAudioOutput = MeetingAudioOutput.Speaker,
        isPermissionsEducationRequired: Boolean = false,
        audioOutputChangedEvent: StateEventWithContent<MeetingAudioOutput> = consumed(),
    ) = MeetingOnboardingUiState.Data(
        isMicEnabled = isMicEnabled,
        isCameraEnabled = isCameraEnabled,
        audioOutput = audioOutput,
        avatar = MeetingOnboardingAvatar.User(imageFile = null, name = "Jane Doe", color = null),
        isPermissionsEducationRequired = isPermissionsEducationRequired,
        enterCallEvent = consumed(),
        audioOutputChangedEvent = audioOutputChangedEvent,
    )

    private fun setContent(
        uiState: MeetingOnboardingUiState,
        onPrimaryActionClick: () -> Unit = {},
        onMicChange: (Boolean) -> Unit = {},
        onCameraChange: (Boolean) -> Unit = {},
        onSpeakerChange: (Boolean) -> Unit = {},
        onPermissionsEducationShown: () -> Unit = {},
        onAudioOutputChangedEventConsumed: () -> Unit = {},
        snackbarHostState: SnackbarHostState? = null,
    ) {
        composeRule.setContent {
            CompositionLocalProvider(LocalSnackBarHostState provides snackbarHostState) {
                AndroidThemeForPreviews {
                    MeetingOnboardingContent(
                        uiState = uiState,
                        localVideoFrames = emptyFlow(),
                        primaryActionText = "Start meeting",
                        onPrimaryActionClick = onPrimaryActionClick,
                        onMicChange = onMicChange,
                        onCameraChange = onCameraChange,
                        onSpeakerChange = onSpeakerChange,
                        onPermissionsEducationShown = onPermissionsEducationShown,
                        onAudioOutputChangedEventConsumed = onAudioOutputChangedEventConsumed,
                    )
                }
            }
        }
    }
}
