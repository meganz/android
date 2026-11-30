package mega.privacy.android.feature.settings.presentation.filemanagement

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.feature.settings.presentation.filemanagement.model.FileVersioningSettingsUiState
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class FileVersioningSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onFileVersioningChanged = mock<(Boolean) -> Unit>()

    private fun string(id: Int) = composeRule.activity.getString(id)

    private fun initComposeRuleContent(uiState: FileVersioningSettingsUiState) {
        composeRule.setContent {
            FileVersioningSettingsRow(
                uiState = uiState,
                onFileVersioningChanged = onFileVersioningChanged,
            )
        }
    }

    private fun data(isEnabled: Boolean, isConnected: Boolean = true) =
        FileVersioningSettingsUiState.Data(
            isFileVersioningEnabled = isEnabled,
            isConnected = isConnected,
        )

    @Test
    fun `test that the row shows the title and the subtitle`() {
        initComposeRuleContent(data(isEnabled = true))

        composeRule.onNodeWithText(string(sharedR.string.settings_file_versioning_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(string(sharedR.string.settings_file_versioning_description))
            .assertIsDisplayed()
    }

    @Test
    fun `test that the toggle is on when file versioning is enabled`() {
        initComposeRuleContent(data(isEnabled = true))

        composeRule.onNode(isToggleable()).assertIsEnabled().assertIsOn()
    }

    @Test
    fun `test that the toggle is off when file versioning is disabled`() {
        initComposeRuleContent(data(isEnabled = false))

        composeRule.onNode(isToggleable()).assertIsEnabled().assertIsOff()
    }

    @Test
    fun `test that the toggle is disabled when the state is Loading`() {
        initComposeRuleContent(FileVersioningSettingsUiState.Loading)

        composeRule.onNode(isToggleable()).assertIsNotEnabled()
    }

    @Test
    fun `test that the toggle is disabled when the device is offline`() {
        initComposeRuleContent(data(isEnabled = true, isConnected = false))

        composeRule.onNode(isToggleable()).assertIsNotEnabled()
    }

    @Test
    fun `test that a click on the toggle calls onFileVersioningChanged with true when file versioning is disabled`() {
        initComposeRuleContent(data(isEnabled = false))

        composeRule.onNode(isToggleable()).performClick()

        verify(onFileVersioningChanged).invoke(true)
        composeRule.onNodeWithTag(DISABLE_FILE_VERSIONING_CONFIRMATION_DIALOG_TAG)
            .assertDoesNotExist()
    }

    @Test
    fun `test that a click on the toggle shows the confirmation dialog when file versioning is enabled`() {
        initComposeRuleContent(data(isEnabled = true))

        composeRule.onNode(isToggleable()).performClick()

        composeRule.onNodeWithTag(DISABLE_FILE_VERSIONING_CONFIRMATION_DIALOG_TAG)
            .assertIsDisplayed()
        composeRule.onNodeWithText(
            string(sharedR.string.settings_disable_file_versioning_dialog_message)
        ).assertIsDisplayed()
        verifyNoInteractions(onFileVersioningChanged)
    }

    @Test
    fun `test that a click on Disable calls onFileVersioningChanged with false and closes the dialog`() {
        initComposeRuleContent(data(isEnabled = true))

        composeRule.onNode(isToggleable()).performClick()
        composeRule.onNodeWithText(
            string(sharedR.string.settings_disable_file_versioning_dialog_confirm_button)
        ).performClick()

        verify(onFileVersioningChanged).invoke(false)
        composeRule.onNodeWithTag(DISABLE_FILE_VERSIONING_CONFIRMATION_DIALOG_TAG)
            .assertDoesNotExist()
    }

    @Test
    fun `test that a click on Cancel closes the dialog without calling onFileVersioningChanged`() {
        initComposeRuleContent(data(isEnabled = true))

        composeRule.onNode(isToggleable()).performClick()
        composeRule.onNodeWithText(string(sharedR.string.general_dialog_cancel_button))
            .performClick()

        verifyNoInteractions(onFileVersioningChanged)
        composeRule.onNodeWithTag(DISABLE_FILE_VERSIONING_CONFIRMATION_DIALOG_TAG)
            .assertDoesNotExist()
    }
}
