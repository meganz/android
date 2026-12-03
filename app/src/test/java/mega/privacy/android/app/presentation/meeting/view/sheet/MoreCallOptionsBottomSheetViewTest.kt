package mega.privacy.android.app.presentation.meeting.view.sheet

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import mega.privacy.android.app.meeting.activity.MeetingActivityViewModel
import mega.privacy.android.app.meeting.fragments.InMeetingViewModel
import mega.privacy.android.app.presentation.meeting.model.InMeetingUiState
import mega.privacy.android.app.presentation.meeting.model.MeetingState
import mega.privacy.android.domain.entity.call.ChatCall
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class MoreCallOptionsBottomSheetViewTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val inMeetingState = MutableStateFlow(
        InMeetingUiState(
            showCallOptionsBottomSheet = true,
            call = ChatCall(chatId = 1L, callId = 2L, isOnHold = false),
        )
    )

    private val inMeetingViewModel = mock<InMeetingViewModel> {
        on { state } doReturn inMeetingState
        on { onClickOnHold() } doAnswer {
            inMeetingState.update {
                it.copy(
                    showCallOptionsBottomSheet = false,
                    call = it.call?.copy(isOnHold = true),
                )
            }
        }
    }

    private val meetingViewModel = mock<MeetingActivityViewModel> {
        on { state } doReturn MutableStateFlow(MeetingState())
    }

    @Test
    fun `test that the sheet shows when it opens again after the call is put on hold`() {
        composeTestRule.setContent {
            MoreCallOptionsBottomSheetView(
                inMeetingViewModel = inMeetingViewModel,
                meetingViewModel = meetingViewModel,
            )
        }

        composeTestRule.onNodeWithTag(CALL_OPTIONS_BOTTOM_SHEET_PUT_CALL_ON_HOLD_BUTTON)
            .performClick()
        composeTestRule.waitForIdle()
        inMeetingState.update { it.copy(showCallOptionsBottomSheet = true) }

        composeTestRule.onNodeWithTag(CALL_OPTIONS_BOTTOM_SHEET_PUT_CALL_ON_HOLD_BUTTON)
            .assertIsDisplayed()
    }
}
