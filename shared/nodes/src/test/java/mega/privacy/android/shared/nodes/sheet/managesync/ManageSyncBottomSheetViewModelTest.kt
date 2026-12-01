package mega.privacy.android.shared.nodes.sheet.managesync

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ManageSyncBottomSheetViewModelTest {

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()

    @BeforeEach
    fun resetMocks() {
        reset(getFeatureFlagValueUseCase)
    }

    @Test
    fun `test that init shows Exclusions when the exclusions flag is enabled`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncExclusions)).thenReturn(true)

        underTest().state.test {
            assertThat(awaitItem()).isEqualTo(ManageSyncSheetState.Loaded(isExclusionsEnabled = true))
        }
    }

    @Test
    fun `test that init hides Exclusions when the exclusions flag is disabled`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncExclusions)).thenReturn(false)

        underTest().state.test {
            assertThat(awaitItem()).isEqualTo(ManageSyncSheetState.Loaded(isExclusionsEnabled = false))
        }
    }

    @Test
    fun `test that init hides Exclusions when the flag cannot be read`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncExclusions))
            .thenThrow(RuntimeException())

        underTest().state.test {
            assertThat(awaitItem()).isEqualTo(ManageSyncSheetState.Loaded(isExclusionsEnabled = false))
        }
    }

    @Test
    fun `test that the state is Loading until the flag is read`() = runTest {
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.SyncExclusions) } doSuspendableAnswer { awaitCancellation() }
        }

        underTest().state.test {
            assertThat(awaitItem()).isEqualTo(ManageSyncSheetState.Loading)
        }
    }

    private fun underTest() = ManageSyncBottomSheetViewModel(getFeatureFlagValueUseCase)
}
