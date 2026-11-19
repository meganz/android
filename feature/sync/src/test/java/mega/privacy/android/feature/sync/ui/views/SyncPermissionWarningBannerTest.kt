package mega.privacy.android.feature.sync.ui.views

import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.sync.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@Config(qualifiers = "fr-rFr-w1080dp-h1920dp")
@RunWith(AndroidJUnit4::class)
internal class SyncPermissionWarningBannerTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `test that the battery optimisation banner is displayed`() {
        setBanner(isBackgroundRestricted = false)

        bannerNode().assertIsDisplayed()
    }

    @Test
    fun `test that clicking the banner opens the battery optimisation request when the app is not background restricted`() {
        setBanner(isBackgroundRestricted = false)

        bannerNode().performClick()

        val intent = shadowOf(composeTestRule.activity).nextStartedActivity
        assertThat(intent.action).isEqualTo(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        assertThat(intent.data.toString())
            .isEqualTo("package:${composeTestRule.activity.packageName}")
    }

    @Test
    fun `test that clicking the banner opens App info when the app is background restricted`() {
        setBanner(isBackgroundRestricted = true)

        bannerNode().performClick()

        val intent = shadowOf(composeTestRule.activity).nextStartedActivity
        assertThat(intent.action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        assertThat(intent.data.toString())
            .isEqualTo("package:${composeTestRule.activity.packageName}")
    }

    private fun setBanner(isBackgroundRestricted: Boolean) {
        composeTestRule.setContent {
            SyncPermissionWarningBanner(isBackgroundRestricted = isBackgroundRestricted)
        }
    }

    private fun bannerNode() = composeTestRule.onNodeWithText(
        composeTestRule.activity.getString(R.string.sync_battery_optimisation_banner)
    )
}
