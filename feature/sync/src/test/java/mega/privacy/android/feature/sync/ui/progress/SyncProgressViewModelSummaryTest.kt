package mega.privacy.android.feature.sync.ui.progress

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferBatchProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRow
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferSpeeds
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncTransferSpeedsUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncTransferStoreUseCase
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressSummaryUiModelMapper
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressSummaryUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressUiState
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.spy
import org.mockito.kotlin.verifyNoInteractions

@ExtendWith(CoroutineMainDispatcherExtension::class)
class SyncProgressViewModelSummaryTest {

    private lateinit var underTest: SyncProgressViewModel

    private lateinit var statusFlow: MutableStateFlow<SyncProgressStatus>
    private lateinit var storeFlow: MutableStateFlow<SyncTransferStoreState>
    private lateinit var speedsFlow: MutableSharedFlow<SyncTransferSpeeds>
    private lateinit var summaryMapper: SyncProgressSummaryUiModelMapper

    @BeforeEach
    fun setUp() {
        statusFlow = MutableStateFlow(status())
        storeFlow = MutableStateFlow(store())
        speedsFlow = MutableSharedFlow(replay = 1)
        summaryMapper = spy(SyncProgressSummaryUiModelMapper())
        underTest = createSyncProgressViewModel(
            monitorSyncProgressStatusUseCase = mock<MonitorSyncProgressStatusUseCase> {
                on { invoke() } doReturn statusFlow
            },
            monitorSyncTransferSpeedsUseCase = mock<MonitorSyncTransferSpeedsUseCase> {
                on { invoke() } doReturn speedsFlow
            },
            syncProgressUiStateMapper = createSyncProgressUiStateMapper(summaryMapper = summaryMapper),
            monitorSyncTransferStoreUseCase = mock<MonitorSyncTransferStoreUseCase> {
                on { invoke() } doReturn storeFlow
            },
        )
    }

    @Test
    fun `test that uiState exposes the summary from the store and the speeds`() = runTest {
        statusFlow.value = status(fraction = 0.25f)
        storeFlow.value = store(counts = counts(lifetimeUp = 4 to 3, batchUp = 4 to 3))
        speedsFlow.emit(SyncTransferSpeeds(uploadSpeed = 2_000L, downloadSpeed = null))

        assertThat(latestState().summary).isEqualTo(
            SyncProgressSummaryUiModel(
                percent = 25,
                batchProgress = SyncTransferBatchProgress(current = 2, total = 4),
                batchArrow = SyncTransferDirection.Upload,
                uploadSpeed = 2_000L,
                downloadSpeed = null,
            )
        )
    }

    @Test
    fun `test that uiState ignores store publishes that do not change the summary`() = runTest {
        val row = SyncTransferRow(
            entry = entry(tag = 1),
            mediaType = SyncMediaType.Image,
            optimisticPause = null,
        )
        storeFlow.value = store(active = listOf(row))

        underTest.uiState.test {
            advanceUntilIdle()
            assertThat(expectMostRecentItem().summary).isNotNull()
            clearInvocations(summaryMapper)

            storeFlow.value = store(
                active = listOf(row.copy(entry = row.entry.copy(transferredBytes = 900L))),
            )
            runCurrent()

            expectNoEvents()
            verifyNoInteractions(summaryMapper)
        }
    }

    @Test
    fun `test that uiState drops the batch pill once the batch resets`() = runTest {
        storeFlow.value = store(counts = counts(lifetimeUp = 3 to 1, batchUp = 3 to 1))

        underTest.uiState.test {
            advanceUntilIdle()
            assertThat(expectMostRecentItem().summary?.batchProgress)
                .isEqualTo(SyncTransferBatchProgress(current = 3, total = 3))

            storeFlow.value = store(counts = SyncTransferCounts.Empty)
            advanceUntilIdle()

            assertThat(expectMostRecentItem().summary?.batchProgress).isNull()
        }
    }

    @Test
    fun `test that uiState exposes the summary once the store is seeded`() = runTest {
        storeFlow.value = store(isSeeded = false)

        underTest.uiState.test {
            advanceUntilIdle()
            assertThat(expectMostRecentItem().summary).isNull()

            storeFlow.value = store()
            advanceUntilIdle()

            assertThat(expectMostRecentItem().summary).isNotNull()
        }
    }

    @Test
    fun `test that uiState moves the batch arrow to the newest completed direction`() = runTest {
        val upload = completed(tag = 1, direction = SyncTransferDirection.Upload)
        storeFlow.value = store(completed = listOf(upload))

        underTest.uiState.test {
            advanceUntilIdle()
            assertThat(expectMostRecentItem().summary?.batchArrow)
                .isEqualTo(SyncTransferDirection.Upload)

            storeFlow.value = store(
                completed = listOf(completed(tag = 2, direction = SyncTransferDirection.Download), upload),
            )
            advanceUntilIdle()

            assertThat(expectMostRecentItem().summary?.batchArrow)
                .isEqualTo(SyncTransferDirection.Download)
        }
    }

    private suspend fun TestScope.latestState(): SyncProgressUiState {
        var state: SyncProgressUiState? = null
        underTest.uiState.test {
            advanceUntilIdle()
            state = expectMostRecentItem()
            cancelAndIgnoreRemainingEvents()
        }
        return checkNotNull(state)
    }
}
