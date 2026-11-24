package mega.privacy.android.feature.sync.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.SyncSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncSettingsItemSelectedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class SyncSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    private val navigationHandler = mock<NavigationHandler>()

    private fun syncTitle() = composeRule.activity.getString(sharedR.string.settings_sync_and_backup_title)

    private fun initComposeRuleContent() {
        composeRule.setContent {
            SyncSettingsItem.Content(navigationHandler = navigationHandler, modifier = Modifier)
        }
    }

    @Test
    fun `test that the row shows the sync title`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(syncTitle()).assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row navigates to the sync settings screen`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(syncTitle()).performClick()

        verify(navigationHandler).navigate(SyncSettingsNavKey)
    }

    @Test
    fun `test that a click on the row tracks the sync item selected event`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(syncTitle()).performClick()

        assertThat(analyticsRule.events).containsExactly(SyncSettingsItemSelectedEvent)
    }
}
