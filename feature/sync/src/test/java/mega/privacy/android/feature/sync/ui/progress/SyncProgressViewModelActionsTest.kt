package mega.privacy.android.feature.sync.ui.progress

import android.util.Log
import app.cash.turbine.Event
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseToggle
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilterCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.domain.usecase.progress.ClearAllCompletedSyncTransfersUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.ClearCompletedSyncTransferUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.ClearVisibleCompletedSyncTransfersUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncPauseToggleUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressBlockersUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncTransferListUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.PauseSyncTransferUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.PauseAllSyncsUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.ResumeAllSyncsUseCase
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressFilteredItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressUiState
import mega.privacy.android.feature.sync.ui.progress.SyncProgressViewModel.Companion.TOGGLE_SETTLE_TIMEOUT
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class SyncProgressViewModelActionsTest {

    private lateinit var underTest: SyncProgressViewModel

    private lateinit var statusFlow: MutableStateFlow<SyncProgressStatus>
    private lateinit var blockersFlow: MutableStateFlow<SyncProgressBlockers>
    private lateinit var pendingFlow: MutableSharedFlow<SyncTransferList>
    private lateinit var completedFlow: MutableSharedFlow<SyncTransferList>
    private lateinit var uploadsFlow: MutableSharedFlow<SyncTransferList>
    private lateinit var downloadsFlow: MutableSharedFlow<SyncTransferList>
    private lateinit var imagesFlow: MutableSharedFlow<SyncTransferList>
    private lateinit var pauseToggleFlow: MutableStateFlow<SyncPauseToggle>

    private lateinit var monitorSyncTransferListUseCase: MonitorSyncTransferListUseCase
    private lateinit var monitorSyncPauseToggleUseCase: MonitorSyncPauseToggleUseCase
    private lateinit var pauseAllSyncsUseCase: PauseAllSyncsUseCase
    private lateinit var resumeAllSyncsUseCase: ResumeAllSyncsUseCase
    private lateinit var pauseSyncTransferUseCase: PauseSyncTransferUseCase
    private lateinit var clearCompletedSyncTransferUseCase: ClearCompletedSyncTransferUseCase
    private lateinit var clearAllCompletedSyncTransfersUseCase: ClearAllCompletedSyncTransfersUseCase
    private lateinit var clearVisibleCompletedSyncTransfersUseCase: ClearVisibleCompletedSyncTransfersUseCase

    private val timberTree = RecordingTree()

    private val imagesFilter = SyncTransferFilter.Media(SyncMediaType.Image)
    private val uploadsFilter = SyncTransferFilter.Direction(SyncTransferDirection.Upload)
    private val downloadsFilter = SyncTransferFilter.Direction(SyncTransferDirection.Download)

    @AfterEach
    fun tearDown() {
        Timber.uproot(timberTree)
    }

    @BeforeEach
    fun setUp() {
        Timber.plant(timberTree)
        statusFlow = MutableStateFlow(status(phase = SyncProgressPhase.UpToDate))
        blockersFlow = MutableStateFlow(blockers())
        pendingFlow = MutableSharedFlow(replay = 1)
        completedFlow = MutableSharedFlow(replay = 1)
        uploadsFlow = MutableSharedFlow(replay = 1)
        downloadsFlow = MutableSharedFlow(replay = 1)
        imagesFlow = MutableSharedFlow(replay = 1)
        pauseToggleFlow = MutableStateFlow(SyncPauseToggle.PauseAll)
        monitorSyncTransferListUseCase = mock {
            on { invoke(any(), any()) } doReturn emptyFlow()
            on { invoke(eq(SyncTransferFilter.Pending), any()) } doReturn pendingFlow
            on { invoke(eq(SyncTransferFilter.Completed), any()) } doReturn completedFlow
            on { invoke(eq(uploadsFilter), any()) } doReturn uploadsFlow
            on { invoke(eq(downloadsFilter), any()) } doReturn downloadsFlow
            on { invoke(eq(imagesFilter), any()) } doReturn imagesFlow
        }
        monitorSyncPauseToggleUseCase = mock {
            on { invoke() } doReturn pauseToggleFlow
        }
        pauseAllSyncsUseCase = mock {
            on { invoke() } doReturn 0
        }
        resumeAllSyncsUseCase = mock {
            on { invoke() } doReturn 0
        }
        pauseSyncTransferUseCase = mock {
            on { invoke(any(), any()) } doReturn true
        }
        clearCompletedSyncTransferUseCase = mock()
        clearAllCompletedSyncTransfersUseCase = mock()
        clearVisibleCompletedSyncTransfersUseCase = mock()
        underTest = createSyncProgressViewModel(
            monitorSyncProgressStatusUseCase = mock<MonitorSyncProgressStatusUseCase> {
                on { invoke() } doReturn statusFlow
            },
            monitorSyncTransferListUseCase = monitorSyncTransferListUseCase,
            monitorSyncProgressBlockersUseCase = mock<MonitorSyncProgressBlockersUseCase> {
                on { invoke() } doReturn blockersFlow
            },
            monitorSyncPauseToggleUseCase = monitorSyncPauseToggleUseCase,
            pauseAllSyncsUseCase = pauseAllSyncsUseCase,
            resumeAllSyncsUseCase = resumeAllSyncsUseCase,
            pauseSyncTransferUseCase = pauseSyncTransferUseCase,
            clearCompletedSyncTransferUseCase = clearCompletedSyncTransferUseCase,
            clearAllCompletedSyncTransfersUseCase = clearAllCompletedSyncTransfersUseCase,
            clearVisibleCompletedSyncTransfersUseCase = clearVisibleCompletedSyncTransfersUseCase,
        )
    }

    @Test
    fun `test that uiState starts on the active tab with the pending projection`() = runTest {
        underTest.uiState.test {
            assertThat(expectMostRecentItem().selectedTab).isEqualTo(SyncProgressTab.Active)
            verify(monitorSyncTransferListUseCase).invoke(eq(SyncTransferFilter.Pending), any())
        }
    }

    @Test
    fun `test that onTabSelected shows the downloads rows on the downloads tab`() = runTest {
        underTest.uiState.test {
            pendingFlow.emit(list(listOf(active(entry(tag = 3)))))

            underTest.onTabSelected(SyncProgressTab.Downloads)
            downloadsFlow.emit(list(listOf(active(entry(tag = 7, direction = SyncTransferDirection.Download)))))
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.selectedTab).isEqualTo(SyncProgressTab.Downloads)
            assertThat(state.rows().map { it.tag }).containsExactly(7)
        }
    }

    @Test
    fun `test that a pending tab shows loading until its projection arrives`() = runTest {
        underTest.uiState.test {
            pendingFlow.emit(list(listOf(active(entry(tag = 3)))))
            runCurrent()
            assertThat(expectMostRecentItem().rows().map { it.tag }).containsExactly(3)

            underTest.onTabSelected(SyncProgressTab.Uploads)
            runCurrent()

            val bodies = cancelAndConsumeRemainingStates().map { it.activeBody }
            assertThat(bodies.last()).isEqualTo(SyncProgressBody.Loading)
            assertThat(bodies.filterIsInstance<SyncProgressBody.Transfers>()).isEmpty()
        }
    }

    @Test
    fun `test that the completed tab uses the pending projection`() = runTest {
        underTest.uiState.test {
            underTest.onTabSelected(SyncProgressTab.Uploads)
            runCurrent()
            assertThat(uploadsFlow.subscriptionCount.value).isEqualTo(1)

            underTest.onTabSelected(SyncProgressTab.Completed)
            runCurrent()

            assertThat(expectMostRecentItem().selectedTab).isEqualTo(SyncProgressTab.Completed)
            assertThat(uploadsFlow.subscriptionCount.value).isEqualTo(0)
            verify(monitorSyncTransferListUseCase, times(2)).invoke(eq(SyncTransferFilter.Pending), any())
        }
    }

    @Test
    fun `test that switching between the active and completed tabs keeps one pending projection`() =
        runTest {
            underTest.uiState.test {
                underTest.onTabSelected(SyncProgressTab.Completed)
                runCurrent()
                underTest.onTabSelected(SyncProgressTab.Active)
                runCurrent()

                verify(monitorSyncTransferListUseCase, times(1))
                    .invoke(eq(SyncTransferFilter.Pending), any())
                assertThat(pendingFlow.subscriptionCount.value).isEqualTo(1)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that switching tabs stops the previous pending projection`() = runTest {
        underTest.uiState.test {
            assertThat(pendingFlow.subscriptionCount.value).isEqualTo(1)

            underTest.onTabSelected(SyncProgressTab.Downloads)
            runCurrent()

            assertThat(pendingFlow.subscriptionCount.value).isEqualTo(0)
            assertThat(downloadsFlow.subscriptionCount.value).isEqualTo(1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the uploads tab shows no more waiting footer`() = runTest {
        underTest.uiState.test {
            statusFlow.value = status(pending = 250)

            underTest.onTabSelected(SyncProgressTab.Uploads)
            uploadsFlow.emit(list((1..5).map { active(entry(tag = it)) }))
            runCurrent()

            val items = (expectMostRecentItem().activeBody as SyncProgressBody.Transfers).items
            assertThat(items).hasSize(5)
            assertThat(items.filterIsInstance<SyncActiveListItem.MoreWaiting>()).isEmpty()
        }
    }

    @Test
    fun `test that onFilterChanged exposes mapped filtered rows and counts`() = runTest {
        underTest.uiState.test {
            val pendingCounts = counts(pending = 13)
            pendingFlow.emit(list(listOf(active(entry(tag = 3))), counts = pendingCounts))

            underTest.onFilterChanged(imagesFilter)
            imagesFlow.emit(
                list(
                    items = listOf(active(entry(tag = 8)), finished(entry(tag = 2))),
                    totalCount = 2,
                    counts = counts(pending = 1),
                )
            )
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.filter).isEqualTo(imagesFilter)
            val filteredBody = checkNotNull(state.filteredBody)
            val items = filteredBody.items
            assertThat(items).hasSize(2)
            assertThat((items[0] as SyncProgressFilteredItem.Active).model.tag).isEqualTo(8)
            assertThat((items[1] as SyncProgressFilteredItem.Completed).model.tag).isEqualTo(2)
            assertThat(filteredBody.totalCount).isEqualTo(2)
            assertThat(state.filterCounts).isEqualTo(pendingCounts)
        }
    }

    @Test
    fun `test that onFilterChanged with null clears the filtered body`() = runTest {
        underTest.uiState.test {
            underTest.onFilterChanged(imagesFilter)
            imagesFlow.emit(list(listOf(active(entry(tag = 8)))))
            runCurrent()
            assertThat(expectMostRecentItem().filteredBody).isNotNull()

            underTest.onFilterChanged(null)
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.filter).isNull()
            assertThat(state.filteredBody).isNull()
            assertThat(imagesFlow.subscriptionCount.value).isEqualTo(0)
        }
    }

    @Test
    fun `test that a filter shows no rows of the previous filter`() = runTest {
        underTest.uiState.test {
            underTest.onFilterChanged(imagesFilter)
            imagesFlow.emit(list(listOf(active(entry(tag = 8)))))
            runCurrent()
            assertThat(expectMostRecentItem().filteredBody).isNotNull()

            val search = SyncTransferFilter.Search("cat")
            underTest.onFilterChanged(search)
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.filteredBody).isNull()
            assertThat(state.filter).isEqualTo(search)
        }
    }

    @Test
    fun `test that pauseToggle follows the monitored toggle`() = runTest {
        underTest.uiState.test {
            pauseToggleFlow.value = SyncPauseToggle.ResumeAll
            runCurrent()
            assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.ResumeAll)

            pauseToggleFlow.value = SyncPauseToggle.PauseAll
            runCurrent()
            assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.PauseAll)
        }
    }

    @Test
    fun `test that pauseToggle is pause all until the sync activity is seeded`() = runTest {
        monitorSyncPauseToggleUseCase.stub {
            on { invoke() } doReturn MutableSharedFlow()
        }
        pendingFlow.emit(list(listOf(active(entry(tag = 3)))))

        underTest.uiState.test {
            val state = expectMostRecentItem()
            assertThat(state.activeBody).isInstanceOf(SyncProgressBody.Transfers::class.java)
            assertThat(state.pauseToggle).isEqualTo(SyncPauseToggle.PauseAll)
        }
    }

    @Test
    fun `test that pauseToggle is the same on every tab`() = runTest {
        underTest.uiState.test {
            pauseToggleFlow.value = SyncPauseToggle.ResumeAll

            SyncProgressTab.entries.forEach { tab ->
                underTest.onTabSelected(tab)
                runCurrent()

                val state = expectMostRecentItem()
                assertThat(state.selectedTab).isEqualTo(tab)
                assertThat(state.pauseToggle).isEqualTo(SyncPauseToggle.ResumeAll)
            }
        }
    }

    @Test
    fun `test that pauseToggle shows pause all with no rows`() = runTest {
        pendingFlow.emit(list())
        completedFlow.emit(list())

        underTest.uiState.test {
            assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.PauseAll)
        }
    }

    @Test
    fun `test that pauseToggle shows resume all with no rows when every sync is paused by the user`() =
        runTest {
            pendingFlow.emit(list())
            completedFlow.emit(list())
            pauseToggleFlow.value = SyncPauseToggle.ResumeAll

            underTest.uiState.test {
                val state = expectMostRecentItem()
                assertThat(state.activeBody).isNotInstanceOf(SyncProgressBody.Transfers::class.java)
                assertThat(state.pauseToggle).isEqualTo(SyncPauseToggle.ResumeAll)
            }
        }

    @Test
    fun `test that onPauseToggle pauses all syncs when pause all is shown`() = runTest {
        underTest.uiState.test {
            underTest.onPauseToggle()
            runCurrent()

            verify(pauseAllSyncsUseCase).invoke()
            verify(resumeAllSyncsUseCase, never()).invoke()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPauseToggle resumes all syncs when resume all is shown`() = runTest {
        pauseToggleFlow.value = SyncPauseToggle.ResumeAll

        underTest.uiState.test {
            underTest.onPauseToggle()
            runCurrent()

            verify(resumeAllSyncsUseCase).invoke()
            verify(pauseAllSyncsUseCase, never()).invoke()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that pauseToggle shows the target until the monitored toggle agrees`() = runTest {
        pauseAllSyncsUseCase.stub { on { invoke() } doReturn 3 }

        underTest.uiState.test {
            assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.PauseAll)

            underTest.onPauseToggle()
            runCurrent()
            assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.ResumeAll)
            advanceTimeBy(1_237)
            expectNoEvents()

            pauseToggleFlow.value = SyncPauseToggle.ResumeAll
            runCurrent()

            expectNoEvents()
        }
    }

    @Test
    fun `test that pauseToggle shows the target while the monitored toggle still reads resume all after resume all`() =
        runTest {
            pauseToggleFlow.value = SyncPauseToggle.ResumeAll
            resumeAllSyncsUseCase.stub { on { invoke() } doReturn 1 }

            underTest.uiState.test {
                assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.ResumeAll)

                underTest.onPauseToggle()
                runCurrent()
                assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.PauseAll)
                advanceTimeBy(2)
                expectNoEvents()

                pauseToggleFlow.value = SyncPauseToggle.PauseAll
                runCurrent()

                expectNoEvents()
            }
        }

    @Test
    fun `test that pauseToggle returns to the monitored toggle after the settle timeout`() =
        runTest {
            pauseAllSyncsUseCase.stub { on { invoke() } doReturn 3 }

            underTest.uiState.test {
                underTest.onPauseToggle()
                runCurrent()
                assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.ResumeAll)
                advanceTimeBy(TOGGLE_SETTLE_TIMEOUT.inWholeMilliseconds - 13)
                expectNoEvents()

                advanceTimeBy(14)
                runCurrent()

                assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.PauseAll)
            }
        }

    @Test
    fun `test that pauseToggle returns at once when no sync was affected`() = runTest {
        underTest.uiState.test {
            underTest.onPauseToggle()
            runCurrent()

            verify(pauseAllSyncsUseCase).invoke()
            assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.PauseAll)
        }
    }

    @Test
    fun `test that pauseToggle returns to the monitored toggle when the use case fails`() =
        runTest {
            pauseToggleFlow.value = SyncPauseToggle.ResumeAll
            resumeAllSyncsUseCase.stub {
                on { invoke() } doSuspendableAnswer {
                    delay(7)
                    throw megaException()
                }
            }

            underTest.uiState.test {
                underTest.onPauseToggle()
                runCurrent()
                assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.PauseAll)

                advanceTimeBy(8)
                runCurrent()

                assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.ResumeAll)
            }
        }

    @Test
    fun `test that onPauseToggle is ignored while a toggle is in progress`() = runTest {
        val result = CompletableDeferred<Int>()
        pauseAllSyncsUseCase.stub { on { invoke() } doSuspendableAnswer { result.await() } }

        underTest.uiState.test {
            underTest.onPauseToggle()
            runCurrent()
            underTest.onPauseToggle()
            runCurrent()

            verify(pauseAllSyncsUseCase, times(1)).invoke()
            verify(resumeAllSyncsUseCase, never()).invoke()

            result.complete(0)
            runCurrent()
            underTest.onPauseToggle()
            runCurrent()

            verify(pauseAllSyncsUseCase, times(2)).invoke()
            verify(resumeAllSyncsUseCase, never()).invoke()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPauseToggle acts while offline`() = runTest {
        blockersFlow.value = blockers(isOffline = true)

        underTest.uiState.test {
            underTest.onPauseToggle()
            runCurrent()

            verify(pauseAllSyncsUseCase).invoke()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPauseToggle acts the same on the completed tab`() = runTest {
        underTest.uiState.test {
            underTest.onTabSelected(SyncProgressTab.Completed)
            runCurrent()

            underTest.onPauseToggle()
            runCurrent()

            verify(pauseAllSyncsUseCase).invoke()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPauseToggle never pauses a row by tag`() = runTest {
        pendingFlow.emit(list(listOf(active(entry(tag = 4)), active(entry(tag = 5)))))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().rows()).hasSize(2)

            underTest.onPauseToggle()
            runCurrent()

            verifyNoInteractions(pauseSyncTransferUseCase)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPauseOrResumeTransfer pauses a transferring row`() = runTest {
        pendingFlow.emit(list(listOf(active(entry(tag = 4, state = TransferState.STATE_ACTIVE)))))

        underTest.uiState.test {
            val row = expectMostRecentItem().rows().single()
            assertThat(row.status).isEqualTo(SyncTransferStatus.Transferring)
            assertThat(row.isOwnPause).isFalse()

            underTest.onPauseOrResumeTransfer(4)
            runCurrent()

            verify(pauseSyncTransferUseCase).invoke(4, true)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPauseOrResumeTransfer resumes a row paused by its own pause`() = runTest {
        pendingFlow.emit(list(listOf(active(entry(tag = 4, state = TransferState.STATE_PAUSED)))))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().rows().single().isOwnPause).isTrue()

            underTest.onPauseOrResumeTransfer(4)
            runCurrent()

            verify(pauseSyncTransferUseCase).invoke(4, false)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPauseOrResumeTransfer toggles only the own pause under the app wide pause`() =
        runTest {
            blockersFlow.value = blockers(areTransfersPaused = true)
            pendingFlow.emit(list(listOf(active(entry(tag = 4, state = TransferState.STATE_QUEUED, transferredBytes = 0L)))))

            underTest.uiState.test {
                val row = expectMostRecentItem().rows().single()
                assertThat(row.status).isEqualTo(SyncTransferStatus.PausedInQueue)
                assertThat(row.isOwnPause).isFalse()

                underTest.onPauseOrResumeTransfer(4)
                runCurrent()

                verify(pauseSyncTransferUseCase).invoke(4, true)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onPauseOrResumeTransfer does nothing offline`() = runTest {
        blockersFlow.value = blockers(isOffline = true)
        pendingFlow.emit(list(listOf(active(entry(tag = 4)))))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().rows()).hasSize(1)

            underTest.onPauseOrResumeTransfer(4)
            runCurrent()

            verify(pauseSyncTransferUseCase, never()).invoke(any(), any())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPauseOrResumeTransfer does nothing for a tag that is not shown`() = runTest {
        pendingFlow.emit(list(listOf(active(entry(tag = 4)))))

        underTest.uiState.test {
            underTest.onPauseOrResumeTransfer(99)
            runCurrent()

            verify(pauseSyncTransferUseCase, never()).invoke(any(), any())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPauseOrResumeTransfer finds a row of the filtered body`() = runTest {
        pendingFlow.emit(list())

        underTest.uiState.test {
            underTest.onFilterChanged(imagesFilter)
            imagesFlow.emit(list(listOf(active(entry(tag = 8)))))
            runCurrent()

            underTest.onPauseOrResumeTransfer(8)
            runCurrent()

            verify(pauseSyncTransferUseCase).invoke(8, true)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onClearCompletedTransfer clears that row`() = runTest {
        underTest.uiState.test {
            underTest.onClearCompletedTransfer(3)
            runCurrent()

            verify(clearCompletedSyncTransferUseCase).invoke(3)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onClearAllCompletedTransfers clears the completed rows`() = runTest {
        underTest.uiState.test {
            underTest.onClearAllCompletedTransfers()
            runCurrent()

            verify(clearAllCompletedSyncTransfersUseCase).invoke()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onClearVisibleCompleted clears the completed rows of the filter`() = runTest {
        val videos = SyncTransferFilter.Media(SyncMediaType.Video)

        underTest.uiState.test {
            underTest.onFilterChanged(videos)
            runCurrent()

            underTest.onClearVisibleCompleted()
            runCurrent()

            verify(clearVisibleCompletedSyncTransfersUseCase).invoke(videos)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onClearVisibleCompleted does nothing without a filter`() = runTest {
        underTest.uiState.test {
            underTest.onClearVisibleCompleted()
            runCurrent()

            verifyNoInteractions(clearVisibleCompletedSyncTransfersUseCase)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that a failing action keeps the ui state`() = runTest {
        clearAllCompletedSyncTransfersUseCase.stub {
            on { invoke() } doThrow megaException()
        }
        pendingFlow.emit(list(listOf(active(entry(tag = 4)))))
        completedFlow.emit(list(listOf(finished(entry(tag = 2)))))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().rows()).hasSize(1)

            underTest.onClearAllCompletedTransfers()
            runCurrent()

            verify(clearAllCompletedSyncTransfersUseCase).invoke()
            expectNoEvents()
        }
    }

    @Test
    fun `test that pauseToggle never flips back when the settle wait sees the settled value first`() =
        runTest {
            val screenToggleFlow = MutableStateFlow(SyncPauseToggle.PauseAll)
            val waitToggleFlow = MutableStateFlow(SyncPauseToggle.PauseAll)
            monitorSyncPauseToggleUseCase.stub {
                on { invoke() }.doReturn(screenToggleFlow, waitToggleFlow)
            }
            pauseAllSyncsUseCase.stub { on { invoke() } doReturn 3 }

            underTest.uiState.test {
                assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.PauseAll)

                underTest.onPauseToggle()
                runCurrent()
                waitToggleFlow.value = SyncPauseToggle.ResumeAll
                runCurrent()
                screenToggleFlow.value = SyncPauseToggle.ResumeAll
                runCurrent()

                assertThat(cancelAndConsumeRemainingStates().map { it.pauseToggle })
                    .containsExactly(SyncPauseToggle.ResumeAll)
            }
        }

    @Test
    fun `test that pauseToggle returns to the monitored toggle when the toggle is cancelled`() =
        runTest {
            pauseAllSyncsUseCase.stub {
                on { invoke() } doSuspendableAnswer {
                    delay(11)
                    throw CancellationException("The screen was left")
                }
            }

            underTest.uiState.test {
                underTest.onPauseToggle()
                runCurrent()
                assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.ResumeAll)

                advanceTimeBy(12)
                runCurrent()

                assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.PauseAll)
            }
        }

    @Test
    fun `test that onPauseToggle acts on the shown value before the sync activity is seeded`() =
        runTest {
            monitorSyncPauseToggleUseCase.stub {
                on { invoke() } doReturn MutableSharedFlow()
            }

            underTest.uiState.test {
                assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.PauseAll)

                underTest.onPauseToggle()
                runCurrent()

                verify(pauseAllSyncsUseCase).invoke()
                verify(resumeAllSyncsUseCase, never()).invoke()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onPauseToggle is ignored during the settle wait`() = runTest {
        pauseAllSyncsUseCase.stub { on { invoke() } doReturn 3 }

        underTest.uiState.test {
            underTest.onPauseToggle()
            runCurrent()
            advanceTimeBy(1_013)
            assertThat(expectMostRecentItem().pauseToggle).isEqualTo(SyncPauseToggle.ResumeAll)
            underTest.onPauseToggle()
            runCurrent()

            verify(pauseAllSyncsUseCase, times(1)).invoke()
            verify(resumeAllSyncsUseCase, never()).invoke()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPauseOrResumeTransfer logs a failing request and keeps the ui state`() = runTest {
        val failure = megaException()
        pauseSyncTransferUseCase.stub { on { invoke(any(), any()) } doThrow failure }
        pendingFlow.emit(list(listOf(active(entry(tag = 4)))))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().rows()).hasSize(1)

            underTest.onPauseOrResumeTransfer(4)
            runCurrent()
            underTest.onPauseOrResumeTransfer(4)
            runCurrent()

            verify(pauseSyncTransferUseCase, times(2)).invoke(4, true)
            assertThat(timberTree.logs.filter { it.priority == Log.ERROR }.map { it.throwable })
                .containsExactly(failure, failure)
            expectNoEvents()
        }
    }

    @Test
    fun `test that onPauseOrResumeTransfer logs a request that was not applied`() = runTest {
        pauseSyncTransferUseCase.stub { on { invoke(any(), any()) } doReturn false }
        pendingFlow.emit(list(listOf(active(entry(tag = 4)))))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().rows()).hasSize(1)

            underTest.onPauseOrResumeTransfer(4)
            runCurrent()

            verify(pauseSyncTransferUseCase).invoke(4, true)
            assertThat(timberTree.logs.map { it.priority }).containsExactly(Log.DEBUG)
            expectNoEvents()
        }
    }

    @Test
    fun `test that the row state of the shown tab wins for a row in both lists`() = runTest {
        pendingFlow.emit(list(listOf(active(entry(tag = 4, state = TransferState.STATE_ACTIVE)))))

        underTest.uiState.test {
            underTest.onFilterChanged(imagesFilter)
            imagesFlow.emit(list(listOf(active(entry(tag = 4, state = TransferState.STATE_PAUSED)))))
            runCurrent()

            val row = expectMostRecentItem().rows().single()
            assertThat(row.status).isEqualTo(SyncTransferStatus.Transferring)
            assertThat(row.isOwnPause).isFalse()
        }
    }

    @Test
    fun `test that a search shows no filtered body while the store is not seeded`() = runTest {
        val search = SyncTransferFilter.Search("cat")
        val searchFlow = MutableSharedFlow<SyncTransferList>(replay = 1)
        monitorSyncTransferListUseCase.stub {
            on { invoke(eq(search), any()) } doReturn searchFlow
        }

        underTest.uiState.test {
            underTest.onFilterChanged(search)
            searchFlow.emit(list(listOf(active(entry(tag = 8))), isSeeded = false))
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.filter).isEqualTo(search)
            assertThat(state.filteredBody).isNull()
        }
    }

    @Test
    fun `test that onFilterChanged ignores a tab filter`() = runTest {
        underTest.uiState.test {
            underTest.onFilterChanged(imagesFilter)
            runCurrent()

            listOf(SyncTransferFilter.Pending, downloadsFilter, SyncTransferFilter.Completed).forEach {
                underTest.onFilterChanged(it)
                runCurrent()
            }

            assertThat(expectMostRecentItem().filter).isEqualTo(imagesFilter)
            verify(monitorSyncTransferListUseCase, times(1)).invoke(eq(SyncTransferFilter.Pending), any())
            verify(monitorSyncTransferListUseCase, times(1)).invoke(eq(SyncTransferFilter.Completed), any())
            assertThat(downloadsFlow.subscriptionCount.value).isEqualTo(0)
        }
    }

    private suspend fun ReceiveTurbine<SyncProgressUiState>.cancelAndConsumeRemainingStates(): List<SyncProgressUiState> =
        cancelAndConsumeRemainingEvents()
            .filterIsInstance<Event.Item<SyncProgressUiState>>()
            .map { it.value }

    private class RecordingTree : Timber.Tree() {
        val logs = mutableListOf<LogLine>()

        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
            logs += LogLine(priority, t)
        }
    }

    private data class LogLine(val priority: Int, val throwable: Throwable?)

    private fun megaException() = MegaException(errorCode = -9, errorString = "Not found")

    private fun counts(pending: Int) = SyncTransferFilterCounts(
        pending = pending,
        pendingUploads = pending,
        pendingDownloads = 0,
        completed = 1,
        byMediaType = persistentMapOf(SyncMediaType.Image to 1),
        searchUploads = 0,
        searchDownloads = 0,
    )

    private fun SyncProgressUiState.rows(): List<SyncActiveTransferUiModel> =
        (activeBody as SyncProgressBody.Transfers).items
            .filterIsInstance<SyncActiveListItem.Row>()
            .map { it.model }
}
