package mega.privacy.android.feature.settings.presentation.filemanagement

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.feature.settings.presentation.filemanagement.model.EmptyRubbishBinSettingsUiState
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
class EmptyRubbishBinSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onEmptyRubbishBinConfirmed = mock<() -> Unit>()

    private fun string(id: Int, vararg args: Any) = composeRule.activity.getString(id, *args)

    private fun initComposeRuleContent(
        uiState: EmptyRubbishBinSettingsUiState = EmptyRubbishBinSettingsUiState(
            usedRubbishInBytes = USED_RUBBISH,
            isConnected = true,
        ),
    ) {
        composeRule.setContent {
            EmptyRubbishBinSettingsRow(
                uiState = uiState,
                onEmptyRubbishBinConfirmed = onEmptyRubbishBinConfirmed,
            )
        }
    }

    @Test
    fun `test that the row shows the title and the storage that the Rubbish bin uses`() {
        initComposeRuleContent()

        val size = formatFileSize(USED_RUBBISH, composeRule.activity)
        composeRule.onNodeWithText(string(sharedR.string.empty_rubbish_bin_menu))
            .assertIsDisplayed()
        composeRule.onNodeWithText(
            string(sharedR.string.settings_rubbish_bin_currently_using, size)
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows calculating when the size is not available`() {
        initComposeRuleContent(
            EmptyRubbishBinSettingsUiState(usedRubbishInBytes = null, isConnected = true)
        )

        composeRule.onNodeWithText(string(sharedR.string.settings_value_calculating))
            .assertIsDisplayed()
    }

    @Test
    fun `test that the row is disabled when the device is offline`() {
        initComposeRuleContent(
            EmptyRubbishBinSettingsUiState(usedRubbishInBytes = USED_RUBBISH, isConnected = false)
        )

        composeRule.onNodeWithText(string(sharedR.string.empty_rubbish_bin_menu))
            .performClick()

        composeRule.onNodeWithTag(EMPTY_RUBBISH_BIN_CONFIRMATION_DIALOG_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that a click on the row shows the confirmation dialog`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(string(sharedR.string.empty_rubbish_bin_menu))
            .performClick()

        composeRule.onNodeWithTag(EMPTY_RUBBISH_BIN_CONFIRMATION_DIALOG_TAG).assertIsDisplayed()
        composeRule.onNodeWithText(string(sharedR.string.remove_all_rubbish_bin_confirmation))
            .assertIsDisplayed()
        verifyNoInteractions(onEmptyRubbishBinConfirmed)
    }

    @Test
    fun `test that a click on Clear calls onEmptyRubbishBinConfirmed and closes the dialog`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(string(sharedR.string.empty_rubbish_bin_menu))
            .performClick()
        composeRule.onNodeWithText(string(sharedR.string.general_clear)).performClick()

        verify(onEmptyRubbishBinConfirmed).invoke()
        composeRule.onNodeWithTag(EMPTY_RUBBISH_BIN_CONFIRMATION_DIALOG_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that a click on Cancel closes the dialog without calling onEmptyRubbishBinConfirmed`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(string(sharedR.string.empty_rubbish_bin_menu))
            .performClick()
        composeRule.onNodeWithText(string(sharedR.string.general_dialog_cancel_button))
            .performClick()

        verifyNoInteractions(onEmptyRubbishBinConfirmed)
        composeRule.onNodeWithTag(EMPTY_RUBBISH_BIN_CONFIRMATION_DIALOG_TAG).assertDoesNotExist()
    }

    companion object {
        private const val USED_RUBBISH = 1_288_490_189L
    }
}
