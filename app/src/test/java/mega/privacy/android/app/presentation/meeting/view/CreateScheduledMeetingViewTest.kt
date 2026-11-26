package mega.privacy.android.app.presentation.meeting.view

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.presentation.meeting.model.CreateScheduledMeetingState
import mega.privacy.android.app.presentation.meeting.model.ScheduledMeetingManagementUiState
import mega.privacy.android.domain.entity.AccountType
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

@RunWith(AndroidJUnit4::class)
class CreateScheduledMeetingViewTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that free plan limit warning is shown`() {
        initComposeRuleContent(
            CreateScheduledMeetingState(
                startDate = ZonedDateTime.now(),
                endDate = ZonedDateTime.now().plus(80, ChronoUnit.MINUTES)
            ),
            ScheduledMeetingManagementUiState(
                isCallUnlimitedProPlanFeatureFlagEnabled = true,
                subscriptionPlan = AccountType.FREE
            )
        )
        composeRule.onNodeWithTag(UPGRADE_ACCOUNT_BUTTON_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that free plan limit warning is hidden`() {
        initComposeRuleContent(
            CreateScheduledMeetingState(
                startDate = ZonedDateTime.now(),
                endDate = ZonedDateTime.now().plus(10, ChronoUnit.MINUTES)
            ), ScheduledMeetingManagementUiState(isCallUnlimitedProPlanFeatureFlagEnabled = false)
        )
        composeRule.onNodeWithTag(UPGRADE_ACCOUNT_BUTTON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that onUpgradeNowClicked is clicked`() {
        val mock = mock<() -> Unit>()
        composeRule.setContent {
            CreateScheduledMeetingView(
                state = CreateScheduledMeetingState(
                    startDate = ZonedDateTime.now(),
                    endDate = ZonedDateTime.now().plus(80, ChronoUnit.MINUTES)
                ),
                managementState = ScheduledMeetingManagementUiState(
                    isCallUnlimitedProPlanFeatureFlagEnabled = true,
                    subscriptionPlan = AccountType.FREE
                ),
                onDiscardClicked = { },
                onAcceptClicked = { },
                onStartTimeClicked = { },
                onStartDateClicked = { },
                onEndTimeClicked = { },
                onEndDateClicked = { },
                onDismiss = { },
                onResetSnackbarMessage = { },
                onDiscardMeetingDialog = { },
                onCloseWarningClicked = { },
                onUpgradeNowClicked = mock,
                onDescriptionValueChange = { },
                onTitleValueChange = { },
                onRecurrenceDialogOptionClicked = { },
            )
        }
        composeRule.onNodeWithTag(UPGRADE_ACCOUNT_BUTTON_TAG).performClick()
        verify(mock).invoke()
    }

    @Test
    fun `test that the title field shows a title that the state sets after the field is created`() {
        var state by mutableStateOf(
            CreateScheduledMeetingState(
                startDate = ZonedDateTime.now(),
                endDate = ZonedDateTime.now().plus(10, ChronoUnit.MINUTES),
            )
        )
        val titleChanges = mutableListOf<String>()
        composeRule.setContent {
            CreateScheduledMeetingView(
                state = state,
                managementState = ScheduledMeetingManagementUiState(),
                onDiscardClicked = { },
                onAcceptClicked = { },
                onStartTimeClicked = { },
                onStartDateClicked = { },
                onEndTimeClicked = { },
                onEndDateClicked = { },
                onDismiss = { },
                onResetSnackbarMessage = { },
                onDiscardMeetingDialog = { },
                onCloseWarningClicked = { },
                onUpgradeNowClicked = { },
                onDescriptionValueChange = { },
                onTitleValueChange = { titleChanges.add(it) },
                onRecurrenceDialogOptionClicked = { },
            )
        }

        state = state.copy(meetingTitle = "Weekly sync")
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasSetTextAction())[0].assert(hasText("Weekly sync"))

        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("!")
        composeRule.waitForIdle()

        assertThat(titleChanges.last()).isEqualTo("Weekly sync!")
    }

    private fun initComposeRuleContent(
        uiState: CreateScheduledMeetingState,
        managementState: ScheduledMeetingManagementUiState,
    ) {
        composeRule.setContent {
            CreateScheduledMeetingView(
                state = uiState,
                managementState = managementState,
                onDiscardClicked = { },
                onAcceptClicked = { },
                onStartTimeClicked = { },
                onStartDateClicked = { },
                onEndTimeClicked = { },
                onEndDateClicked = { },
                onDismiss = { },
                onResetSnackbarMessage = { },
                onDiscardMeetingDialog = { },
                onCloseWarningClicked = { },
                onUpgradeNowClicked = { },
                onDescriptionValueChange = { },
                onTitleValueChange = { },
                onRecurrenceDialogOptionClicked = { },
            )
        }
    }
}
