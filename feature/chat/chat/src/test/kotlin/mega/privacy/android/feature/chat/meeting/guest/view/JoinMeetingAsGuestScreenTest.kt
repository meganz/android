package mega.privacy.android.feature.chat.meeting.guest.view

import android.Manifest
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.palm.composestateevents.consumed
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.feature.chat.meeting.guest.model.JoinMeetingAsGuestUiState
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState
import mega.privacy.android.feature.chat.meeting.onboarding.view.MEETING_ONBOARDING_PRIMARY_BUTTON_TAG
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.Shadows.shadowOf
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class JoinMeetingAsGuestScreenTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `test that the meeting name and the link are shown in the top app bar`() {
        setContent()

        composeRule.onNodeWithText(MEETING_NAME).assertIsDisplayed()
        composeRule.onNodeWithText(MEETING_LINK).assertIsDisplayed()
    }

    @Test
    fun `test that the join button shows the join as guest text`() {
        setContent()

        composeRule.onNodeWithText(fromId(sharedR.string.btn_join_meeting_as_guest))
            .assertIsDisplayed()
    }

    @Test
    fun `test that the name fields show the first name and last name placeholders when empty`() {
        setContent(firstName = "", lastName = "")

        composeRule.onNodeWithText(fromId(sharedR.string.general_first_name), useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText(fromId(sharedR.string.general_last_name), useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the join button is enabled when both names have text`() {
        setContent(firstName = "Jane", lastName = "Doe")

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsEnabled()
    }

    @Test
    fun `test that the join button is disabled when the first name is empty`() {
        setContent(firstName = "", lastName = "Doe")

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that the join button is disabled when the last name is empty`() {
        setContent(firstName = "Jane", lastName = "")

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that the join button is disabled when the first name has only spaces`() {
        setContent(firstName = "   ", lastName = "Doe")

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that the join button is disabled when the last name has only spaces`() {
        setContent(firstName = "Jane", lastName = "   ")

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that the join button is disabled while the link check runs`() {
        setContent(uiState = JoinMeetingAsGuestUiState.CheckingLink)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that the join button is disabled when the link check is complete`() {
        setContent(uiState = JoinMeetingAsGuestUiState.LinkChecked(consumed()))

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that onJoinClick is invoked when the user taps the join button`() {
        grantMicrophonePermission()
        val onJoinClick = mock<() -> Unit>()
        setContent(onJoinClick = onJoinClick)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).performClick()

        verify(onJoinClick).invoke()
    }

    @Test
    fun `test that onFirstNameChange is invoked when the user types a first name`() {
        val onFirstNameChange = mock<(String) -> Unit>()
        setContent(firstName = "", onFirstNameChange = onFirstNameChange)

        composeRule.onNode(
            hasSetTextAction()
                    and hasAnyAncestor(hasTestTag(JOIN_MEETING_AS_GUEST_FIRST_NAME_FIELD_TAG))
        ).performTextInput("Jane")

        verify(onFirstNameChange).invoke("Jane")
    }

    @Test
    fun `test that onLastNameChange is invoked when the user types a last name`() {
        val onLastNameChange = mock<(String) -> Unit>()
        setContent(lastName = "", onLastNameChange = onLastNameChange)

        composeRule.onNode(
            hasSetTextAction()
                    and hasAnyAncestor(hasTestTag(JOIN_MEETING_AS_GUEST_LAST_NAME_FIELD_TAG))
        ).performTextInput("Doe")

        verify(onLastNameChange).invoke("Doe")
    }

    @Test
    fun `test that onClose is invoked when the user taps the close button`() {
        val onClose = mock<() -> Unit>()
        setContent(onClose = onClose)

        composeRule.onNodeWithContentDescription("Navigation Icon").performClick()

        verify(onClose).invoke()
    }

    private fun grantMicrophonePermission() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
    }

    private fun setContent(
        uiState: JoinMeetingAsGuestUiState = JoinMeetingAsGuestUiState.Ready,
        firstName: String = "Jane",
        lastName: String = "Doe",
        onFirstNameChange: (String) -> Unit = {},
        onLastNameChange: (String) -> Unit = {},
        onClose: () -> Unit = {},
        onJoinClick: () -> Unit = {},
    ) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                JoinMeetingAsGuestScreen(
                    uiState = uiState,
                    onboardingUiState = MeetingOnboardingUiState.Data(
                        isMicEnabled = false,
                        isCameraEnabled = false,
                        audioOutput = MeetingAudioOutput.Speaker,
                        avatar = MeetingOnboardingAvatar.Guest,
                        isPermissionsEducationRequired = false,
                        enterCallEvent = consumed(),
                        audioOutputChangedEvent = consumed(),
                    ),
                    localVideoFrames = emptyFlow(),
                    meetingName = MEETING_NAME,
                    meetingLink = MEETING_LINK,
                    firstName = firstName,
                    lastName = lastName,
                    onFirstNameChange = onFirstNameChange,
                    onLastNameChange = onLastNameChange,
                    onClose = onClose,
                    onJoinClick = onJoinClick,
                    onMicChange = {},
                    onCameraChange = {},
                    onSpeakerChange = {},
                    onPermissionsEducationShown = {},
                    onAudioOutputChangedEventConsumed = {},
                )
            }
        }
    }

    private companion object {
        const val MEETING_NAME = "Team sync"
        const val MEETING_LINK = "https://mega.app/chat/abcdefgh#0123456789abcdef"
    }
}
