package mega.privacy.android.feature.auth.presentation.freeaccountlimit.view

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.feature.auth.presentation.freeaccountlimit.model.FreeAccountLimitDialogState
import mega.privacy.android.feature.auth.presentation.freeaccountlimit.model.FreeAccountLimitReason
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class FreeAccountLimitOverlayTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onRemoveOtherFreeAccountClicked = mock<() -> Unit>()
    private val onLogOutClicked = mock<() -> Unit>()
    private val onUpgradeClicked = mock<() -> Unit>()
    private val onRemoveConfirmed = mock<() -> Unit>()
    private val onLogOutConfirmed = mock<() -> Unit>()
    private val onConfirmationCancelled = mock<() -> Unit>()

    private fun setContent(
        state: FreeAccountLimitDialogState = FreeAccountLimitDialogState.Limit(
            FreeAccountLimitReason.AccountAdded
        ),
    ) {
        composeRule.setContent {
            FreeAccountLimitOverlay(
                state = state,
                onRemoveOtherFreeAccountClicked = onRemoveOtherFreeAccountClicked,
                onLogOutClicked = onLogOutClicked,
                onUpgradeClicked = onUpgradeClicked,
                onRemoveConfirmed = onRemoveConfirmed,
                onLogOutConfirmed = onLogOutConfirmed,
                onConfirmationCancelled = onConfirmationCancelled,
            )
        }
    }

    private fun text(id: Int, vararg args: Any) = composeRule.activity.getString(id, *args)

    @Test
    fun `test that a click on remove other free account calls onRemoveOtherFreeAccountClicked`() {
        setContent()

        composeRule.onNodeWithText(
            text(sharedR.string.switch_account_free_limit_dialog_remove_other_free_account_button)
        ).performClick()

        verify(onRemoveOtherFreeAccountClicked).invoke()
    }

    @Test
    fun `test that a click on log out of this account calls onLogOutClicked`() {
        setContent()

        composeRule.onNodeWithText(text(sharedR.string.switch_account_free_limit_dialog_log_out_button))
            .performClick()

        verify(onLogOutClicked).invoke()
    }

    @Test
    fun `test that the free account limit dialog shows the account added texts`() {
        setContent(FreeAccountLimitDialogState.Limit(FreeAccountLimitReason.AccountAdded))

        composeRule.onNodeWithText(text(sharedR.string.switch_account_free_limit_dialog_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(
            text(sharedR.string.switch_account_free_limit_dialog_description)
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the free account limit dialog shows the expired plan texts`() {
        setContent(FreeAccountLimitDialogState.Limit(FreeAccountLimitReason.ProPlanExpired))

        composeRule.onNodeWithText(
            text(sharedR.string.switch_account_free_limit_expired_dialog_title)
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            text(sharedR.string.switch_account_free_limit_expired_dialog_description)
        ).assertIsDisplayed()
        composeRule.onNodeWithText(text(sharedR.string.switch_account_free_limit_dialog_title))
            .assertDoesNotExist()
    }

    @Test
    fun `test that a click on upgrade calls onUpgradeClicked`() {
        setContent()

        composeRule.onNodeWithText(
            text(sharedR.string.switch_account_free_limit_dialog_upgrade_button)
        ).performClick()

        verify(onUpgradeClicked).invoke()
    }

    @Test
    fun `test that the back key does not close the free account limit dialog`() {
        setContent()

        Espresso.pressBack()

        composeRule.onNodeWithTag(FreeAccountLimitOverlayTestTags.DIALOG).assertIsDisplayed()
        verify(onRemoveOtherFreeAccountClicked, never()).invoke()
        verify(onLogOutClicked, never()).invoke()
        verify(onUpgradeClicked, never()).invoke()
    }

    @Test
    fun `test that the remove confirmation shows the email of the other free account`() {
        setContent(FreeAccountLimitDialogState.RemoveConfirmation(OTHER_EMAIL))

        composeRule.onNodeWithTag(FreeAccountLimitOverlayTestTags.REMOVE_DIALOG).assertIsDisplayed()
        composeRule.onNodeWithTag(FreeAccountLimitOverlayTestTags.DIALOG).assertDoesNotExist()
        composeRule.onNodeWithText(
            text(sharedR.string.switch_account_free_limit_remove_dialog_title, OTHER_EMAIL)
        ).assertIsDisplayed()
    }

    @Test
    fun `test that a click on remove in the remove confirmation calls onRemoveConfirmed`() {
        setContent(FreeAccountLimitDialogState.RemoveConfirmation(OTHER_EMAIL))

        composeRule.onNodeWithText(text(sharedR.string.general_remove)).performClick()

        verify(onRemoveConfirmed).invoke()
        verify(onConfirmationCancelled, never()).invoke()
    }

    @Test
    fun `test that a click on cancel in the remove confirmation calls onConfirmationCancelled`() {
        setContent(FreeAccountLimitDialogState.RemoveConfirmation(OTHER_EMAIL))

        composeRule.onNodeWithText(text(sharedR.string.general_dialog_cancel_button))
            .performClick()

        verify(onConfirmationCancelled).invoke()
        verify(onRemoveConfirmed, never()).invoke()
    }

    @Test
    fun `test that the back key in the remove confirmation calls onConfirmationCancelled`() {
        setContent(FreeAccountLimitDialogState.RemoveConfirmation(OTHER_EMAIL))

        Espresso.pressBack()

        verify(onConfirmationCancelled).invoke()
    }

    @Test
    fun `test that the logout confirmation shows both emails`() {
        setContent(FreeAccountLimitDialogState.LogOutConfirmation(CURRENT_EMAIL, PREVIOUS_EMAIL))

        composeRule.onNodeWithTag(FreeAccountLimitOverlayTestTags.LOG_OUT_DIALOG)
            .assertIsDisplayed()
        composeRule.onNodeWithTag(FreeAccountLimitOverlayTestTags.DIALOG).assertDoesNotExist()
        composeRule.onNodeWithText(
            text(sharedR.string.switch_account_free_limit_log_out_dialog_title, CURRENT_EMAIL)
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            text(sharedR.string.switch_account_free_limit_log_out_dialog_description, PREVIOUS_EMAIL)
        ).assertIsDisplayed()
    }

    @Test
    fun `test that a click on log out in the logout confirmation calls onLogOutConfirmed`() {
        setContent(FreeAccountLimitDialogState.LogOutConfirmation(CURRENT_EMAIL, PREVIOUS_EMAIL))

        composeRule.onNodeWithText(text(sharedR.string.action_logout)).performClick()

        verify(onLogOutConfirmed).invoke()
        verify(onConfirmationCancelled, never()).invoke()
    }

    @Test
    fun `test that a click on cancel in the logout confirmation calls onConfirmationCancelled`() {
        setContent(FreeAccountLimitDialogState.LogOutConfirmation(CURRENT_EMAIL, PREVIOUS_EMAIL))

        composeRule.onNodeWithText(text(sharedR.string.general_dialog_cancel_button))
            .performClick()

        verify(onConfirmationCancelled).invoke()
        verify(onLogOutConfirmed, never()).invoke()
    }

    @Test
    fun `test that the back key in the logout confirmation calls onConfirmationCancelled`() {
        setContent(FreeAccountLimitDialogState.LogOutConfirmation(CURRENT_EMAIL, PREVIOUS_EMAIL))

        Espresso.pressBack()

        verify(onConfirmationCancelled).invoke()
    }

    @Test
    fun `test that the processing state shows a progress dialog that the back key does not close`() {
        setContent(FreeAccountLimitDialogState.Processing)

        Espresso.pressBack()

        composeRule.onNodeWithTag(FreeAccountLimitOverlayTestTags.PROCESSING).assertIsDisplayed()
        composeRule.onNodeWithTag(FreeAccountLimitOverlayTestTags.DIALOG).assertDoesNotExist()
    }

    private companion object {
        const val CURRENT_EMAIL = "new.account@mega.io"
        const val PREVIOUS_EMAIL = "previous.account@mega.io"
        const val OTHER_EMAIL = "other.account@mega.io"
    }
}
