package mega.privacy.android.feature.transfers.presentation.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.TransfersSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class TransfersSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val navigationHandler = mock<NavigationHandler>()

    private fun transfersTitle() =
        composeRule.activity.getString(sharedR.string.general_section_transfers)

    private fun initComposeRuleContent() {
        composeRule.setContent {
            TransfersSettingsItem.Content(
                navigationHandler = navigationHandler,
                modifier = Modifier,
            )
        }
    }

    @Test
    fun `test that the row shows the transfers title`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(transfersTitle()).assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row navigates to the transfers settings screen`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(transfersTitle()).performClick()

        verify(navigationHandler).navigate(TransfersSettingsNavKey)
    }
}
