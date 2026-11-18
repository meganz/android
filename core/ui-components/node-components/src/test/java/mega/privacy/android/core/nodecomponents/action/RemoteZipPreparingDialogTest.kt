package mega.privacy.android.core.nodecomponents.action

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RemoteZipPreparingDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `test that the dialog is not shown before the delay`() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent { RemoteZipPreparingDialog(onDismiss = {}) }

        composeTestRule.mainClock.advanceTimeBy(REMOTE_ZIP_PREPARING_DIALOG_DELAY.inWholeMilliseconds / 2)

        composeTestRule.onNodeWithTag(REMOTE_ZIP_PREPARING_DIALOG_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the dialog is shown once preparing takes longer than the delay`() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent { RemoteZipPreparingDialog(onDismiss = {}) }

        composeTestRule.mainClock.advanceTimeBy(REMOTE_ZIP_PREPARING_DIALOG_DELAY.inWholeMilliseconds + 100)

        composeTestRule.onNodeWithTag(REMOTE_ZIP_PREPARING_DIALOG_TAG).assertIsDisplayed()
    }
}
