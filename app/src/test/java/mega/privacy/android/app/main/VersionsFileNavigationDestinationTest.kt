package mega.privacy.android.app.main

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.presentation.versions.VersionsFileComposeActivity
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagResolver
import mega.privacy.android.navigation.contract.featureflag.LocalFeatureFlagResolver
import mega.privacy.android.navigation.destination.VersionsFileNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class VersionsFileNavigationDestinationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val removeDestination = mock<() -> Unit>()

    private val underTest: (NavKey) -> NavEntry<NavKey> = entryProvider {
        versionsFileScreen(removeDestination = removeDestination)
    }

    @Test
    fun `test that versionsFileScreen opens the compose activity when the flag is enabled`() {
        setContent(isComposeEnabled = true)

        val intent = nextStartedActivity()
        assertThat(intent.component?.className)
            .isEqualTo(VersionsFileComposeActivity::class.java.name)
        assertThat(intent.getLongExtra(Constants.HANDLE, -1L)).isEqualTo(NODE_HANDLE)
    }

    @Test
    fun `test that versionsFileScreen opens the legacy activity when the flag is disabled`() {
        setContent(isComposeEnabled = false)

        val intent = nextStartedActivity()
        assertThat(intent.component?.className).isEqualTo(VersionsFileActivity::class.java.name)
        assertThat(intent.getLongExtra(Constants.HANDLE, -1L)).isEqualTo(NODE_HANDLE)
    }

    @Test
    fun `test that versionsFileScreen opens the legacy activity when the flag read fails`() {
        setContent(resolver = FeatureFlagResolver { throw RuntimeException("flag read failed") })

        val intent = nextStartedActivity()
        assertThat(intent.component?.className).isEqualTo(VersionsFileActivity::class.java.name)
    }

    @Test
    fun `test that versionsFileScreen removes itself after it opens the activity`() {
        setContent(isComposeEnabled = true)

        verify(removeDestination).invoke()
    }

    private fun setContent(isComposeEnabled: Boolean) = setContent(
        resolver = FeatureFlagResolver { feature ->
            feature == ApiFeatures.VersionsFileComposeUI && isComposeEnabled
        }
    )

    private fun setContent(resolver: FeatureFlagResolver) {
        val entry = underTest(VersionsFileNavKey(NODE_HANDLE))
        composeTestRule.setContent {
            CompositionLocalProvider(LocalFeatureFlagResolver provides resolver) {
                entry.Content()
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun nextStartedActivity(): Intent = requireNotNull(
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
    )
}

private const val NODE_HANDLE = 123L
