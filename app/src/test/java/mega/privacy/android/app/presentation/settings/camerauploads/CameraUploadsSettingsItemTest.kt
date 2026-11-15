package mega.privacy.android.app.presentation.settings.camerauploads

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
import mega.privacy.android.navigation.destination.SettingsCameraUploadsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.CameraUploadsSettingsItemSelectedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class CameraUploadsSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    private val navigationHandler = mock<NavigationHandler>()

    private fun cameraUploadsTitle() =
        composeRule.activity.getString(sharedR.string.general_camera_uploads)

    private fun initComposeRuleContent() {
        composeRule.setContent {
            CameraUploadsSettingsItem.Content(
                navigationHandler = navigationHandler,
                modifier = Modifier,
            )
        }
    }

    @Test
    fun `test that the row shows the camera uploads title`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(cameraUploadsTitle()).assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row navigates to the camera uploads settings screen`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(cameraUploadsTitle()).performClick()

        verify(navigationHandler).navigate(SettingsCameraUploadsNavKey())
    }

    @Test
    fun `test that a click on the row tracks the camera uploads item selected event`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(cameraUploadsTitle()).performClick()

        assertThat(analyticsRule.events).containsExactly(CameraUploadsSettingsItemSelectedEvent)
    }
}
