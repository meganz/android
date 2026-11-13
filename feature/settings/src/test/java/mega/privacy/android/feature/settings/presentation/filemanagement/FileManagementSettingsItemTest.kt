package mega.privacy.android.feature.settings.presentation.filemanagement

import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.FileManagementSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.FileManagementSettingsItemSelectedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class FileManagementSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    private val navigationHandler = mock<NavigationHandler>()

    private fun fileManagementTitle() =
        composeRule.activity.getString(sharedR.string.settings_section_file_management)

    private fun initComposeRuleContent() {
        composeRule.setContent {
            FileManagementSettingsItem.Content(
                navigationHandler = navigationHandler,
                modifier = Modifier,
            )
        }
    }

    @Test
    fun `test that the row shows the file management title`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(fileManagementTitle()).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the leading icon`() {
        initComposeRuleContent()

        composeRule.onNodeWithTag(
            "settings_$FILE_MANAGEMENT_SETTINGS_ITEM_KEY:leading_icon",
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row navigates to the file management settings screen`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(fileManagementTitle()).performClick()

        verify(navigationHandler).navigate(FileManagementSettingsNavKey)
    }

    @Test
    fun `test that a click on the row tracks the file management item selected event`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(fileManagementTitle()).performClick()

        assertThat(analyticsRule.events).containsExactly(FileManagementSettingsItemSelectedEvent)
    }
}
