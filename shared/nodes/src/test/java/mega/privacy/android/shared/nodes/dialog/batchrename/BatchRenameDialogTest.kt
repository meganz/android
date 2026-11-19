package mega.privacy.android.shared.nodes.dialog.batchrename

import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.MutableStateFlow
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameUiState
import mega.privacy.mobile.analytics.event.BatchRenameDialogDisplayedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class BatchRenameDialogTest {

    private val composeTestRule = createComposeRule()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val viewModel = mock<BatchRenameViewModel>()
    private val onDismiss = mock<() -> Unit>()

    private fun setContent(uiState: BatchRenameUiState) {
        whenever(viewModel.uiState).thenReturn(MutableStateFlow(uiState))
        composeTestRule.setContent {
            BatchRenameDialog(
                launchId = "launch_id",
                onDismiss = onDismiss,
                viewModel = viewModel,
            )
        }
    }

    @Test
    fun `test that the dialog tracks the displayed event when it shows`() {
        setContent(BatchRenameUiState(itemCount = 2))

        composeTestRule.waitForIdle()

        assertThat(analyticsRule.events).containsExactly(BatchRenameDialogDisplayedEvent)
        verify(onDismiss, never()).invoke()
    }

    @Test
    fun `test that the dialog does not track the displayed event again after a configuration change`() {
        whenever(viewModel.uiState).thenReturn(MutableStateFlow(BatchRenameUiState(itemCount = 2)))
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            BatchRenameDialog(
                launchId = "launch_id",
                onDismiss = onDismiss,
                viewModel = viewModel,
            )
        }
        composeTestRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()

        assertThat(analyticsRule.events).containsExactly(BatchRenameDialogDisplayedEvent)
    }

    @Test
    fun `test that the dialog closes without the displayed event when there is no item`() {
        setContent(BatchRenameUiState(itemCount = 0))

        composeTestRule.waitForIdle()

        verify(onDismiss).invoke()
        composeTestRule.onNodeWithTag(BATCH_RENAME_DIALOG_TAG).assertDoesNotExist()
        assertThat(analyticsRule.events).isEmpty()
    }

    @Test
    fun `test that the dialog closes when the rename starts`() {
        setContent(BatchRenameUiState(itemCount = 2, renameStartedEvent = triggered))

        composeTestRule.waitForIdle()

        verify(onDismiss).invoke()
        verify(viewModel).onRenameStartedEventConsumed()
    }
}
