package mega.privacy.android.feature.sync.presentation

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.node.GetNodeByHandleUseCase
import mega.privacy.android.feature.sync.domain.entity.StallIssueType
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionAction
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionActionType
import mega.privacy.android.feature.sync.domain.usecase.stalledIssue.resolution.ResolveStalledIssueUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncStalledIssuesBySyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncStalledIssuesUseCase
import mega.privacy.android.feature.sync.ui.mapper.stalledissue.StalledIssueItemMapper
import mega.privacy.android.feature.sync.ui.model.StalledIssueDetailedInfo
import mega.privacy.android.feature.sync.ui.model.StalledIssueUiItem
import mega.privacy.android.feature.sync.ui.synclist.SyncListAction
import mega.privacy.android.feature.sync.ui.synclist.stalledissues.SyncStalledIssuesState
import mega.privacy.android.feature.sync.ui.synclist.stalledissues.SyncStalledIssuesViewModel
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncStalledIssuesViewModelTest {

    private val monitorSyncStalledIssuesUseCase: MonitorSyncStalledIssuesUseCase = mock()
    private val monitorSyncStalledIssuesBySyncUseCase: MonitorSyncStalledIssuesBySyncUseCase =
        mock()
    private val stalledIssueItemMapper: StalledIssueItemMapper = mock()
    private val getNodeByHandleUseCase: GetNodeByHandleUseCase = mock()
    private val resolveStalledIssueUseCase: ResolveStalledIssueUseCase = mock()

    private lateinit var underTest: SyncStalledIssuesViewModel

    private val resolutionAction = StalledIssueResolutionAction(
        resolutionActionType = StalledIssueResolutionActionType.CHOOSE_LOCAL_FILE,
        actionName = "Choose local file",
    )

    private val stalledIssues = listOf(
        StalledIssue(
            syncId = 1L,
            nodeIds = listOf(NodeId(3L)),
            localPaths = listOf("/storage/emulated/0/DCIM"),
            issueType = StallIssueType.DownloadIssue,
            conflictName = "conflicting folder",
            nodeNames = listOf("Camera"),
            id = "1_3_0",
        )
    )

    private val stalledIssuesUiItems = listOf(
        StalledIssueUiItem(
            syncId = 1L,
            nodeIds = listOf(NodeId(3L)),
            localPaths = listOf("/storage/emulated/0/DCIM"),
            issueType = StallIssueType.DownloadIssue,
            conflictName = "conflicting folder",
            nodeNames = listOf("Camera"),
            icon = 0,
            detailedInfo = StalledIssueDetailedInfo("", ""),
            actions = emptyList(),
            displayedName = "Camera",
            displayedPath = "/storage/emulated/0/DCIM",
            id = "1_3_0",
        )
    )

    private val givenSyncId = 1L

    private val otherSyncIssue = stalledIssues.first().copy(id = "2_3_0", syncId = 2L)

    private val otherSyncUiItem = stalledIssuesUiItems.first().copy(id = "2_3_0", syncId = 2L)

    @AfterEach
    fun resetAndTearDown() {
        reset(
            monitorSyncStalledIssuesUseCase,
            monitorSyncStalledIssuesBySyncUseCase,
            stalledIssueItemMapper,
            getNodeByHandleUseCase,
            resolveStalledIssueUseCase
        )
    }

    @Test
    fun `test that view model fetches all stalled issues and updates the state on init`() =
        runTest {
            whenever(monitorSyncStalledIssuesUseCase()).thenReturn(flow {
                emit(stalledIssues)
                awaitCancellation()
            })
            val node: FolderNode = mock {
                on { name } doReturn "Camera"
                on { isIncomingShare } doReturn true
            }
            whenever(
                stalledIssueItemMapper(
                    stalledIssues.first(),
                    listOf(node),
                )
            ).thenReturn(
                stalledIssuesUiItems.first()
            )
            whenever(getNodeByHandleUseCase(stalledIssues.first().nodeIds.first().longValue))
                .thenReturn(node)
            initViewModel()

            underTest.state.test {
                assertThat(awaitItem())
                    .isEqualTo(SyncStalledIssuesState(stalledIssuesUiItems))
            }
        }

    @Test
    fun `test that snackbar is shown when issues are resolved`() = runTest {
        whenever(monitorSyncStalledIssuesUseCase()).thenReturn(flow {
            emit(stalledIssues)
            awaitCancellation()
        })
        val selectedResolution = StalledIssueResolutionAction(
            resolutionActionType = StalledIssueResolutionActionType.CHOOSE_LOCAL_FILE,
            actionName = "Choose remote file",
        )
        val stalledIssueUiItem: StalledIssueUiItem = mock {
            on { issueType }.thenReturn(StallIssueType.DownloadIssue)
        }
        val stalledIssue: StalledIssue = mock()
        whenever(stalledIssueItemMapper(stalledIssueUiItem)).thenReturn(stalledIssue)
        initViewModel()

        underTest.handleAction(
            SyncListAction.ResolveStalledIssue(
                stalledIssueUiItem, selectedResolution
            )
        )

        verify(resolveStalledIssueUseCase).invoke(
            selectedResolution, stalledIssue
        )
        underTest.state.test {
            assertThat(awaitItem().snackbarMessageContent).isEqualTo(triggered(sharedR.string.sync_stalled_issue_resolved))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that apply to all resolves multiple issues with same resolution action`() = runTest {
        whenever(monitorSyncStalledIssuesUseCase()).thenReturn(flow {
            emit(stalledIssues)
            awaitCancellation()
        })
        val selectedResolution = StalledIssueResolutionAction(
            resolutionActionType = StalledIssueResolutionActionType.CHOOSE_LOCAL_FILE,
            actionName = "Choose local file",
        )
        val stalledIssueUiItem = stalledIssuesUiItems.first().copy(
            actions = listOf(selectedResolution),
        )
        val node: FolderNode = mock {
            on { name } doReturn "Camera"
            on { isIncomingShare } doReturn true
        }
        whenever(
            stalledIssueItemMapper(
                stalledIssues.first(),
                listOf(node),
            )
        ).thenReturn(
            stalledIssueUiItem
        )
        whenever(getNodeByHandleUseCase(stalledIssues.first().nodeIds.first().longValue))
            .thenReturn(node)
        val stalledIssue: StalledIssue = mock()
        whenever(stalledIssueItemMapper(stalledIssueUiItem)).thenReturn(stalledIssue)

        initViewModel()
        underTest.handleAction(
            SyncListAction.ResolveStalledIssue(
                uiItem = stalledIssueUiItem,
                selectedResolution = selectedResolution,
                isApplyToAll = true
            )
        )

        underTest.state.test {
            verify(resolveStalledIssueUseCase).invoke(selectedResolution, stalledIssue)
            assertThat(awaitItem().snackbarMessageContent).isEqualTo(triggered(sharedR.string.sync_stalled_issues_resolved))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that snackbar message is cleared when SnackBarShown action is handled`() = runTest {
        whenever(monitorSyncStalledIssuesUseCase()).thenReturn(flow {
            emit(emptyList())
            awaitCancellation()
        })
        initViewModel()

        // First set a snackbar message
        val selectedResolution = StalledIssueResolutionAction(
            resolutionActionType = StalledIssueResolutionActionType.CHOOSE_LOCAL_FILE,
            actionName = "Choose local file",
        )
        val stalledIssueUiItem: StalledIssueUiItem = mock {
            on { issueType }.thenReturn(StallIssueType.DownloadIssue)
        }
        val stalledIssue: StalledIssue = mock()
        whenever(stalledIssueItemMapper(stalledIssueUiItem)).thenReturn(stalledIssue)

        underTest.handleAction(
            SyncListAction.ResolveStalledIssue(
                stalledIssueUiItem, selectedResolution
            )
        )
        underTest.handleAction(SyncListAction.SnackBarShown)

        underTest.state.test {
            assertThat(awaitItem().snackbarMessageContent).isEqualTo(consumed())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that resolveStalledIssue resolves the issue once when the same issue is resolved again while the first resolution is in flight`() =
        runTest {
            stubEmptyStalledIssues()
            val uiItem = stalledIssuesUiItems.first()
            val stalledIssue: StalledIssue = mock()
            whenever(stalledIssueItemMapper(uiItem)).thenReturn(stalledIssue)
            val inFlight = CompletableDeferred<Unit>()
            resolveStalledIssueUseCase.stub {
                on { invoke(resolutionAction, stalledIssue) }
                    .doSuspendableAnswer { inFlight.await() }
            }
            initViewModel()

            underTest.handleAction(SyncListAction.ResolveStalledIssue(uiItem, resolutionAction))
            underTest.handleAction(SyncListAction.ResolveStalledIssue(uiItem, resolutionAction))
            inFlight.complete(Unit)

            verify(resolveStalledIssueUseCase).invoke(resolutionAction, stalledIssue)
        }

    @Test
    fun `test that resolveStalledIssue resolves the issue again when the previous resolution has completed`() =
        runTest {
            stubEmptyStalledIssues()
            val uiItem = stalledIssuesUiItems.first()
            val stalledIssue: StalledIssue = mock()
            whenever(stalledIssueItemMapper(uiItem)).thenReturn(stalledIssue)
            initViewModel()

            underTest.handleAction(SyncListAction.ResolveStalledIssue(uiItem, resolutionAction))
            underTest.handleAction(SyncListAction.ResolveStalledIssue(uiItem, resolutionAction))

            verify(resolveStalledIssueUseCase, times(2)).invoke(resolutionAction, stalledIssue)
        }

    @Test
    fun `test that distinctUntilChanged prevents duplicate emissions when stalled issues are the same`() =
        runTest {
            val mutableFlow = MutableSharedFlow<List<StalledIssue>>()
            whenever(monitorSyncStalledIssuesUseCase()).thenReturn(mutableFlow)

            val node: FolderNode = mock {
                on { name } doReturn "Camera"
                on { isIncomingShare } doReturn true
            }
            whenever(stalledIssueItemMapper(stalledIssues.first(), listOf(node)))
                .thenReturn(stalledIssuesUiItems.first())
            whenever(getNodeByHandleUseCase(stalledIssues.first().nodeIds.first().longValue))
                .thenReturn(node)

            initViewModel()

            underTest.state.test {
                // Wait for initial empty state
                val initialState = awaitItem()
                assertThat(initialState.stalledIssues).isEmpty()
                // Emit the first list
                mutableFlow.emit(stalledIssues)
                val firstEmission = awaitItem()
                assertThat(firstEmission.stalledIssues).isEqualTo(stalledIssuesUiItems)
                // Emit the same list again - should not trigger a new emission due to distinctUntilChanged
                mutableFlow.emit(stalledIssues)
                // Verify no additional emissions occur
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that view model lists only the issues of the given sync`() = runTest {
        whenever(monitorSyncStalledIssuesBySyncUseCase(givenSyncId)).thenReturn(flow {
            emit(stalledIssues)
            awaitCancellation()
        })
        whenever(monitorSyncStalledIssuesUseCase()).thenReturn(flow {
            emit(stalledIssues + otherSyncIssue)
            awaitCancellation()
        })
        whenever(stalledIssueItemMapper(stalledIssues.first(), emptyList()))
            .thenReturn(stalledIssuesUiItems.first())
        whenever(stalledIssueItemMapper(otherSyncIssue, emptyList()))
            .thenReturn(otherSyncUiItem)

        initViewModel(syncId = givenSyncId)

        underTest.state.test {
            assertThat(awaitItem()).isEqualTo(SyncStalledIssuesState(stalledIssuesUiItems))
        }
        verify(monitorSyncStalledIssuesBySyncUseCase).invoke(givenSyncId)
        verify(monitorSyncStalledIssuesUseCase, never()).invoke()
    }

    @Test
    fun `test that view model lists every issue when no sync is given`() = runTest {
        whenever(monitorSyncStalledIssuesUseCase()).thenReturn(flow {
            emit(stalledIssues + otherSyncIssue)
            awaitCancellation()
        })
        whenever(stalledIssueItemMapper(stalledIssues.first(), emptyList()))
            .thenReturn(stalledIssuesUiItems.first())
        whenever(stalledIssueItemMapper(otherSyncIssue, emptyList()))
            .thenReturn(otherSyncUiItem)

        initViewModel()

        underTest.state.test {
            assertThat(awaitItem().stalledIssues)
                .isEqualTo(stalledIssuesUiItems + otherSyncUiItem)
        }
        verify(monitorSyncStalledIssuesBySyncUseCase, never()).invoke(any())
    }

    @Test
    fun `test that apply to all resolves only the issues of the given sync`() = runTest {
        val issueA = stalledIssues.first()
        val issueB = issueA.copy(id = "1_4_0")
        val issueC = issueA.copy(id = "1_5_0", issueType = StallIssueType.UploadIssue)
        val itemA = stalledIssuesUiItems.first().copy(actions = listOf(resolutionAction))
        val itemB = itemA.copy(id = "1_4_0")
        val itemC = itemA.copy(id = "1_5_0", issueType = StallIssueType.UploadIssue)
        whenever(monitorSyncStalledIssuesBySyncUseCase(givenSyncId)).thenReturn(flow {
            emit(listOf(issueA, issueB, issueC))
            awaitCancellation()
        })
        whenever(monitorSyncStalledIssuesUseCase()).thenReturn(flow {
            emit(listOf(otherSyncIssue))
            awaitCancellation()
        })
        listOf(
            issueA to itemA,
            issueB to itemB,
            issueC to itemC,
            otherSyncIssue to otherSyncUiItem,
        ).forEach { (issue, item) ->
            whenever(stalledIssueItemMapper(issue, emptyList())).thenReturn(item)
            whenever(stalledIssueItemMapper(item)).thenReturn(issue)
        }
        initViewModel(syncId = givenSyncId)

        underTest.handleAction(
            SyncListAction.ResolveStalledIssue(
                uiItem = itemA,
                selectedResolution = resolutionAction,
                isApplyToAll = true,
            )
        )

        verify(resolveStalledIssueUseCase).invoke(resolutionAction, issueA)
        verify(resolveStalledIssueUseCase).invoke(resolutionAction, issueB)
        verify(resolveStalledIssueUseCase, never()).invoke(resolutionAction, issueC)
        verify(resolveStalledIssueUseCase, never()).invoke(resolutionAction, otherSyncIssue)
    }

    @Test
    fun `test that handleAction does not resolve an issue of the same type when it does not offer the selected resolution`() =
        runTest {
            val renameAction = StalledIssueResolutionAction(
                actionName = "Rename all items",
                resolutionActionType = StalledIssueResolutionActionType.RENAME_ALL_ITEMS,
            )
            val mergeAction = StalledIssueResolutionAction(
                actionName = "Merge folders",
                resolutionActionType = StalledIssueResolutionActionType.MERGE_FOLDERS,
            )
            val folderClash = stalledIssues.first().copy(
                id = "1_6_0",
                issueType = StallIssueType.NamesWouldClashWhenSynced,
            )
            val otherFolderClash = folderClash.copy(id = "1_7_0")
            val fileClash = folderClash.copy(id = "1_8_0")
            val folderClashItem = stalledIssuesUiItems.first().copy(
                id = "1_6_0",
                issueType = StallIssueType.NamesWouldClashWhenSynced,
                actions = listOf(renameAction, mergeAction),
            )
            val otherFolderClashItem = folderClashItem.copy(id = "1_7_0")
            val fileClashItem = folderClashItem.copy(id = "1_8_0", actions = listOf(renameAction))
            whenever(monitorSyncStalledIssuesUseCase()).thenReturn(flow {
                emit(listOf(folderClash, otherFolderClash, fileClash))
                awaitCancellation()
            })
            listOf(
                folderClash to folderClashItem,
                otherFolderClash to otherFolderClashItem,
                fileClash to fileClashItem,
            ).forEach { (issue, item) ->
                whenever(stalledIssueItemMapper(issue, emptyList())).thenReturn(item)
                whenever(stalledIssueItemMapper(item)).thenReturn(issue)
            }
            initViewModel()

            underTest.handleAction(
                SyncListAction.ResolveStalledIssue(
                    uiItem = folderClashItem,
                    selectedResolution = mergeAction,
                    isApplyToAll = true,
                )
            )

            verify(resolveStalledIssueUseCase).invoke(mergeAction, folderClash)
            verify(resolveStalledIssueUseCase).invoke(mergeAction, otherFolderClash)
            verify(resolveStalledIssueUseCase, never()).invoke(mergeAction, fileClash)
        }

    private suspend fun stubEmptyStalledIssues() {
        whenever(monitorSyncStalledIssuesUseCase()).thenReturn(flow {
            emit(emptyList())
            awaitCancellation()
        })
    }

    private fun initViewModel(syncId: Long? = null) {
        underTest = SyncStalledIssuesViewModel(
            syncId = syncId,
            monitorSyncStalledIssuesUseCase = monitorSyncStalledIssuesUseCase,
            monitorSyncStalledIssuesBySyncUseCase = monitorSyncStalledIssuesBySyncUseCase,
            stalledIssueItemMapper = stalledIssueItemMapper,
            getNodeByHandleUseCase = getNodeByHandleUseCase,
            resolveStalledIssueUseCase = resolveStalledIssueUseCase
        )
    }
}
