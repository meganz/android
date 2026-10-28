package mega.privacy.android.app.presentation.settings

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.usecase.network.IsOfflineModeEnabledUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LegacySettingsDestinationViewModelTest {

    private lateinit var underTest: LegacySettingsDestinationViewModel

    private val isOfflineModeEnabledUseCase = mock<IsOfflineModeEnabledUseCase>()

    @BeforeEach
    fun setUp() {
        reset(isOfflineModeEnabledUseCase)
        underTest = LegacySettingsDestinationViewModel(
            isOfflineModeEnabledUseCase = isOfflineModeEnabledUseCase,
        )
    }

    @Test
    fun `test that isOfflineMode is true when offline mode is enabled`() = runTest {
        whenever(isOfflineModeEnabledUseCase()).thenReturn(true)

        assertThat(underTest.isOfflineMode()).isTrue()
    }

    @Test
    fun `test that isOfflineMode is false when offline mode is disabled`() = runTest {
        whenever(isOfflineModeEnabledUseCase()).thenReturn(false)

        assertThat(underTest.isOfflineMode()).isFalse()
    }

    @Test
    fun `test that isOfflineMode is false when the use case throws`() = runTest {
        whenever(isOfflineModeEnabledUseCase()).thenAnswer { throw IllegalStateException() }

        assertThat(underTest.isOfflineMode()).isFalse()
    }
}
