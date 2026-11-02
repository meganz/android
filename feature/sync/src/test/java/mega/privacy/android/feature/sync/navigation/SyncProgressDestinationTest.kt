package mega.privacy.android.feature.sync.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagResolver
import mega.privacy.android.navigation.contract.featureflag.LocalFeatureFlagResolver
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

@RunWith(AndroidJUnit4::class)
internal class SyncProgressDestinationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val navigationHandler = mock<NavigationHandler>()
    private val key = SyncProgressNavKey(syncId = 42L, initialTab = SyncProgressInitialTab.Issues)

    private var contentKey: SyncProgressNavKey? = null
    private var contentNavigator: SyncProgressNavigator? = null

    private val underTest: (NavKey) -> NavEntry<NavKey> = entryProvider {
        syncProgressScreen(
            navigationHandler = navigationHandler,
            openUpgradeAccountPage = {},
            content = { key, navigator ->
                contentKey = key
                contentNavigator = navigator
                Box(Modifier.fillMaxSize().testTag(CONTENT_TAG))
            },
        )
    }

    @Test
    fun `test that the entry shows the screen and keeps its key when the flag is on`() {
        setContent(isFlagEnabled = true)

        composeTestRule.onNodeWithTag(CONTENT_TAG).assertIsDisplayed()
        verify(navigationHandler, never()).remove(any())
        assertThat(contentKey).isEqualTo(key)
        checkNotNull(contentNavigator).closed()
        verify(navigationHandler).remove(key)
    }

    @Test
    fun `test that the entry removes its key and shows nothing when the flag is off`() {
        setContent(isFlagEnabled = false)

        composeTestRule.onNodeWithTag(CONTENT_TAG).assertDoesNotExist()
        verify(navigationHandler).remove(key)
        verifyNoMoreInteractions(navigationHandler)
    }

    private fun setContent(isFlagEnabled: Boolean) {
        val entry = underTest(key)
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalFeatureFlagResolver provides FeatureFlagResolver { feature ->
                    feature == ApiFeatures.SyncProgress && isFlagEnabled
                }
            ) {
                entry.Content()
            }
        }
        composeTestRule.waitForIdle()
    }

    private companion object {
        const val CONTENT_TAG = "test:sync_progress_content"
    }
}
