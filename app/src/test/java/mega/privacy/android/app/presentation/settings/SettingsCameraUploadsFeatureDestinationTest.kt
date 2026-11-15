package mega.privacy.android.app.presentation.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.presentation.settings.camerauploads.INTENT_EXTRA_KEY_SHOW_DISABLE_CU
import mega.privacy.android.app.presentation.settings.camerauploads.SettingsCameraUploadsActivity
import mega.privacy.android.navigation.destination.SettingsCameraUploadsNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class SettingsCameraUploadsFeatureDestinationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val removedKeys = mutableListOf<NavKey>()

    @Test
    fun `test that the entry opens the camera uploads settings with the disable prompt when the key requests it`() {
        val key = SettingsCameraUploadsNavKey(showDisableCameraUploadsPrompt = true)

        setContent(key)

        val started = shadowOf(composeRule.activity).nextStartedActivity
        assertThat(started.component?.className)
            .isEqualTo(SettingsCameraUploadsActivity::class.java.name)
        assertThat(started.getBooleanExtra(INTENT_EXTRA_KEY_SHOW_DISABLE_CU, false)).isTrue()
        assertThat(removedKeys).containsExactly(key)
    }

    @Test
    fun `test that the entry opens the camera uploads settings without the disable prompt when the key does not request it`() {
        val key = SettingsCameraUploadsNavKey()

        setContent(key)

        val started = shadowOf(composeRule.activity).nextStartedActivity
        assertThat(started.component?.className)
            .isEqualTo(SettingsCameraUploadsActivity::class.java.name)
        assertThat(started.getBooleanExtra(INTENT_EXTRA_KEY_SHOW_DISABLE_CU, true)).isFalse()
        assertThat(removedKeys).containsExactly(key)
    }

    private fun setContent(key: SettingsCameraUploadsNavKey) {
        val entry = entryProvider<NavKey> {
            with(SettingsCameraUploadsFeatureDestination()) {
                settingsCameraUploadsLegacyNavigationDestination(removeDestination = removedKeys::add)
            }
        }(key)
        composeRule.setContent { entry.Content() }
        composeRule.waitForIdle()
    }
}
