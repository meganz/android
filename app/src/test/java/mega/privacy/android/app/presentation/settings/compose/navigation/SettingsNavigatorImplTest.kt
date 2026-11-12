package mega.privacy.android.app.presentation.settings.compose.navigation

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.presentation.settings.mapper.SettingsNavKeysMapper
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.navigation.destination.SettingsHomeNavKey
import mega.privacy.android.navigation.destination.qrCodeSettingsTargetPreference
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SettingsNavigatorImplTest {

    private lateinit var underTest: SettingsNavigatorImpl

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val settingsNavKeysMapper = mock<SettingsNavKeysMapper>()
    private val context = mock<Context>()

    @BeforeEach
    fun setUp() {
        reset(getFeatureFlagValueUseCase, settingsNavKeysMapper, context)
        underTest = SettingsNavigatorImpl(
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            settingsNavKeysMapper = settingsNavKeysMapper,
            coroutineScope = CoroutineScope(UnconfinedTestDispatcher()),
        )
    }

    @Test
    fun `test that openSettings opens the Compose settings keys of the target when the flag is enabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SettingsComposeUI)).thenReturn(true)
            whenever(settingsNavKeysMapper(qrCodeSettingsTargetPreference))
                .thenReturn(listOf(SettingsHomeNavKey))

            underTest.openSettings(context, qrCodeSettingsTargetPreference)

            verify(settingsNavKeysMapper).invoke(qrCodeSettingsTargetPreference)
            verify(context).startActivity(any())
        }

    @Test
    fun `test that openSettings does not map the target to Compose keys when the flag is disabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SettingsComposeUI)).thenReturn(false)

            underTest.openSettings(context, qrCodeSettingsTargetPreference)

            verifyNoInteractions(settingsNavKeysMapper)
            verify(context).startActivity(any())
        }
}
