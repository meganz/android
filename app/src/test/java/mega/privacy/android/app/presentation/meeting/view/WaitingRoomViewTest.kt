package mega.privacy.android.app.presentation.meeting.view

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.emptyFlow
import mega.privacy.android.app.presentation.meeting.model.WaitingRoomState
import mega.privacy.android.app.presentation.meeting.view.WaitingRoomView
import mega.privacy.android.analytics.test.AnalyticsTestRule
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import mega.privacy.android.core.ui.test.performClickOnAllNodes

@RunWith(AndroidJUnit4::class)
class WaitingRoomViewTest {

    val composeTestRule = createComposeRule()

    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    @get:Rule
    val permissionTestRule: GrantPermissionRule = GrantPermissionRule.grant(
        android.Manifest.permission.CAMERA,
        android.Manifest.permission.RECORD_AUDIO
    )

    @Test
    fun `test that onInfoClicked is called when info button is clicked`() {
        val onInfoClicked: () -> Unit = mock()

        composeTestRule.setContent {
            WaitingRoomView(
                state = WaitingRoomState(),
                onInfoClicked = onInfoClicked,
                onCloseClicked = {},
                onMicToggleChange = {},
                onCameraToggleChange = {},
                onSpeakerToggleChange = {},
                onGuestNameChange = { _, _ -> },
                videoStream = emptyFlow()
            )
        }

        composeTestRule.onNodeWithTag("waiting_room:button_info").performClick()

        verify(onInfoClicked).invoke()
    }

    @Test
    fun `test that onMicToggleChange is called when mic button is toggled`() {
        val onMicToggleChange: (Boolean) -> Unit = mock()

        composeTestRule.setContent {
            WaitingRoomView(
                state = WaitingRoomState(micEnabled = false),
                onInfoClicked = {},
                onCloseClicked = {},
                onMicToggleChange = onMicToggleChange,
                onCameraToggleChange = {},
                onSpeakerToggleChange = {},
                onGuestNameChange = { _, _ -> },
                videoStream = emptyFlow()
            )
        }

        composeTestRule.performClickOnAllNodes("waiting_room:button_mic")

        verify(onMicToggleChange).invoke(true)
    }

    @Test
    fun `test that onCameraToggleChange is called when camera button is toggled`() {
        val onCameraToggleChange: (Boolean) -> Unit = mock()

        composeTestRule.setContent {
            WaitingRoomView(
                state = WaitingRoomState(cameraEnabled = false),
                onInfoClicked = {},
                onCloseClicked = {},
                onMicToggleChange = {},
                onCameraToggleChange = onCameraToggleChange,
                onSpeakerToggleChange = {},
                onGuestNameChange = { _, _ -> },
                videoStream = emptyFlow()
            )
        }

        composeTestRule.performClickOnAllNodes("waiting_room:button_camera")

        verify(onCameraToggleChange).invoke(true)
    }

    @Test
    fun `test that camera preview is visible when camera is enabled`() {
        composeTestRule.setContent {
            WaitingRoomView(
                state = WaitingRoomState(cameraEnabled = true),
                onInfoClicked = {},
                onCloseClicked = {},
                onMicToggleChange = {},
                onCameraToggleChange = {},
                onSpeakerToggleChange = {},
                onGuestNameChange = { _, _ -> },
                videoStream = emptyFlow()
            )
        }

        composeTestRule.onNodeWithTag("waiting_room:preview_camera").assertIsDisplayed()
    }

    @Test
    fun `test that deny access dialog is shown when denyAccessDialog is true`() {
        composeTestRule.setContent {
            WaitingRoomView(
                state = WaitingRoomState(denyAccessDialog = true),
                onInfoClicked = {},
                onCloseClicked = {},
                onMicToggleChange = {},
                onCameraToggleChange = {},
                onSpeakerToggleChange = {},
                onGuestNameChange = { _, _ -> },
                videoStream = emptyFlow()
            )
        }

        composeTestRule.onNodeWithTag("waiting_room:dialog_deny_access").assertIsDisplayed()
    }

    @Test
    fun `test that inactive host dialog is shown when inactiveHostDialog is true`() {
        composeTestRule.setContent {
            WaitingRoomView(
                state = WaitingRoomState(inactiveHostDialog = true),
                onInfoClicked = {},
                onCloseClicked = {},
                onMicToggleChange = {},
                onCameraToggleChange = {},
                onSpeakerToggleChange = {},
                onGuestNameChange = { _, _ -> },
                videoStream = emptyFlow()
            )
        }

        composeTestRule.onNodeWithTag("waiting_room:dialog_inactive_host").assertIsDisplayed()
    }

    @Test
    fun `test that guest name input fields are not visible when isGuestMode is false`() {
        composeTestRule.setContent {
            WaitingRoomView(
                state = WaitingRoomState(
                    chatLink = null,
                    guestFirstName = "John",
                    guestLastName = "Doe"
                ),
                onInfoClicked = {},
                onCloseClicked = {},
                onMicToggleChange = {},
                onCameraToggleChange = {},
                onSpeakerToggleChange = {},
                onGuestNameChange = { _, _ -> },
                videoStream = emptyFlow()
            )
        }

        composeTestRule.onNodeWithTag("waiting_room:guest_name_inputs").assertDoesNotExist()
    }

    @Test
    fun `test that join button is not visible when both first and last names are provided`() {
        composeTestRule.setContent {
            WaitingRoomView(
                state = WaitingRoomState(
                    chatLink = "mega.co.nz",
                    guestFirstName = "John",
                    guestLastName = "Doe"
                ),
                onInfoClicked = {},
                onCloseClicked = {},
                onMicToggleChange = {},
                onCameraToggleChange = {},
                onSpeakerToggleChange = {},
                onGuestNameChange = { _, _ -> },
                videoStream = emptyFlow()
            )
        }

        composeTestRule.onNodeWithTag("waiting_room:button_join").assertDoesNotExist()
    }

    @Test
    fun `test that a guest name is cut to 15 characters when the typed text is longer`() {
        var names: Pair<String, String>? = null
        composeTestRule.setContent {
            WaitingRoomView(
                state = WaitingRoomState(chatLink = "mega.co.nz", guestMode = true),
                onInfoClicked = {},
                onCloseClicked = {},
                onMicToggleChange = {},
                onCameraToggleChange = {},
                onSpeakerToggleChange = {},
                onGuestNameChange = { firstName, lastName -> names = firstName to lastName },
                videoStream = emptyFlow()
            )
        }

        composeTestRule.onNode(nameField("waiting_room:text_first_name")).performTextInput("John")
        composeTestRule.onNode(nameField("waiting_room:text_first_name")).performTextInput("123456789012")
        composeTestRule.onNode(nameField("waiting_room:text_last_name")).performTextInput("Doe")
        // The toggle controls cover the button in the test window, so a touch does not reach it.
        composeTestRule.onNodeWithTag("waiting_room:button_join")
            .performSemanticsAction(SemanticsActions.OnClick)

        assertThat(names).isEqualTo("John12345678901" to "Doe")
    }

    private fun nameField(tag: String) = hasSetTextAction() and hasAnyAncestor(hasTestTag(tag))
}
