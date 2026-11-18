package mega.privacy.android.app.presentation.versions.view

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.R
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.fromPluralId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class VersionsDialogsTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private var confirmClicks = 0
    private var dismissRequests = 0

    private fun setDeleteVersionsDialog(count: Int) {
        composeTestRule.setContent {
            DeleteVersionsDialog(
                count = count,
                onConfirmClicked = { confirmClicks++ },
                onDismissRequest = { dismissRequests++ },
            )
        }
    }

    private fun setRevertVersionPermissionDialog() {
        composeTestRule.setContent {
            RevertVersionPermissionDialog(
                onConfirmClicked = { confirmClicks++ },
                onDismissRequest = { dismissRequests++ },
            )
        }
    }

    private fun setDeleteVersionHistoryDialog() {
        composeTestRule.setContent {
            DeleteVersionHistoryDialog(
                onConfirmClicked = { confirmClicks++ },
                onDismissRequest = { dismissRequests++ },
            )
        }
    }

    @Test
    fun `test that DeleteVersionsDialog shows the single version texts when count is 1`() {
        setDeleteVersionsDialog(count = 1)

        composeTestRule.onNodeWithText(fromPluralId(R.plurals.title_dialog_delete_version, 1))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(R.string.content_dialog_delete_version))
            .assertIsDisplayed()
    }

    @Test
    fun `test that DeleteVersionsDialog shows the multiple versions texts with the count when count is more than 1`() {
        setDeleteVersionsDialog(count = 3)

        composeTestRule.onNodeWithText(fromPluralId(R.plurals.title_dialog_delete_version, 3))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(
            fromId(R.string.content_dialog_delete_multiple_version, 3)
        ).assertIsDisplayed()
    }

    @Test
    fun `test that DeleteVersionsDialog calls onConfirmClicked when delete is clicked`() {
        setDeleteVersionsDialog(count = 2)

        composeTestRule.onNodeWithText(fromId(R.string.context_delete)).performClick()

        assertThat(confirmClicks).isEqualTo(1)
        assertThat(dismissRequests).isEqualTo(0)
    }

    @Test
    fun `test that DeleteVersionsDialog calls onDismissRequest when cancel is clicked`() {
        setDeleteVersionsDialog(count = 2)

        composeTestRule.onNodeWithText(fromId(sharedR.string.general_dialog_cancel_button))
            .performClick()

        assertThat(dismissRequests).isEqualTo(1)
        assertThat(confirmClicks).isEqualTo(0)
    }

    @Test
    fun `test that RevertVersionPermissionDialog shows the permission error texts`() {
        setRevertVersionPermissionDialog()

        composeTestRule.onNodeWithTag(REVERT_VERSION_PERMISSION_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(R.string.permissions_error_label))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(R.string.alert_not_enough_permissions_revert))
            .assertIsDisplayed()
    }

    @Test
    fun `test that RevertVersionPermissionDialog calls onConfirmClicked when create new file is clicked`() {
        setRevertVersionPermissionDialog()

        composeTestRule.onNodeWithText(fromId(R.string.create_new_file_action)).performClick()

        assertThat(confirmClicks).isEqualTo(1)
        assertThat(dismissRequests).isEqualTo(0)
    }

    @Test
    fun `test that RevertVersionPermissionDialog calls onDismissRequest when cancel is clicked`() {
        setRevertVersionPermissionDialog()

        composeTestRule.onNodeWithText(fromId(sharedR.string.general_dialog_cancel_button))
            .performClick()

        assertThat(dismissRequests).isEqualTo(1)
        assertThat(confirmClicks).isEqualTo(0)
    }

    @Test
    fun `test that RevertVersionPermissionDialog does not call onDismissRequest when back is pressed`() {
        setRevertVersionPermissionDialog()

        pressBack()
        composeTestRule.waitForIdle()

        assertThat(dismissRequests).isEqualTo(0)
        composeTestRule.onNodeWithTag(REVERT_VERSION_PERMISSION_DIALOG_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that DeleteVersionHistoryDialog calls onDismissRequest when back is pressed`() {
        setDeleteVersionHistoryDialog()

        pressBack()
        composeTestRule.waitForIdle()

        assertThat(dismissRequests).isEqualTo(1)
    }

    @Test
    fun `test that DeleteVersionHistoryDialog shows the delete history texts`() {
        setDeleteVersionHistoryDialog()

        composeTestRule.onNodeWithText(fromId(R.string.title_delete_version_history))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(R.string.text_delete_version_history))
            .assertIsDisplayed()
    }

    @Test
    fun `test that DeleteVersionHistoryDialog calls onConfirmClicked when delete is clicked`() {
        setDeleteVersionHistoryDialog()

        composeTestRule.onNodeWithText(fromId(R.string.context_delete)).performClick()

        assertThat(confirmClicks).isEqualTo(1)
        assertThat(dismissRequests).isEqualTo(0)
    }

    @Test
    fun `test that DeleteVersionHistoryDialog calls onDismissRequest when cancel is clicked`() {
        setDeleteVersionHistoryDialog()

        composeTestRule.onNodeWithText(fromId(sharedR.string.general_dialog_cancel_button))
            .performClick()

        assertThat(dismissRequests).isEqualTo(1)
        assertThat(confirmClicks).isEqualTo(0)
    }
}
