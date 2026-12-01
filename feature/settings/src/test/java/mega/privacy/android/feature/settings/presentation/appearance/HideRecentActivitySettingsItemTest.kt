package mega.privacy.android.feature.settings.presentation.appearance

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.feature.settings.presentation.appearance.model.HideRecentActivitySettingsUiState
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class HideRecentActivitySettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onCheckedChange = mock<(Boolean) -> Unit>()

    private fun title() =
        composeRule.activity.getString(sharedR.string.home_recents_options_menu_hide_activity)

    private fun subtitle() =
        composeRule.activity.getString(sharedR.string.settings_hide_recent_activity_description)

    private fun initComposeRuleContent(uiState: HideRecentActivitySettingsUiState) {
        composeRule.setContent {
            HideRecentActivitySettingsRow(
                uiState = uiState,
                onCheckedChange = onCheckedChange,
            )
        }
    }

    @Test
    fun `test that the row shows the title and the subtitle`() {
        initComposeRuleContent(HideRecentActivitySettingsUiState.Data(isRecentActivityHidden = false))

        composeRule.onNodeWithText(title()).assertIsDisplayed()
        composeRule.onNodeWithText(subtitle()).assertIsDisplayed()
    }

    @Test
    fun `test that the toggle is on when the recent activity is hidden`() {
        initComposeRuleContent(HideRecentActivitySettingsUiState.Data(isRecentActivityHidden = true))

        composeRule.onNode(isToggleable()).assertIsEnabled().assertIsOn()
    }

    @Test
    fun `test that the toggle is off when the recent activity is not hidden`() {
        initComposeRuleContent(HideRecentActivitySettingsUiState.Data(isRecentActivityHidden = false))

        composeRule.onNode(isToggleable()).assertIsEnabled().assertIsOff()
    }

    @Test
    fun `test that the toggle is disabled when the state is Loading`() {
        initComposeRuleContent(HideRecentActivitySettingsUiState.Loading)

        composeRule.onNode(isToggleable()).assertIsNotEnabled()
    }

    @Test
    fun `test that a click on the row calls onCheckedChange with true when the recent activity is not hidden`() {
        initComposeRuleContent(HideRecentActivitySettingsUiState.Data(isRecentActivityHidden = false))

        composeRule.onNodeWithText(title()).performClick()

        verify(onCheckedChange).invoke(true)
    }

    @Test
    fun `test that a click on the toggle calls onCheckedChange with false when the recent activity is hidden`() {
        initComposeRuleContent(HideRecentActivitySettingsUiState.Data(isRecentActivityHidden = true))

        composeRule.onNode(isToggleable()).performClick()

        verify(onCheckedChange).invoke(false)
    }

    @Test
    fun `test that a click on the row does not call onCheckedChange when the state is Loading`() {
        initComposeRuleContent(HideRecentActivitySettingsUiState.Loading)

        composeRule.onNodeWithText(title()).performClick()

        verify(onCheckedChange, never()).invoke(any())
    }
}
