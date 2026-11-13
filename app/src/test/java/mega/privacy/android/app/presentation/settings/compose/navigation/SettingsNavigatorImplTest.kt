package mega.privacy.android.app.presentation.settings.compose.navigation

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.presentation.settings.SettingsActivity
import mega.privacy.android.app.presentation.settings.SettingsComposeActivity
import mega.privacy.android.app.presentation.settings.SettingsFragment.Companion.INITIAL_PREFERENCE
import mega.privacy.android.app.presentation.settings.SettingsFragment.Companion.NAVIGATE_TO_INITIAL_PREFERENCE
import mega.privacy.android.app.presentation.settings.mapper.SettingsNavKeysMapper
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.navigation.destination.SecuritySettingsNavKey
import mega.privacy.android.navigation.destination.SettingsHomeNavKey
import mega.privacy.android.navigation.destination.qrCodeSettingsTargetPreference
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Runs with Robolectric because the test reads the extras of the started [Intent].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SettingsNavigatorImplTest {

    private lateinit var underTest: SettingsNavigatorImpl

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val context = mock<Context>()

    @Before
    fun setUp() {
        whenever(context.packageName)
            .thenReturn(ApplicationProvider.getApplicationContext<Context>().packageName)
        underTest = SettingsNavigatorImpl(
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            settingsNavKeysMapper = SettingsNavKeysMapper(),
            coroutineScope = CoroutineScope(UnconfinedTestDispatcher()),
        )
    }

    @Test
    fun `test that openSettings starts SettingsComposeActivity with the mapped keys when the flag is enabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SettingsComposeUI)).thenReturn(true)

            underTest.openSettings(context, qrCodeSettingsTargetPreference)

            val intent = startedIntent()
            assertThat(intent.component?.className)
                .isEqualTo(SettingsComposeActivity::class.java.name)
            assertThat(SettingsComposeActivity.getNavKeys(intent))
                .containsExactly(SettingsHomeNavKey, SecuritySettingsNavKey)
                .inOrder()
        }

    @Test
    fun `test that openSettings starts SettingsActivity with the target preference when the flag is disabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SettingsComposeUI)).thenReturn(false)

            underTest.openSettings(context, qrCodeSettingsTargetPreference)

            val intent = startedIntent()
            assertThat(intent.component?.className).isEqualTo(SettingsActivity::class.java.name)
            assertThat(intent.getStringExtra(INITIAL_PREFERENCE))
                .isEqualTo(qrCodeSettingsTargetPreference.preferenceId)
            assertThat(intent.getBooleanExtra(NAVIGATE_TO_INITIAL_PREFERENCE, true))
                .isEqualTo(qrCodeSettingsTargetPreference.requiresNavigation)
        }

    private fun startedIntent(): Intent {
        val captor = argumentCaptor<Intent>()
        verify(context).startActivity(captor.capture())
        return captor.firstValue
    }
}
