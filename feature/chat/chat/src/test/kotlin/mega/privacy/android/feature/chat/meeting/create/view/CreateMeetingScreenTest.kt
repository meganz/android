package mega.privacy.android.feature.chat.meeting.create.view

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
import mega.privacy.android.feature.chat.meeting.create.model.CreateMeetingUiState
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
class CreateMeetingScreenTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val defaultMeetingName
        get() = composeRule.activity.getString(sharedR.string.type_meeting_name, FULL_NAME)

    @Test
    fun `test that the title is shown`() {
        setContent()

        composeRule.onNodeWithText(fromId(sharedR.string.new_meeting)).assertIsDisplayed()
    }

    @Test
    fun `test that the default meeting name is shown as the placeholder when the name loads`() {
        setContent()

        composeRule.onNodeWithText(defaultMeetingName, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that onStartMeetingClick is invoked with the default name when the field is blank`() {
        grantMicrophonePermission()
        val onStartMeetingClick = mock<(String) -> Unit>()
        setContent(meetingName = " ", onStartMeetingClick = onStartMeetingClick)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).performClick()

        verify(onStartMeetingClick).invoke(defaultMeetingName)
    }

    @Test
    fun `test that onStartMeetingClick is invoked with the typed name when the field has text`() {
        grantMicrophonePermission()
        val onStartMeetingClick = mock<(String) -> Unit>()
        setContent(meetingName = "Team sync", onStartMeetingClick = onStartMeetingClick)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).performClick()

        verify(onStartMeetingClick).invoke("Team sync")
    }

    @Test
    fun `test that the start button is disabled when the field is blank and no default name exists`() {
        setContent(uiState = CreateMeetingUiState.Data(myFullName = null))

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that the start button is disabled when the field is blank while the name loads`() {
        setContent(uiState = CreateMeetingUiState.Loading)

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that the start button is enabled when the field has text and no default name exists`() {
        setContent(
            uiState = CreateMeetingUiState.Data(myFullName = null),
            meetingName = "Team sync",
        )

        composeRule.onNodeWithTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG).assertIsEnabled()
    }

    @Test
    fun `test that onMeetingNameChange is invoked when the user types a name`() {
        val onMeetingNameChange = mock<(String) -> Unit>()
        setContent(onMeetingNameChange = onMeetingNameChange)

        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag(CREATE_MEETING_NAME_FIELD_TAG))
        ).performTextInput("Team sync")

        verify(onMeetingNameChange).invoke("Team sync")
    }

    @Test
    fun `test that onBack is invoked when the user taps the back button`() {
        val onBack = mock<() -> Unit>()
        setContent(onBack = onBack)

        composeRule.onNodeWithContentDescription("Navigation Icon").performClick()

        verify(onBack).invoke()
    }

    private fun grantMicrophonePermission() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
    }

    private fun setContent(
        uiState: CreateMeetingUiState = CreateMeetingUiState.Data(myFullName = FULL_NAME),
        meetingName: String = "",
        onMeetingNameChange: (String) -> Unit = {},
        onBack: () -> Unit = {},
        onStartMeetingClick: (String) -> Unit = {},
    ) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                CreateMeetingScreen(
                    uiState = uiState,
                    onboardingUiState = MeetingOnboardingUiState.Data(
                        isMicEnabled = false,
                        isCameraEnabled = false,
                        audioOutput = MeetingAudioOutput.Speaker,
                        avatar = MeetingOnboardingAvatar.User(
                            imageFile = null,
                            name = FULL_NAME,
                            color = null,
                        ),
                        isPermissionsEducationRequired = false,
                        enterCallEvent = consumed(),
                        audioOutputChangedEvent = consumed(),
                    ),
                    localVideoFrames = emptyFlow(),
                    meetingName = meetingName,
                    onMeetingNameChange = onMeetingNameChange,
                    onBack = onBack,
                    onStartMeetingClick = onStartMeetingClick,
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
        const val FULL_NAME = "Jane Doe"
    }
}
