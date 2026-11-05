package mega.privacy.android.feature.sync.ui.views

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
internal class SyncPauseReasonBannerTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `test that the banner shows the not charging message when the reason is NotCharging`() {
        setBanner(SyncPauseReason.NotCharging)

        composeTestRule.onNodeWithText(sharedR.string.sync_progress_banner_not_charging)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the banner shows the low battery message when the reason is LowBattery`() {
        setBanner(SyncPauseReason.LowBattery)

        composeTestRule.onNodeWithText(sharedR.string.general_message_sync_paused_low_battery_level)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the banner shows the battery saver message when the reason is BatterySaver`() {
        setBanner(SyncPauseReason.BatterySaver)

        composeTestRule.onNodeWithText(sharedR.string.sync_list_sync_state_paused_battery_saver)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the banner shows the lost wifi title and text when the reason is NoWifi`() {
        setBanner(SyncPauseReason.NoWifi)

        composeTestRule.onNodeWithText(sharedR.string.general_sync_warning_lost_wifi_title)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(sharedR.string.general_sync_warning_lost_wifi_text)
            .assertIsDisplayed()
    }

    private fun setBanner(reason: SyncPauseReason) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncPauseReasonBanner(reason = reason)
            }
        }
    }
}
