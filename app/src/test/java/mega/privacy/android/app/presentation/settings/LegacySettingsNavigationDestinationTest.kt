package mega.privacy.android.app.presentation.settings

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.BaseActivity
import mega.privacy.android.app.appstate.content.navigation.LegacyActivityNavigationHandler
import mega.privacy.android.app.appstate.content.navigation.NavigationResultManager
import mega.privacy.android.app.appstate.content.navigation.PendingBackStack
import mega.privacy.android.app.presentation.offlinemode.OfflineModeDestinationViewModel
import mega.privacy.android.app.presentation.settings.SettingsFragment.Companion.INITIAL_PREFERENCE
import mega.privacy.android.app.presentation.settings.SettingsFragment.Companion.NAVIGATE_TO_INITIAL_PREFERENCE
import mega.privacy.android.app.presentation.settings.mapper.SettingsNavKeysMapper
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.network.IsOfflineModeEnabledUseCase
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagResolver
import mega.privacy.android.navigation.contract.featureflag.LocalFeatureFlagResolver
import mega.privacy.android.navigation.destination.HomeScreensNavKey
import mega.privacy.android.navigation.destination.LegacySettingsNavKey
import mega.privacy.android.navigation.destination.SecuritySettingsNavKey
import mega.privacy.android.navigation.destination.SettingsHomeNavKey
import mega.privacy.android.navigation.destination.qrCodeSettingsTargetPreference
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class LegacySettingsNavigationDestinationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val isOfflineModeEnabledUseCase = mock<IsOfflineModeEnabledUseCase>()
    private val rootKey = HomeScreensNavKey()
    private val key = LegacySettingsNavKey(targetPreference = qrCodeSettingsTargetPreference)
    private val backStack = PendingBackStack<NavKey>(NavBackStack(rootKey, key))
    private val navigationHandler = LegacyActivityNavigationHandler(
        backStack = backStack,
        navigationResultManager = NavigationResultManager(),
    )

    @Test
    fun `test that the entry replaces itself with the mapped Compose settings keys when the flag is enabled`() {
        setContent(isFlagEnabled = true)

        composeTestRule.runOnIdle {
            assertThat(backStack)
                .containsExactly(rootKey, SettingsHomeNavKey, SecuritySettingsNavKey)
                .inOrder()
        }
        assertThat(nextStartedActivityOrNull()).isNull()
    }

    @Test
    fun `test that the entry starts SettingsActivity with the target preference and removes itself when the flag is disabled`() =
        runTest {
            whenever(isOfflineModeEnabledUseCase()).thenReturn(false)

            setContent(isFlagEnabled = false)

            val intent = requireNotNull(nextStartedActivityOrNull())
            assertThat(intent.component?.className).isEqualTo(SettingsActivity::class.java.name)
            assertThat(intent.getStringExtra(INITIAL_PREFERENCE))
                .isEqualTo(qrCodeSettingsTargetPreference.preferenceId)
            assertThat(intent.getBooleanExtra(NAVIGATE_TO_INITIAL_PREFERENCE, true))
                .isEqualTo(qrCodeSettingsTargetPreference.requiresNavigation)
            assertThat(intent.getBooleanExtra(BaseActivity.EXTRA_OFFLINE_MODE, true)).isFalse()
            composeTestRule.runOnIdle { assertThat(backStack).containsExactly(rootKey) }
        }

    @Test
    fun `test that the entry starts SettingsActivity in offline mode when the flag is disabled and offline mode is enabled`() =
        runTest {
            whenever(isOfflineModeEnabledUseCase()).thenReturn(true)

            setContent(isFlagEnabled = false)

            val intent = requireNotNull(nextStartedActivityOrNull())
            assertThat(intent.getBooleanExtra(BaseActivity.EXTRA_OFFLINE_MODE, false)).isTrue()
        }

    private fun setContent(isFlagEnabled: Boolean) {
        val entry = entryProvider<NavKey> {
            SettingFeatureDestination(SettingsNavKeysMapper())
                .navigationGraph(this, navigationHandler, mock<TransferHandler>())
        }(key)
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalFeatureFlagResolver provides FeatureFlagResolver { feature ->
                    feature == ApiFeatures.SettingsComposeUI && isFlagEnabled
                },
                LocalViewModelStoreOwner provides offlineModeViewModelStoreOwner(),
            ) {
                entry.Content()
            }
        }
        composeTestRule.waitForIdle()
    }

    /**
     * Holds the [OfflineModeDestinationViewModel] before the entry asks for it, so that the entry
     * gets it without a Hilt activity. The owner has no default factory, so `hiltViewModel` does
     * not create a Hilt factory for it.
     */
    private fun offlineModeViewModelStoreOwner() = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }.also { owner ->
        ViewModelProvider.create(
            store = owner.viewModelStore,
            factory = viewModelFactory {
                initializer { OfflineModeDestinationViewModel(isOfflineModeEnabledUseCase) }
            },
        )[OfflineModeDestinationViewModel::class]
    }

    private fun nextStartedActivityOrNull(): Intent? =
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
}
