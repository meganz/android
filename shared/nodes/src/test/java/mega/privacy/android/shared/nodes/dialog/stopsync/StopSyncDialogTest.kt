package mega.privacy.android.shared.nodes.dialog.stopsync

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class StopSyncDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val viewModel = mock<StopSyncDialogViewModel>()
    private val onDismiss = mock<() -> Unit>()

    private fun setContent() {
        composeTestRule.setContent {
            StopSyncDialog(syncId = 5L, onDismiss = onDismiss, viewModel = viewModel)
        }
    }

    @Test
    fun `test that the dialog shows its title, message and buttons`() {
        setContent()

        composeTestRule.onNodeWithTag(STOP_SYNC_CONFIRM_DIALOG_TEST_TAG).assertIsDisplayed()
        listOf(
            sharedR.string.sync_stop_sync_confirm_dialog_title,
            sharedR.string.sync_stop_sync_confirm_dialog_message,
            sharedR.string.sync_stop_sync_button,
            sharedR.string.general_dialog_cancel_button,
        ).forEach {
            composeTestRule.onNodeWithText(context.getString(it)).assertIsDisplayed()
        }
    }

    @Test
    fun `test that the stop button stops the sync and dismisses the dialog`() {
        setContent()

        composeTestRule.onNodeWithText(context.getString(sharedR.string.sync_stop_sync_button))
            .performClick()

        verify(viewModel).stopSync(5L)
        verify(onDismiss).invoke()
    }

    @Test
    fun `test that the cancel button dismisses the dialog without stopping the sync`() {
        setContent()

        composeTestRule.onNodeWithText(context.getString(sharedR.string.general_dialog_cancel_button))
            .performClick()

        verify(viewModel, never()).stopSync(5L)
        verify(onDismiss).invoke()
    }
}
