package mega.privacy.android.feature.sync.ui.progress.item

import android.util.Log
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.usecase.progress.ClearCompletedSyncTransferUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.ClearSyncCompletedTransfersOfSyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncItemTransferListUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncRunSnapshotUseCase
import mega.privacy.android.feature.sync.domain.usecase.solvedissue.ClearSolvedIssueByIdUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.PauseSyncByUserUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.ResumeSyncByUserUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorUserPausedSyncIdsUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.SetSyncByWiFiUseCase
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssueTarget
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressTab
import mega.privacy.android.feature.sync.ui.progress.entry
import mega.privacy.android.feature.sync.ui.progress.finished
import mega.privacy.android.feature.sync.ui.progress.item.SyncItemProgressViewModel.Companion.CLOSE_GRACE
import mega.privacy.android.feature.sync.ui.progress.list
import mega.privacy.android.feature.sync.ui.progress.TOGGLE_SETTLE_TIMEOUT
import mega.privacy.android.feature.sync.ui.progress.TOGGLE_TAP_GUARD
import mega.privacy.android.feature.sync.ui.progress.status
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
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

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class SyncItemProgressViewModelActionsTest {

    private lateinit var underTest: SyncItemProgressViewModel

    private lateinit var statusFlow: MutableStateFlow<SyncProgressStatus>
    private lateinit var pendingFlow: MutableSharedFlow<SyncTransferList>
    private lateinit var completedFlow: MutableSharedFlow<SyncTransferList>
    private lateinit var runSnapshotFlow: MutableStateFlow<SyncRunSnapshot>
    private lateinit var userPausedIdsFlow: MutableStateFlow<Set<Long>>

    private lateinit var monitorSyncItemTransferListUseCase: MonitorSyncItemTransferListUseCase
    private lateinit var pauseSyncByUserUseCase: PauseSyncByUserUseCase
    private lateinit var resumeSyncByUserUseCase: ResumeSyncByUserUseCase
    private lateinit var clearSyncCompletedTransfersOfSyncUseCase: ClearSyncCompletedTransfersOfSyncUseCase
    private lateinit var clearCompletedSyncTransferUseCase: ClearCompletedSyncTransferUseCase
    private lateinit var clearSolvedIssueByIdUseCase: ClearSolvedIssueByIdUseCase
    private lateinit var setSyncByWiFiUseCase: SetSyncByWiFiUseCase

    private val timberTree = RecordingTree()

    @BeforeEach
    fun setUp() {
        Timber.plant(timberTree)
        statusFlow = MutableStateFlow(status(phase = SyncProgressPhase.UpToDate))
        pendingFlow = MutableSharedFlow(replay = 1)
        completedFlow = MutableSharedFlow(replay = 1)
        runSnapshotFlow = MutableStateFlow(runSnapshot(syncWorkState(SYNC_ID, SyncRunState.Running)))
        userPausedIdsFlow = MutableStateFlow(emptySet())
        monitorSyncItemTransferListUseCase = mock {
            on { invoke(eq(SYNC_ID), eq(SyncTransferFilter.Pending), any()) } doReturn pendingFlow
            on { invoke(eq(SYNC_ID), eq(SyncTransferFilter.Completed), any()) } doReturn completedFlow
        }
        pauseSyncByUserUseCase = mock {
            onBlocking { invoke(any()) } doReturn true
        }
        resumeSyncByUserUseCase = mock {
            onBlocking { invoke(any()) } doReturn true
        }
        clearSyncCompletedTransfersOfSyncUseCase = mock()
        clearCompletedSyncTransferUseCase = mock()
        clearSolvedIssueByIdUseCase = mock()
        setSyncByWiFiUseCase = mock()
        underTest = createSyncItemProgressViewModel(
            monitorSyncProgressStatusUseCase = mock<MonitorSyncProgressStatusUseCase> {
                on { invoke(anyOrNull()) } doReturn statusFlow
            },
            monitorSyncItemTransferListUseCase = monitorSyncItemTransferListUseCase,
            monitorSyncRunSnapshotUseCase = mock<MonitorSyncRunSnapshotUseCase> {
                on { invoke() } doReturn runSnapshotFlow
            },
            monitorUserPausedSyncIdsUseCase = mock<MonitorUserPausedSyncIdsUseCase> {
                on { invoke() } doReturn userPausedIdsFlow
            },
            pauseSyncByUserUseCase = pauseSyncByUserUseCase,
            resumeSyncByUserUseCase = resumeSyncByUserUseCase,
            clearSyncCompletedTransfersOfSyncUseCase = clearSyncCompletedTransfersOfSyncUseCase,
            clearCompletedSyncTransferUseCase = clearCompletedSyncTransferUseCase,
            clearSolvedIssueByIdUseCase = clearSolvedIssueByIdUseCase,
            setSyncByWiFiUseCase = setSyncByWiFiUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        Timber.uproot(timberTree)
    }

    @Test
    fun `test that handleAction select tab sets the selected tab and keeps the three bodies`() = runTest {
        seedLists(completed = list(listOf(finished(entry(tag = 1), finishedAtMillis = NOW_MILLIS))))

        underTest.uiState.test {
            runCurrent()
            val before = expectMostRecentItem()

            underTest.handleAction(SyncItemProgressAction.SelectTab(SyncItemProgressTab.Completed))
            runCurrent()

            val after = expectMostRecentItem()
            assertThat(after.selectedTab).isEqualTo(SyncItemProgressTab.Completed)
            assertThat(after.activeBody).isEqualTo(before.activeBody)
            assertThat(after.completedBody).isEqualTo(before.completedBody)
            assertThat(after.issuesBody).isEqualTo(before.issuesBody)
            verify(monitorSyncItemTransferListUseCase, times(1))
                .invoke(eq(SYNC_ID), eq(SyncTransferFilter.Pending), any())
            verify(monitorSyncItemTransferListUseCase, times(1))
                .invoke(eq(SYNC_ID), eq(SyncTransferFilter.Completed), any())
        }
    }

    @Test
    fun `test that handleAction toggle pause pauses a running sync`() = runTest {
        underTest.uiState.test {
            runCurrent()

            underTest.handleAction(SyncItemProgressAction.TogglePause)
            runCurrent()

            verify(pauseSyncByUserUseCase).invoke(SYNC_ID)
            verify(resumeSyncByUserUseCase, never()).invoke(any())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that handleAction does not call pauseSyncByUserUseCase when its sync is stopped by an error`() =
        runTest {
            runSnapshotFlow.value = runSnapshot(
                syncWorkState(SYNC_ID, SyncRunState.Suspended, error = SyncError.REMOTE_NODE_MOVED_TO_RUBBISH),
            )
            statusFlow.value = status(phase = SyncProgressPhase.Error(SyncError.REMOTE_NODE_MOVED_TO_RUBBISH))

            underTest.uiState.test {
                runCurrent()

                underTest.handleAction(SyncItemProgressAction.TogglePause)
                runCurrent()

                verify(pauseSyncByUserUseCase, never()).invoke(any())
                verify(resumeSyncByUserUseCase, never()).invoke(any())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that handleAction toggle pause resumes a sync that the user paused`() = runTest {
        runSnapshotFlow.value = runSnapshot(syncWorkState(SYNC_ID, SyncRunState.Suspended))
        userPausedIdsFlow.value = setOf(SYNC_ID)
        statusFlow.value = status(phase = SyncProgressPhase.Paused(SyncPauseCause.User))

        underTest.uiState.test {
            runCurrent()

            underTest.handleAction(SyncItemProgressAction.TogglePause)
            runCurrent()

            verify(resumeSyncByUserUseCase).invoke(SYNC_ID)
            verify(pauseSyncByUserUseCase, never()).invoke(any())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that handleAction toggle pause pauses by the user a sync that a device condition paused`() =
        runTest {
            runSnapshotFlow.value = runSnapshot(syncWorkState(SYNC_ID, SyncRunState.Suspended))
            statusFlow.value = status(
                phase = SyncProgressPhase.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi)),
            )

            underTest.uiState.test {
                runCurrent()

                underTest.handleAction(SyncItemProgressAction.TogglePause)
                runCurrent()

                verify(pauseSyncByUserUseCase).invoke(SYNC_ID)
                verify(resumeSyncByUserUseCase, never()).invoke(any())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that handleAction toggle pause is ignored while the previous toggle runs`() = runTest {
        val gate = CompletableDeferred<Unit>()
        pauseSyncByUserUseCase.stub {
            onBlocking { invoke(any()) } doSuspendableAnswer {
                gate.await()
                true
            }
        }

        underTest.uiState.test {
            runCurrent()

            underTest.handleAction(SyncItemProgressAction.TogglePause)
            runCurrent()
            underTest.handleAction(SyncItemProgressAction.TogglePause)
            runCurrent()
            verify(pauseSyncByUserUseCase, times(1)).invoke(SYNC_ID)

            gate.complete(Unit)
            runCurrent()
            underTest.handleAction(SyncItemProgressAction.TogglePause)
            runCurrent()
            verify(pauseSyncByUserUseCase, times(1)).invoke(SYNC_ID)

            advanceTimeBy(TOGGLE_SETTLE_TIMEOUT.inWholeMilliseconds + 1)
            underTest.handleAction(SyncItemProgressAction.TogglePause)
            runCurrent()

            verify(pauseSyncByUserUseCase, times(2)).invoke(SYNC_ID)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that handleAction toggle pause shows the target action at once when the sync has not changed yet`() =
        runTest {
            underTest.uiState.test {
                runCurrent()
                assertThat(expectMostRecentItem().pauseAction).isEqualTo(SyncPauseAction.Pause)

                underTest.handleAction(SyncItemProgressAction.TogglePause)
                runCurrent()
                assertThat(expectMostRecentItem().pauseAction).isEqualTo(SyncPauseAction.Resume)

                advanceTimeBy(TOGGLE_SETTLE_TIMEOUT.inWholeMilliseconds - 13)
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that handleAction toggle pause shows the monitored action when the settle wait times out`() =
        runTest {
            underTest.uiState.test {
                runCurrent()

                underTest.handleAction(SyncItemProgressAction.TogglePause)
                runCurrent()
                assertThat(expectMostRecentItem().pauseAction).isEqualTo(SyncPauseAction.Resume)

                advanceTimeBy(TOGGLE_SETTLE_TIMEOUT.inWholeMilliseconds + 1)
                runCurrent()

                assertThat(expectMostRecentItem().pauseAction).isEqualTo(SyncPauseAction.Pause)
            }
        }

    @Test
    fun `test that handleAction toggle pause shows the monitored action at once when the request wrote nothing`() =
        runTest {
            pauseSyncByUserUseCase.stub { onBlocking { invoke(any()) } doReturn false }

            underTest.uiState.test {
                runCurrent()

                underTest.handleAction(SyncItemProgressAction.TogglePause)
                runCurrent()

                assertThat(expectMostRecentItem().pauseAction).isEqualTo(SyncPauseAction.Pause)
            }
        }

    @Test
    fun `test that handleAction toggle pause accepts the next tap once the sync reaches the target action`() =
        runTest {
            underTest.uiState.test {
                runCurrent()

                underTest.handleAction(SyncItemProgressAction.TogglePause)
                runCurrent()
                runSnapshotFlow.value = runSnapshot(syncWorkState(SYNC_ID, SyncRunState.Suspended))
                userPausedIdsFlow.value = setOf(SYNC_ID)
                runCurrent()
                assertThat(expectMostRecentItem().pauseAction).isEqualTo(SyncPauseAction.Resume)
                advanceTimeBy(TOGGLE_TAP_GUARD.inWholeMilliseconds)
                runCurrent()

                underTest.handleAction(SyncItemProgressAction.TogglePause)
                runCurrent()

                verify(resumeSyncByUserUseCase).invoke(SYNC_ID)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that handleAction toggle pause ignores a second tap within the tap guard when the sync settles at once`() =
        runTest {
            underTest.uiState.test {
                runCurrent()

                underTest.handleAction(SyncItemProgressAction.TogglePause)
                runCurrent()
                runSnapshotFlow.value = runSnapshot(syncWorkState(SYNC_ID, SyncRunState.Suspended))
                userPausedIdsFlow.value = setOf(SYNC_ID)
                runCurrent()
                advanceTimeBy(265)
                underTest.handleAction(SyncItemProgressAction.TogglePause)
                runCurrent()

                verify(pauseSyncByUserUseCase, times(1)).invoke(SYNC_ID)
                verifyNoInteractions(resumeSyncByUserUseCase)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that handleAction toggle pause accepts a tap after the tap guard`() =
        runTest {
            underTest.uiState.test {
                runCurrent()

                underTest.handleAction(SyncItemProgressAction.TogglePause)
                runCurrent()
                runSnapshotFlow.value = runSnapshot(syncWorkState(SYNC_ID, SyncRunState.Suspended))
                userPausedIdsFlow.value = setOf(SYNC_ID)
                runCurrent()
                advanceTimeBy(TOGGLE_TAP_GUARD.inWholeMilliseconds)
                runCurrent()
                underTest.handleAction(SyncItemProgressAction.TogglePause)
                runCurrent()

                verify(pauseSyncByUserUseCase, times(1)).invoke(SYNC_ID)
                verify(resumeSyncByUserUseCase, times(1)).invoke(SYNC_ID)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that handleAction toggle pause logs the failure and keeps the state`() = runTest {
        val failure = megaException()
        pauseSyncByUserUseCase.stub { onBlocking { invoke(any()) } doThrow failure }

        assertFailureLoggedAndStateKept(SyncItemProgressAction.TogglePause, failure)
    }

    @Test
    fun `test that handleAction toggle pause logs a request that wrote nothing`() = runTest {
        pauseSyncByUserUseCase.stub { onBlocking { invoke(any()) } doReturn false }

        underTest.uiState.test {
            runCurrent()
            expectMostRecentItem()

            underTest.handleAction(SyncItemProgressAction.TogglePause)
            runCurrent()

            assertThat(timberTree.logs.map { it.priority }).containsExactly(Log.DEBUG)
            expectNoEvents()
        }
    }

    @Test
    fun `test that handleAction clear completed clears through the use case with its sync id`() = runTest {
        underTest.uiState.test {
            runCurrent()

            underTest.handleAction(SyncItemProgressAction.ClearCompleted)
            runCurrent()

            verify(clearSyncCompletedTransfersOfSyncUseCase, times(1)).invoke(SYNC_ID)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that handleAction clear completed logs the failure and keeps the state`() = runTest {
        val failure = megaException()
        clearSyncCompletedTransfersOfSyncUseCase.stub { onBlocking { invoke(any()) } doThrow failure }

        assertFailureLoggedAndStateKept(SyncItemProgressAction.ClearCompleted, failure)
    }

    @Test
    fun `test that handleAction open issue raises the open issue event with its sync id and the issue id`() =
        runTest {
            underTest.uiState.test {
                runCurrent()

                underTest.handleAction(SyncItemProgressAction.OpenIssue("issue-3"))
                runCurrent()

                assertThat(expectMostRecentItem().openIssueEvent)
                    .isEqualTo(triggered(SyncItemIssueTarget(SYNC_ID, "issue-3")))
                verifyNoInteractions(
                    pauseSyncByUserUseCase,
                    resumeSyncByUserUseCase,
                    clearSyncCompletedTransfersOfSyncUseCase,
                )
            }
        }

    @Test
    fun `test that handleAction open issue event consumed resets the open issue event`() = runTest {
        underTest.uiState.test {
            runCurrent()
            underTest.handleAction(SyncItemProgressAction.OpenIssue("issue-3"))
            runCurrent()
            assertThat(expectMostRecentItem().openIssueEvent)
                .isEqualTo(triggered(SyncItemIssueTarget(SYNC_ID, "issue-3")))

            underTest.handleAction(SyncItemProgressAction.OpenIssueEventConsumed)
            runCurrent()

            assertThat(expectMostRecentItem().openIssueEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that handleAction open settings raises the open settings event with its sync id`() = runTest {
        underTest.uiState.test {
            runCurrent()

            underTest.handleAction(SyncItemProgressAction.OpenSettings)
            runCurrent()

            assertThat(expectMostRecentItem().openSettingsEvent).isEqualTo(triggered(SYNC_ID))
        }
    }

    @Test
    fun `test that handleAction open settings event consumed resets the open settings event`() = runTest {
        underTest.uiState.test {
            runCurrent()
            underTest.handleAction(SyncItemProgressAction.OpenSettings)
            runCurrent()
            assertThat(expectMostRecentItem().openSettingsEvent).isEqualTo(triggered(SYNC_ID))

            underTest.handleAction(SyncItemProgressAction.OpenSettingsEventConsumed)
            runCurrent()

            assertThat(expectMostRecentItem().openSettingsEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that handleAction closed event consumed resets the closed event`() = runTest {
        statusFlow.value = status(phase = SyncProgressPhase.NoSyncs)

        underTest.uiState.test {
            runCurrent()
            advanceTimeBy(CLOSE_GRACE)
            runCurrent()
            assertThat(expectMostRecentItem().closedEvent).isEqualTo(triggered)

            underTest.handleAction(SyncItemProgressAction.ClosedEventConsumed)
            runCurrent()
            assertThat(expectMostRecentItem().closedEvent).isEqualTo(consumed)

            advanceTimeBy(CLOSE_GRACE * 2)
            runCurrent()
            expectNoEvents()
            assertThat(underTest.uiState.value.closedEvent).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that handleAction clear completed row clears the row through the use case with its tag`() =
        runTest {
            underTest.uiState.test {
                runCurrent()

                underTest.handleAction(SyncItemProgressAction.ClearCompletedRow(5))
                runCurrent()

                verify(clearCompletedSyncTransferUseCase, times(1)).invoke(5)
                verifyNoInteractions(clearSyncCompletedTransfersOfSyncUseCase)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that handleAction clear completed row logs the failure and keeps the state`() = runTest {
        val failure = megaException()
        clearCompletedSyncTransferUseCase.stub { onBlocking { invoke(any()) } doThrow failure }

        assertFailureLoggedAndStateKept(SyncItemProgressAction.ClearCompletedRow(5), failure)
    }

    @Test
    fun `test that handleAction clear solved issue clears the issue through the use case with its id`() =
        runTest {
            underTest.uiState.test {
                runCurrent()

                underTest.handleAction(SyncItemProgressAction.ClearSolvedIssue(9))
                runCurrent()

                verify(clearSolvedIssueByIdUseCase, times(1)).invoke(9)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that handleAction clear solved issue logs the failure and keeps the state`() = runTest {
        val failure = megaException()
        clearSolvedIssueByIdUseCase.stub { onBlocking { invoke(any()) } doThrow failure }

        assertFailureLoggedAndStateKept(SyncItemProgressAction.ClearSolvedIssue(9), failure)
    }

    @Test
    fun `test that handleAction allow mobile data turns off the Wi-Fi only setting`() = runTest {
        underTest.uiState.test {
            runCurrent()

            underTest.handleAction(SyncItemProgressAction.AllowMobileData)
            runCurrent()

            verify(setSyncByWiFiUseCase, times(1)).invoke(false)
            verifyNoInteractions(pauseSyncByUserUseCase, resumeSyncByUserUseCase)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that handleAction allow mobile data logs the failure and keeps the state`() = runTest {
        val failure = megaException()
        setSyncByWiFiUseCase.stub { onBlocking { invoke(any()) } doThrow failure }

        assertFailureLoggedAndStateKept(SyncItemProgressAction.AllowMobileData, failure)
    }

    @Test
    fun `test that handleAction open upgrade raises the open upgrade event`() = runTest {
        underTest.uiState.test {
            runCurrent()

            underTest.handleAction(SyncItemProgressAction.OpenUpgrade)
            runCurrent()

            assertThat(expectMostRecentItem().openUpgradeEvent).isEqualTo(triggered)
            verifyNoInteractions(
                pauseSyncByUserUseCase,
                resumeSyncByUserUseCase,
                clearSyncCompletedTransfersOfSyncUseCase,
                clearCompletedSyncTransferUseCase,
                clearSolvedIssueByIdUseCase,
                setSyncByWiFiUseCase,
            )
        }
    }

    @Test
    fun `test that handleAction open upgrade event consumed resets the open upgrade event`() = runTest {
        underTest.uiState.test {
            runCurrent()
            underTest.handleAction(SyncItemProgressAction.OpenUpgrade)
            runCurrent()
            assertThat(expectMostRecentItem().openUpgradeEvent).isEqualTo(triggered)

            underTest.handleAction(SyncItemProgressAction.OpenUpgradeEventConsumed)
            runCurrent()

            assertThat(expectMostRecentItem().openUpgradeEvent).isEqualTo(consumed)
        }
    }

    private suspend fun TestScope.assertFailureLoggedAndStateKept(
        action: SyncItemProgressAction,
        failure: Throwable,
    ) {
        underTest.uiState.test {
            runCurrent()
            val before = expectMostRecentItem()

            underTest.handleAction(action)
            runCurrent()

            assertThat(timberTree.logs.filter { it.priority == Log.ERROR }.map { it.throwable })
                .containsExactly(failure)
            expectNoEvents()
            assertThat(underTest.uiState.value).isEqualTo(before)
        }
    }

    private suspend fun seedLists(pending: SyncTransferList = list(), completed: SyncTransferList = list()) {
        pendingFlow.emit(pending)
        completedFlow.emit(completed)
    }

    private fun megaException() = MegaException(errorCode = -9, errorString = "Not found")
}
