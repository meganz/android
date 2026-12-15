package mega.privacy.android.app.appstate.global.initialisation.appstart

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.StorageStateEvent
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class OverDiskQuotaPaywallInitialiserTest {

    private val monitorStorageStateEventUseCase = mock<MonitorStorageStateEventUseCase>()
    private val storageStateEventFlow = MutableStateFlow(storageStateEvent(StorageState.Unknown))
    private val launcher = FakeOverDiskQuotaPaywallLauncher()

    @Test
    fun `test that invoke opens the paywall when storage state changes to PayWall`() =
        runTest(UnconfinedTestDispatcher()) {
            startInitialiser()

            emitStorageState(StorageState.Red)
            emitStorageState(StorageState.PayWall)

            assertThat(launcher.launched).isEqualTo(1)
        }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = StorageState::class, names = ["PayWall"], mode = EnumSource.Mode.EXCLUDE)
    fun `test that invoke does not open the paywall when storage state is not PayWall`(
        storageState: StorageState,
    ) = runTest(UnconfinedTestDispatcher()) {
        startInitialiser()

        emitStorageState(storageState)

        assertThat(launcher.started).isEqualTo(0)
    }

    @Test
    fun `test that invoke opens the paywall when storage state is PayWall at start`() =
        runTest(UnconfinedTestDispatcher()) {
            emitStorageState(StorageState.PayWall)

            startInitialiser()

            assertThat(launcher.launched).isEqualTo(1)
        }

    @Test
    fun `test that invoke opens the paywall again when storage state returns to PayWall`() =
        runTest(UnconfinedTestDispatcher()) {
            startInitialiser()

            emitStorageState(StorageState.PayWall)
            emitStorageState(StorageState.Green)
            emitStorageState(StorageState.PayWall)

            assertThat(launcher.launched).isEqualTo(2)
        }

    @Test
    fun `test that invoke cancels a waiting launch when storage state leaves PayWall`() =
        runTest(UnconfinedTestDispatcher()) {
            launcher.waitForActivity = CompletableDeferred()
            startInitialiser()

            emitStorageState(StorageState.PayWall)
            emitStorageState(StorageState.Green)
            launcher.waitForActivity?.complete(Unit)

            assertThat(launcher.started).isEqualTo(1)
            assertThat(launcher.launched).isEqualTo(0)
        }

    private fun TestScope.startInitialiser() {
        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateEventFlow)
        val underTest = OverDiskQuotaPaywallInitialiser(
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            overDiskQuotaPaywallLauncher = launcher,
        )
        backgroundScope.launch { underTest() }
    }

    private fun emitStorageState(storageState: StorageState) {
        storageStateEventFlow.value = storageStateEvent(storageState)
    }

    private fun storageStateEvent(storageState: StorageState) = StorageStateEvent(
        handle = 1L,
        storageState = storageState,
    )

    private class FakeOverDiskQuotaPaywallLauncher : OverDiskQuotaPaywallLauncher {
        var waitForActivity: CompletableDeferred<Unit>? = null
        var started = 0
        var launched = 0

        override suspend fun launch() {
            started++
            waitForActivity?.await()
            launched++
        }
    }
}
