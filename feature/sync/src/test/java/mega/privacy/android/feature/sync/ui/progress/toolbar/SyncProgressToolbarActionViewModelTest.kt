package mega.privacy.android.feature.sync.ui.progress.toolbar

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorRetryingSyncTransferOverQuotaUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncEngineStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressBlockersUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressStatusUseCase
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressToolbarActionUiStateMapper
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBlockReason
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressIndicator
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressToolbarActionUiState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncProgressToolbarActionViewModelTest {

    private lateinit var underTest: SyncProgressToolbarActionViewModel

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val monitorSyncProgressStatusUseCase = mock<MonitorSyncProgressStatusUseCase>()
    private val monitorSyncProgressBlockersUseCase = mock<MonitorSyncProgressBlockersUseCase>()
    private val monitorSyncEngineStatusUseCase = mock<MonitorSyncEngineStatusUseCase>()
    private val monitorRetryingSyncTransferOverQuotaUseCase =
        mock<MonitorRetryingSyncTransferOverQuotaUseCase>()

    private val statusFlow = MutableStateFlow(status())
    private val blockersFlow = MutableStateFlow(blockers())
    private val engineFlow = MutableStateFlow(engine())
    private val retryingOverQuotaFlow = MutableStateFlow(false)

    @BeforeEach
    fun setUp() {
        statusFlow.value = status()
        blockersFlow.value = blockers()
        engineFlow.value = engine()
        retryingOverQuotaFlow.value = false
        monitorSyncProgressStatusUseCase.stub { on { invoke() } doReturn statusFlow }
        monitorSyncProgressBlockersUseCase.stub { on { invoke() } doReturn blockersFlow }
        monitorSyncEngineStatusUseCase.stub { on { invoke() } doReturn engineFlow }
        monitorRetryingSyncTransferOverQuotaUseCase.stub {
            on { invoke() } doReturn retryingOverQuotaFlow
        }
        underTest = SyncProgressToolbarActionViewModel(
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            monitorSyncProgressStatusUseCase = monitorSyncProgressStatusUseCase,
            monitorSyncProgressBlockersUseCase = monitorSyncProgressBlockersUseCase,
            monitorSyncEngineStatusUseCase = monitorSyncEngineStatusUseCase,
            monitorRetryingSyncTransferOverQuotaUseCase = monitorRetryingSyncTransferOverQuotaUseCase,
            syncProgressToolbarActionUiStateMapper = SyncProgressToolbarActionUiStateMapper(),
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            getFeatureFlagValueUseCase,
            monitorSyncProgressStatusUseCase,
            monitorSyncProgressBlockersUseCase,
            monitorSyncEngineStatusUseCase,
            monitorRetryingSyncTransferOverQuotaUseCase,
        )
    }

    @Test
    fun `test that uiState is Hidden and status is never monitored when the flag is disabled`() =
        runTest {
            stubFlag(isEnabled = false)

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
                expectNoEvents()
            }

            verify(getFeatureFlagValueUseCase).invoke(ApiFeatures.SyncProgress)
            verifyNoMonitorInvoked()
        }

    @Test
    fun `test that uiState is Hidden and status is never monitored when the flag lookup fails`() =
        runTest {
            getFeatureFlagValueUseCase.stub {
                onBlocking { invoke(any()) } doThrow RuntimeException("flag read failed")
            }

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
                expectNoEvents()
            }

            verify(getFeatureFlagValueUseCase).invoke(ApiFeatures.SyncProgress)
            verifyNoMonitorInvoked()
        }

    @Test
    fun `test that the initial uiState is Hidden`() = runTest {
        stubFlag(isEnabled = true)

        assertThat(underTest.uiState.value).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
    }

    @Test
    fun `test that uiState is Indeterminate while scanning before the first percent`() = runTest {
        stubFlag(isEnabled = true)
        statusFlow.value = status(phase = SyncProgressPhase.Checking, fraction = null)
        engineFlow.value = engine(
            status = SyncEngineStatus.Busy(SyncEngineWork.Scanning),
            busyWork = SyncEngineWork.Scanning,
        )

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(visible(SyncProgressIndicator.Indeterminate))
        }
    }

    @Test
    fun `test that uiState is Blocked issues when the stall flag and issues are set`() = runTest {
        stubFlag(isEnabled = true)
        engineFlow.value = engine(
            status = SyncEngineStatus.IssuesFound(issueCount = 3),
            issueCount = 3,
        )

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(blocked(SyncProgressBlockReason.Issues, 40))
        }
    }

    @Test
    fun `test that uiState is Blocked issues when a sync is disabled by an error`() = runTest {
        stubFlag(isEnabled = true)
        engineFlow.value = engine(disabledSyncCount = 1)

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(blocked(SyncProgressBlockReason.Issues, 40))
        }
    }

    @Test
    fun `test that uiState is Blocked paused when all transfers are paused with work pending`() =
        runTest {
            stubFlag(isEnabled = true)
            engineFlow.value = engine(
                status = SyncEngineStatus.Paused(SyncEnginePauseCause.TransfersPaused),
                busyWork = SyncEngineWork.Transferring,
            )

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(blocked(SyncProgressBlockReason.Paused, 40))
            }
        }

    @Test
    fun `test that uiState is Blocked paused after Pause all with interrupted files`() = runTest {
        stubFlag(isEnabled = true)
        statusFlow.value = status(
            phase = SyncProgressPhase.Paused(SyncPauseCause.User),
            interrupted = 40,
        )
        engineFlow.value = engine(
            status = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User)),
            busyWork = null,
        )

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(blocked(SyncProgressBlockReason.Paused, 40))
        }
    }

    @Test
    fun `test that uiState is Blocked over quota when a retrying row is over transfer quota with work`() =
        runTest {
            stubFlag(isEnabled = true)

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(visible(SyncProgressIndicator.InProgress(40)))

                retryingOverQuotaFlow.value = true

                assertThat(awaitItem()).isEqualTo(blocked(SyncProgressBlockReason.OverQuota, 40))
            }
        }

    @Test
    fun `test that uiState follows every engine status change`() = runTest {
        stubFlag(isEnabled = true)
        statusFlow.value = status(phase = SyncProgressPhase.Checking, fraction = null)
        engineFlow.value = engine(
            status = SyncEngineStatus.Busy(SyncEngineWork.Scanning),
            busyWork = SyncEngineWork.Scanning,
        )

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(visible(SyncProgressIndicator.Indeterminate))

            statusFlow.value = status(phase = SyncProgressPhase.UpToDate, fraction = null)
            engineFlow.value = engine(
                status = SyncEngineStatus.UpToDate(isAccountFull = false),
                busyWork = null,
            )

            assertThat(awaitItem()).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
            expectNoEvents()
        }
    }

    @Test
    fun `test that uiState shows no hidden state between the trailing scan and completed`() =
        runTest {
            stubFlag(isEnabled = true)
            statusFlow.value = status(phase = SyncProgressPhase.Checking, fraction = 1f)
            engineFlow.value = engine(
                status = SyncEngineStatus.Busy(SyncEngineWork.Scanning),
                busyWork = SyncEngineWork.Scanning,
            )

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(visible(SyncProgressIndicator.InProgress(99)))

                engineFlow.value = engine(
                    status = SyncEngineStatus.UpToDate(isAccountFull = false),
                    busyWork = null,
                )

                expectNoEvents()

                statusFlow.value = status(phase = SyncProgressPhase.Completed, fraction = 1f)

                assertThat(awaitItem()).isEqualTo(visible(SyncProgressIndicator.Completed))

                statusFlow.value = status(phase = SyncProgressPhase.UpToDate, fraction = null)

                assertThat(awaitItem()).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
                expectNoEvents()
            }
        }

    @Test
    fun `test that uiState waits for the engine status before showing anything`() = runTest {
        stubFlag(isEnabled = true)
        monitorSyncEngineStatusUseCase.stub {
            on { invoke() } doReturn MutableSharedFlow<SyncEngineState>()
        }

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
            expectNoEvents()
        }
    }

    @Test
    fun `test that uiState waits for the retrying over quota signal before showing anything`() =
        runTest {
            stubFlag(isEnabled = true)
            monitorRetryingSyncTransferOverQuotaUseCase.stub {
                on { invoke() } doReturn MutableSharedFlow<Boolean>()
            }

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
                expectNoEvents()
            }
        }

    @Test
    fun `test that uiState does not emit a duplicate state`() = runTest {
        stubFlag(isEnabled = true)

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(visible(SyncProgressIndicator.InProgress(40)))

            engineFlow.value = engine().copy(reevaluateAtMillis = 1_000L)

            expectNoEvents()
        }
    }

    @Test
    fun `test that uiState keeps its last value when an upstream fails`() = runTest {
        stubFlag(isEnabled = true)
        monitorSyncProgressStatusUseCase.stub {
            on { invoke() } doReturn statusFlow.map {
                if (it.isSeeded) it else throw IllegalStateException("status failed")
            }
        }
        val expected = visible(SyncProgressIndicator.InProgress(40))

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(expected)

            statusFlow.value = status(isSeeded = false)

            expectNoEvents()
        }
        assertThat(underTest.uiState.value).isEqualTo(expected)
    }

    @Test
    fun `test that uiState reads the flag again when collection restarts`() = runTest {
        stubFlag(isEnabled = true)

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(visible(SyncProgressIndicator.InProgress(40)))
        }
        advanceTimeBy(5_001)
        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(visible(SyncProgressIndicator.InProgress(40)))
        }

        verify(getFeatureFlagValueUseCase, times(2)).invoke(ApiFeatures.SyncProgress)
    }

    private fun stubFlag(isEnabled: Boolean) {
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.SyncProgress) } doReturn isEnabled
        }
    }

    private fun verifyNoMonitorInvoked() {
        verify(monitorSyncProgressStatusUseCase, never()).invoke()
        verify(monitorSyncProgressBlockersUseCase, never()).invoke()
        verify(monitorSyncEngineStatusUseCase, never()).invoke()
        verify(monitorRetryingSyncTransferOverQuotaUseCase, never()).invoke()
    }

    private fun visible(indicator: SyncProgressIndicator) =
        SyncProgressToolbarActionUiState.Visible(indicator)

    private fun blocked(reason: SyncProgressBlockReason, percent: Int?) =
        visible(SyncProgressIndicator.Blocked(reason, percent))

    private fun status(
        phase: SyncProgressPhase = SyncProgressPhase.Transferring,
        fraction: Float? = 0.4f,
        interrupted: Int = 0,
        isSeeded: Boolean = true,
    ) = SyncProgressStatus(
        isSeeded = isSeeded,
        phase = phase,
        progress = SyncEpisodeProgress(
            episodeId = 1L,
            processedItems = 5,
            pendingItems = 10,
            interruptedItems = interrupted,
            fraction = fraction,
        ),
    )

    private fun blockers(
        isOffline: Boolean = false,
        isStorageOverQuota: Boolean = false,
        isTransferOverQuota: Boolean = false,
        areTransfersPaused: Boolean = false,
        stalledIssueCount: Int = 0,
    ) = SyncProgressBlockers(
        isOffline = isOffline,
        isStorageOverQuota = isStorageOverQuota,
        isTransferOverQuota = isTransferOverQuota,
        areTransfersPaused = areTransfersPaused,
        stalledIssueCount = stalledIssueCount,
    )

    private fun engine(
        status: SyncEngineStatus = SyncEngineStatus.Busy(SyncEngineWork.Transferring),
        busyWork: SyncEngineWork? = SyncEngineWork.Transferring,
        issueCount: Int = 0,
        disabledSyncCount: Int = 0,
    ) = SyncEngineState(
        status = status,
        busyWork = busyWork,
        issueCount = issueCount,
        disabledSyncCount = disabledSyncCount,
        reevaluateAtMillis = null,
    )
}
