package mega.privacy.android.app.camera.setting

import mega.privacy.android.shared.resources.R as sharedR
import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class CameraSettingBottomSheetTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `test that save location switch is shown`() {
        initComposeRule()
        composeRule.onNodeWithTag(SAVE_LOCATION_SWITCH_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that texts are displayed`() {
        initComposeRule()
        composeRule.onNodeWithText(composeRule.activity.getString(sharedR.string.camera_settings_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(composeRule.activity.getString(sharedR.string.camera_settings_save_location_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(composeRule.activity.getString(sharedR.string.camera_settings_save_location_description))
            .assertIsDisplayed()
    }

    @Test
    fun `test that onEnableGeoTagging invoke false in case switch is off`() {
        val onEnableGeoTagging = mock<(Boolean) -> Unit>()
        initComposeRule(onEnableGeoTagging = onEnableGeoTagging)
        composeRule.onNodeWithTag(SAVE_LOCATION_SWITCH_TEST_TAG).performClick()
        verify(onEnableGeoTagging).invoke(false)
    }

    @Test
    fun `test that turning on save location requests precise location when it can be requested`() {
        initComposeRule(isGeoTaggingEnabled = false, isPreciseLocationRequestable = true)
        composeRule.onNodeWithTag(SAVE_LOCATION_SWITCH_TEST_TAG).performClick()

        assertThat(lastRequestedPermissions())
            .containsExactly(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    @Test
    fun `test that turning on save location requests approximate location when precise location cannot be requested`() {
        initComposeRule(isGeoTaggingEnabled = false, isPreciseLocationRequestable = false)
        composeRule.onNodeWithTag(SAVE_LOCATION_SWITCH_TEST_TAG).performClick()

        assertThat(lastRequestedPermissions())
            .containsExactly(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    private fun lastRequestedPermissions() =
        shadowOf(composeRule.activity).lastRequestedPermission?.requestedPermissions?.toList()

    private fun initComposeRule(
        onEnableGeoTagging: (Boolean) -> Unit = {},
        isGeoTaggingEnabled: Boolean = true,
        isPreciseLocationRequestable: Boolean = false,
    ) {
        composeRule.setContent {
            CameraSettingBottomSheet(
                state = CameraSettingUiState(isGeoTaggingEnabled = isGeoTaggingEnabled),
                onEnableGeoTagging = onEnableGeoTagging,
                showPermissionDeniedSnackbar = {},
                isPreciseLocationRequestable = isPreciseLocationRequestable,
            )
        }
    }
}