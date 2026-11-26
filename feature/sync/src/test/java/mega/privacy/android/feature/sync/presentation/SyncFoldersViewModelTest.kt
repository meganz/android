package mega.privacy.android.feature.sync.presentation

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import android.net.Uri
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.BatteryInfo
import mega.privacy.android.domain.entity.account.AccountDetail
import mega.privacy.android.domain.entity.account.AccountLevelDetail
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.StopBackupFolderAction
import mega.privacy.android.domain.entity.sync.StopBackupResult
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.entity.environment.AppStandbyBucket
import mega.privacy.android.domain.entity.environment.BackgroundExecutionState
import mega.privacy.android.domain.usecase.GetCompleteFolderInfoUseCase
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetNodePathByIdUseCase
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.account.IsStorageOverQuotaUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetCameraUploadsBackupUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetMediaUploadsBackupUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetPrimaryFolderNodeUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetPrimaryFolderPathUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetPrimarySyncHandleUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetSecondaryFolderNodeUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetSecondaryFolderPathUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetSecondarySyncHandleUseCase
import mega.privacy.android.domain.usecase.camerauploads.MonitorCameraUploadsSettingsActionsUseCase
import mega.privacy.android.domain.usecase.camerauploads.MonitorCameraUploadsStatusInfoUseCase
import mega.privacy.android.domain.usecase.environment.GetBackgroundExecutionStateUseCase
import mega.privacy.android.domain.usecase.environment.GetBatteryInfoUseCase
import mega.privacy.android.domain.usecase.environment.MonitorBatteryInfoUseCase
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.sync.StopBackupUseCase
import mega.privacy.android.feature.sync.domain.entity.FolderPair
import mega.privacy.android.feature.sync.domain.entity.RemoteFolder
import mega.privacy.android.feature.sync.domain.entity.StallIssueType
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncCardProgressUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.ChangeSyncLocalRootUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncStalledIssuesUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncsUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.PauseSyncByUserUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.PauseSyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.RefreshSyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.RemoveFolderPairUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.ResumeSyncByUserUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.ResumeSyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.ClearSelectedMegaFolderUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorSelectedMegaFolderUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorSyncPauseReasonUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.SetUserPausedSyncUseCase
import mega.privacy.android.feature.sync.ui.mapper.sync.SyncUiItemMapper
import mega.privacy.android.feature.sync.ui.model.StopBackupOption
import mega.privacy.android.feature.sync.ui.model.SyncUiItem
import mega.privacy.android.feature.sync.ui.progress.TOGGLE_SETTLE_TIMEOUT
import mega.privacy.android.feature.sync.ui.progress.TOGGLE_TAP_GUARD
import mega.privacy.android.feature.sync.ui.synclist.folders.SyncFoldersAction
import mega.privacy.android.feature.sync.ui.synclist.folders.SyncFoldersUiState
import mega.privacy.android.feature.sync.ui.synclist.folders.SyncFoldersViewModel
import mega.privacy.android.shared.resources.R as sharedResR
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncFoldersViewModelTest {

    private val syncUiItemMapper: SyncUiItemMapper = mock()
    private val removeFolderPairUseCase: RemoveFolderPairUseCase = mock()
    private val monitorSyncsUseCase: MonitorSyncsUseCase = mock()
    private val resumeSyncUseCase: ResumeSyncUseCase = mock()
    private val pauseSyncUseCase: PauseSyncUseCase = mock()
    private val monitorStalledIssuesUseCase: MonitorSyncStalledIssuesUseCase = mock()
    private val setUserPausedSyncsUseCase: SetUserPausedSyncUseCase = mock()
    private val refreshSyncUseCase: RefreshSyncUseCase = mock()
    private val monitorBatteryInfoUseCase: MonitorBatteryInfoUseCase = mock()
    private val getBatteryInfoUseCase: GetBatteryInfoUseCase = mock()
    private val getNodeByIdUseCase: GetNodeByIdUseCase = mock()
    private val getNodePathByIdUseCase: GetNodePathByIdUseCase = mock()
    private val getCompleteFolderInfoUseCase: GetCompleteFolderInfoUseCase = mock()
    private val isStorageOverQuotaUseCase: IsStorageOverQuotaUseCase = mock()
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase = mock()
    private val getRootNodeUseCase: GetRootNodeUseCase = mock()
    private val stopBackupUseCase: StopBackupUseCase = mock()
    private val getCameraUploadsBackupUseCase: GetCameraUploadsBackupUseCase = mock()
    private val getMediaUploadsBackupUseCase: GetMediaUploadsBackupUseCase = mock()
    private val monitorCameraUploadsSettingsActionsUseCase: MonitorCameraUploadsSettingsActionsUseCase =
        mock()
    private val monitorCameraUploadsStatusInfoUseCase: MonitorCameraUploadsStatusInfoUseCase =
        mock()
    private val getPrimaryFolderNodeUseCase: GetPrimaryFolderNodeUseCase = mock()
    private val getPrimaryFolderPathUseCase: GetPrimaryFolderPathUseCase = mock()
    private val getSecondaryFolderNodeUseCase: GetSecondaryFolderNodeUseCase = mock()
    private val getSecondaryFolderPathUseCase: GetSecondaryFolderPathUseCase = mock()
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase = mock()
    private val getPrimarySyncHandleUseCase: GetPrimarySyncHandleUseCase = mock()
    private val getSecondarySyncHandleUseCase: GetSecondarySyncHandleUseCase = mock()
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase = mock()
    private val changeSyncLocalRootUseCase: ChangeSyncLocalRootUseCase = mock()
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase = mock()
    private val monitorSelectedMegaFolderUseCase: MonitorSelectedMegaFolderUseCase = mock()
    private val clearSelectedMegaFolderUseCase: ClearSelectedMegaFolderUseCase = mock()
    private val monitorSyncPauseReasonUseCase: MonitorSyncPauseReasonUseCase = mock()
    private val monitorSyncCardProgressUseCase: MonitorSyncCardProgressUseCase = mock()
    private val pauseSyncByUserUseCase: PauseSyncByUserUseCase = mock()
    private val resumeSyncByUserUseCase: ResumeSyncByUserUseCase = mock()
    private val getBackgroundExecutionStateUseCase: GetBackgroundExecutionStateUseCase = mock()
    private lateinit var underTest: SyncFoldersViewModel

    private val folderPairs = listOf(
        FolderPair(
            id = 3L,
            syncType = SyncType.TYPE_TWOWAY,
            pairName = "folderPair",
            localFolderPath = "DCIM",
            remoteFolder = RemoteFolder(id = NodeId(1234L), name = "photos"),
            syncStatus = SyncStatus.SYNCING
        ),
        FolderPair(
            id = 4L,
            syncType = SyncType.TYPE_BACKUP,
            pairName = "folderPair",
            localFolderPath = "Backup",
            remoteFolder = RemoteFolder(id = NodeId(5678L), name = "Backup"),
            syncStatus = SyncStatus.SYNCING
        )
    )

    private val syncUiItems = persistentListOf(
        SyncUiItem(
            id = 3L,
            syncType = SyncType.TYPE_TWOWAY,
            folderPairName = "folderPair",
            status = SyncStatus.SYNCING,
            deviceStoragePath = "DCIM",
            hasStalledIssues = true,
            megaStoragePath = "photos",
            megaStorageNodeId = NodeId(1234L),
            deviceStorageUri = UriPath("content://com.android.externalstorage.documents/document/primary%3ADCIM"),
            expanded = false,
            uriPath = UriPath("content://com.android.externalstorage.documents/document/primary%3ADCIM"),
        ),
        SyncUiItem(
            id = 4L,
            syncType = SyncType.TYPE_BACKUP,
            folderPairName = "folderPair",
            status = SyncStatus.SYNCING,
            deviceStoragePath = "Backup",
            hasStalledIssues = false,
            megaStoragePath = "Backup",
            megaStorageNodeId = NodeId(5678L),
            expanded = false,
            uriPath = UriPath("content://com.android.externalstorage.documents/document/primary%3ADCIM"),
        ),
    )

    private val stalledIssues = listOf(
        StalledIssue(
            syncId = 3L,
            nodeIds = listOf(NodeId(3L)),
            localPaths = listOf("DCIM/photo.jpg"),
            issueType = StallIssueType.DownloadIssue,
            conflictName = "conflicting folder",
            nodeNames = listOf("Camera"),
            id = "1_1_0",
        )
    )

    @BeforeEach
    fun setupMock(): Unit = runBlocking {
        whenever(monitorSyncsUseCase()).thenReturn(flow {
            emit(folderPairs)
            awaitCancellation()
        })
        whenever(syncUiItemMapper(folderPairs)).thenReturn(syncUiItems)
        whenever(getBatteryInfoUseCase()).thenReturn(BatteryInfo(100, true))
        whenever(monitorBatteryInfoUseCase()).thenReturn(flowOf(BatteryInfo(100, true)))

        val accountLevelDetail = mock<AccountLevelDetail> {
            on { accountType } doReturn AccountType.PRO_I
        }
        val accountDetail = mock<AccountDetail> {
            on { levelDetail } doReturn accountLevelDetail
        }
        whenever(monitorAccountDetailUseCase()).thenReturn(
            flowOf(accountDetail)
        )

        whenever(monitorStalledIssuesUseCase()).thenReturn(flowOf(stalledIssues))
        whenever(monitorSelectedMegaFolderUseCase()).thenReturn(flow { awaitCancellation() })
        whenever(monitorSyncPauseReasonUseCase()).thenReturn(flowOf(null))
        whenever(monitorSyncCardProgressUseCase()).thenReturn(flow { awaitCancellation() })
    }

    @AfterEach
    fun resetAndTearDown() {
        reset(
            monitorSyncsUseCase,
            syncUiItemMapper,
            removeFolderPairUseCase,
            resumeSyncUseCase,
            pauseSyncUseCase,
            monitorStalledIssuesUseCase,
            setUserPausedSyncsUseCase,
            isStorageOverQuotaUseCase,
            monitorAccountDetailUseCase,
            getRootNodeUseCase,
            stopBackupUseCase,
            getNodePathByIdUseCase,
            getCameraUploadsBackupUseCase,
            monitorCameraUploadsStatusInfoUseCase,
            getPrimaryFolderNodeUseCase,
            getPrimaryFolderPathUseCase,
            getSecondaryFolderNodeUseCase,
            getSecondaryFolderPathUseCase,
            getBatteryInfoUseCase,
            monitorBatteryInfoUseCase,
            monitorNodeUpdatesUseCase,
            getPrimarySyncHandleUseCase,
            getSecondarySyncHandleUseCase,
            monitorConnectivityUseCase,
            monitorSelectedMegaFolderUseCase,
            clearSelectedMegaFolderUseCase,
            getCompleteFolderInfoUseCase,
            monitorSyncPauseReasonUseCase,
            getFeatureFlagValueUseCase,
            monitorSyncCardProgressUseCase,
            pauseSyncByUserUseCase,
            resumeSyncByUserUseCase,
            getBackgroundExecutionStateUseCase,
        )
    }

    @Test
    fun `test that card click change the state to expanded`() = runTest {
        whenever(isStorageOverQuotaUseCase()).thenReturn(false)
        whenever(syncUiItemMapper(folderPairs)).thenReturn(syncUiItems)
        val expectedState = SyncFoldersUiState(
            syncUiItems.map { if (it == syncUiItems.first()) it.copy(expanded = true) else it }
                .toImmutableList(),
            stalledIssueCount = stalledIssues.size
        )

        initViewModel()
        underTest.handleAction(
            SyncFoldersAction.CardExpanded(syncUiItems.first(), true)
        )

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(expectedState)
        }
    }

    @Test
    fun `test that confirm the remove action for a Sync removes folder pair`() = runTest {
        whenever(syncUiItemMapper(folderPairs)).thenReturn(syncUiItems)
        val syncUiItem = syncUiItems.first { it.syncType == SyncType.TYPE_TWOWAY }
        whenever(removeFolderPairUseCase(syncUiItem.id)).thenReturn(Unit)
        initViewModel()
        underTest.handleAction(SyncFoldersAction.RemoveFolderClicked(syncUiItem))
        underTest.handleAction(
            SyncFoldersAction.OnRemoveSyncFolderDialogConfirmed
        )

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.snackbarMessage).isEqualTo(sharedResR.string.sync_snackbar_message_confirm_sync_stopped)
        }
    }

    @Test
    fun `test that confirm the remove action for a Backup with move option stops the backup and moves remote folder to Cloud Drive`() =
        runTest {
            val rootFolder: FolderNode = mock {
                on { id } doReturn NodeId(123456L)
                on { name } doReturn "Cloud Drive"
            }
            whenever(syncUiItemMapper(folderPairs)).thenReturn(syncUiItems)
            val syncUiItem = syncUiItems.first { it.syncType == SyncType.TYPE_BACKUP }
            whenever(stopBackupUseCase(any(), any(), any())).thenReturn(StopBackupResult.Moved)
            whenever(getRootNodeUseCase()).thenReturn(rootFolder)
            initViewModel()
            underTest.handleAction(SyncFoldersAction.RemoveFolderClicked(syncUiItem))
            underTest.handleAction(
                SyncFoldersAction.OnRemoveBackupFolderDialogConfirmed(
                    stopBackupOption = StopBackupOption.MOVE,
                    selectedFolder = null,
                )
            )
            verify(stopBackupUseCase).invoke(
                syncId = syncUiItem.id,
                rootNodeId = syncUiItem.megaStorageNodeId,
                folderAction = StopBackupFolderAction.MoveTo(rootFolder.id),
            )
        }

    @Test
    fun `test that confirm the remove action for a Backup with move option stops the backup and moves remote folder to selected folder`() =
        runTest {
            val remoteFolder = RemoteFolder(NodeId(123L), "Selected Folder")
            whenever(syncUiItemMapper(folderPairs)).thenReturn(syncUiItems)
            val syncUiItem = syncUiItems.first { it.syncType == SyncType.TYPE_BACKUP }
            whenever(stopBackupUseCase(any(), any(), any())).thenReturn(StopBackupResult.Moved)
            initViewModel()
            underTest.handleAction(SyncFoldersAction.RemoveFolderClicked(syncUiItem))
            underTest.handleAction(
                SyncFoldersAction.OnRemoveBackupFolderDialogConfirmed(
                    stopBackupOption = StopBackupOption.MOVE,
                    selectedFolder = remoteFolder,
                )
            )

            verify(stopBackupUseCase).invoke(
                syncId = syncUiItem.id,
                rootNodeId = syncUiItem.megaStorageNodeId,
                folderAction = StopBackupFolderAction.MoveTo(remoteFolder.id),
            )
            verify(clearSelectedMegaFolderUseCase).invoke()
            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.snackbarMessage).isEqualTo(
                    sharedResR.string.sync_snackbar_message_confirm_backup_moved,
                )
                assertThat(state.movedFolderName).isEqualTo(remoteFolder.name)
            }
        }

    @Test
    fun `test that selected mega folder hides stop backup dialog before move completes`() =
        runTest {
            val remoteFolder = RemoteFolder(NodeId(999L), "Picked Folder")
            val selectedMegaFolderFlow = MutableStateFlow<RemoteFolder?>(null)
            whenever(monitorSelectedMegaFolderUseCase()).thenReturn(selectedMegaFolderFlow)
            whenever(syncUiItemMapper(folderPairs)).thenReturn(syncUiItems)
            val syncUiItem = syncUiItems.first { it.syncType == SyncType.TYPE_BACKUP }
            whenever(stopBackupUseCase(any(), any(), any())).thenReturn(StopBackupResult.Moved)
            initViewModel()
            underTest.handleAction(SyncFoldersAction.RemoveFolderClicked(syncUiItem))

            underTest.uiState.test {
                val dialogVisible = awaitItem()
                assertThat(dialogVisible.showConfirmRemoveSyncFolderDialog).isTrue()
                assertThat(dialogVisible.syncUiItemToRemove).isEqualTo(syncUiItem)

                selectedMegaFolderFlow.value = remoteFolder

                val dialogHiddenStillRemoving = awaitItem()
                assertThat(dialogHiddenStillRemoving.showConfirmRemoveSyncFolderDialog).isFalse()
                assertThat(dialogHiddenStillRemoving.syncUiItemToRemove).isEqualTo(syncUiItem)

                val moveCompleted = awaitItem()
                assertThat(moveCompleted.syncUiItemToRemove).isNull()
                assertThat(moveCompleted.showConfirmRemoveSyncFolderDialog).isFalse()
                assertThat(moveCompleted.snackbarMessage).isEqualTo(
                    sharedResR.string.sync_snackbar_message_confirm_backup_moved,
                )
                assertThat(moveCompleted.movedFolderName).isEqualTo(remoteFolder.name)
            }

            verify(stopBackupUseCase).invoke(
                syncId = syncUiItem.id,
                rootNodeId = syncUiItem.megaStorageNodeId,
                folderAction = StopBackupFolderAction.MoveTo(remoteFolder.id),
            )
        }

    @Test
    fun `test that starting move destination selection hides the dialog but keeps the folder to remove`() =
        runTest {
            whenever(monitorSelectedMegaFolderUseCase()).thenReturn(MutableStateFlow(null))
            whenever(syncUiItemMapper(folderPairs)).thenReturn(syncUiItems)
            val syncUiItem = syncUiItems.first { it.syncType == SyncType.TYPE_BACKUP }
            initViewModel()
            underTest.handleAction(SyncFoldersAction.RemoveFolderClicked(syncUiItem))

            underTest.uiState.test {
                val dialogVisible = awaitItem()
                assertThat(dialogVisible.showConfirmRemoveSyncFolderDialog).isTrue()
                assertThat(dialogVisible.syncUiItemToRemove).isEqualTo(syncUiItem)

                underTest.handleAction(
                    SyncFoldersAction.OnStopBackupMoveDestinationSelectionStarted
                )

                val dialogHidden = awaitItem()
                assertThat(dialogHidden.showConfirmRemoveSyncFolderDialog).isFalse()
                assertThat(dialogHidden.syncUiItemToRemove).isEqualTo(syncUiItem)
            }
        }

    @Test
    fun `test that confirm the remove action for a Backup with delete option stops the backup and deletes remote folder`() =
        runTest {
            whenever(syncUiItemMapper(folderPairs)).thenReturn(syncUiItems)
            val syncUiItem = syncUiItems.first { it.syncType == SyncType.TYPE_BACKUP }
            whenever(stopBackupUseCase(any(), any(), any())).thenReturn(StopBackupResult.Deleted)
            initViewModel()
            underTest.handleAction(SyncFoldersAction.RemoveFolderClicked(syncUiItem))
            underTest.handleAction(
                SyncFoldersAction.OnRemoveBackupFolderDialogConfirmed(
                    stopBackupOption = StopBackupOption.DELETE,
                    selectedFolder = null,
                )
            )

            verify(stopBackupUseCase).invoke(
                syncId = syncUiItem.id,
                rootNodeId = syncUiItem.megaStorageNodeId,
                folderAction = StopBackupFolderAction.Delete,
            )
            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.snackbarMessage).isEqualTo(
                    sharedResR.string.sync_snackbar_message_confirm_backup_deleted,
                )
                assertThat(state.movedFolderName).isEqualTo(null)
            }
        }

    @Test
    fun `test that confirm the remove action for a Backup keeps the selected folder when the destination has the same name`() =
        runTest {
            whenever(syncUiItemMapper(folderPairs)).thenReturn(syncUiItems)
            val syncUiItem = syncUiItems.first { it.syncType == SyncType.TYPE_BACKUP }
            whenever(stopBackupUseCase(any(), any(), any()))
                .thenReturn(StopBackupResult.DestinationHasSameName)
            initViewModel()
            underTest.handleAction(SyncFoldersAction.RemoveFolderClicked(syncUiItem))
            underTest.handleAction(
                SyncFoldersAction.OnRemoveBackupFolderDialogConfirmed(
                    stopBackupOption = StopBackupOption.MOVE,
                    selectedFolder = RemoteFolder(NodeId(123L), "Selected Folder"),
                )
            )

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.snackbarMessage).isEqualTo(
                    sharedResR.string.create_new_folder_dialog_error_existing_folder,
                )
                assertThat(state.showConfirmRemoveSyncFolderDialog).isFalse()
                assertThat(state.syncUiItemToRemove).isNull()
            }
            verify(clearSelectedMegaFolderUseCase, never()).invoke()
        }

    @Test
    fun `test that confirm the remove action for a Backup shows backup stopped when the folder change fails`() =
        runTest {
            whenever(syncUiItemMapper(folderPairs)).thenReturn(syncUiItems)
            val syncUiItem = syncUiItems.first { it.syncType == SyncType.TYPE_BACKUP }
            whenever(stopBackupUseCase(any(), any(), any())).thenReturn(StopBackupResult.Stopped)
            initViewModel()
            underTest.handleAction(SyncFoldersAction.RemoveFolderClicked(syncUiItem))
            underTest.handleAction(
                SyncFoldersAction.OnRemoveBackupFolderDialogConfirmed(
                    stopBackupOption = StopBackupOption.DELETE,
                    selectedFolder = null,
                )
            )

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.snackbarMessage).isEqualTo(
                    sharedResR.string.sync_snackbar_message_confirm_backup_stopped,
                )
                assertThat(state.showConfirmRemoveSyncFolderDialog).isFalse()
                assertThat(state.syncUiItemToRemove).isNull()
            }
            verify(clearSelectedMegaFolderUseCase).invoke()
        }

    @Test
    fun `test that confirm the remove action for a Backup with move option does nothing when there is no destination`() =
        runTest {
            whenever(syncUiItemMapper(folderPairs)).thenReturn(syncUiItems)
            val syncUiItem = syncUiItems.first { it.syncType == SyncType.TYPE_BACKUP }
            whenever(getRootNodeUseCase()).thenReturn(null)
            initViewModel()
            underTest.handleAction(SyncFoldersAction.RemoveFolderClicked(syncUiItem))
            underTest.handleAction(
                SyncFoldersAction.OnRemoveBackupFolderDialogConfirmed(
                    stopBackupOption = StopBackupOption.MOVE,
                    selectedFolder = null,
                )
            )

            verifyNoInteractions(stopBackupUseCase)
            underTest.uiState.test {
                assertThat(awaitItem().syncUiItemToRemove).isEqualTo(syncUiItem)
            }
        }

    @Test
    fun `test that cancel the remove action resets the state to do not display the confirm dialog`() =
        runTest {
            whenever(syncUiItemMapper(folderPairs)).thenReturn(syncUiItems)
            val expectedState =
                SyncFoldersUiState(
                    syncUiItems = syncUiItems,
                    showConfirmRemoveSyncFolderDialog = false,
                    syncUiItemToRemove = null,
                    stalledIssueCount = stalledIssues.size
                )
            initViewModel()
            underTest.handleAction(
                SyncFoldersAction.OnRemoveFolderDialogDismissed
            )

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(expectedState)
            }
        }

    @Test
    fun `test that pause run clicked pauses sync when sync is syncing`() = runTest {
        val syncUiItem = getSyncUiItem(SyncStatus.SYNCING)
        initViewModel()

        underTest.handleAction(SyncFoldersAction.PauseRunClicked(syncUiItem))

        verify(pauseSyncUseCase).invoke(syncUiItem.id)
        verify(setUserPausedSyncsUseCase).invoke(syncUiItem.id, true)
    }

    @Test
    fun `test that pause run clicked pauses sync when sync is synced`() = runTest {
        val syncUiItem = getSyncUiItem(SyncStatus.SYNCED)
        initViewModel()

        underTest.handleAction(SyncFoldersAction.PauseRunClicked(syncUiItem))

        verify(pauseSyncUseCase).invoke(syncUiItem.id)
        verify(setUserPausedSyncsUseCase).invoke(syncUiItem.id, true)
    }

    @Test
    fun `test that pause run clicked resumes sync when sync is paused`() = runTest {
        val syncUiItem = getSyncUiItem(SyncStatus.PAUSED)
        initViewModel()

        underTest.handleAction(SyncFoldersAction.PauseRunClicked(syncUiItem))

        verify(resumeSyncUseCase).invoke(syncUiItem.id)
        verify(setUserPausedSyncsUseCase).invoke(syncUiItem.id, false)
    }

    @Test
    fun `test that pause run clicked resumes sync when sync has error status`() = runTest {
        val syncUiItem = getSyncUiItem(SyncStatus.ERROR)
        initViewModel()

        underTest.handleAction(SyncFoldersAction.PauseRunClicked(syncUiItem))

        verify(resumeSyncUseCase).invoke(syncUiItem.id)
        verify(setUserPausedSyncsUseCase).invoke(syncUiItem.id, false)
    }

    @Test
    fun `test that storage over quota use case returns true changes ui state to show storage over quota`() =
        runTest {
            whenever(isStorageOverQuotaUseCase()).thenReturn(true)
            initViewModel()
            assertThat(underTest.uiState.value.isStorageOverQuota).isTrue()
            verify(isStorageOverQuotaUseCase).invoke()
        }

    @Test
    fun `test that storage over quota use case returns false changes ui state to not show storage over quota`() =
        runTest {
            whenever(isStorageOverQuotaUseCase()).thenReturn(false)
            initViewModel()
            assertThat(underTest.uiState.value.isStorageOverQuota).isFalse()
            verify(isStorageOverQuotaUseCase).invoke()
        }


    @Test
    fun `test that change sync root action completes`() = runTest {
        val syncUiItem = syncUiItems.first()
        initViewModel()
        val uri: Uri = mock()
        val localFolderUri =
            "content://com.android.externalstorage.documents/document/primary%3APhotos"
        whenever(uri.toString()).thenReturn(localFolderUri)

        underTest.handleAction(SyncFoldersAction.LocalFolderSelected(syncUiItem, uri))

        verify(changeSyncLocalRootUseCase).invoke(syncUiItem.id, localFolderUri)
        verify(resumeSyncUseCase).invoke(syncUiItem.id)
    }

    @Test
    fun `test that snackbar message is cleared when SnackBarShown action is triggered`() = runTest {
        initViewModel()
        underTest.handleAction(SyncFoldersAction.RemoveFolderClicked(syncUiItems.first()))
        underTest.handleAction(SyncFoldersAction.SnackBarShown)

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.snackbarMessage).isNull()
            assertThat(state.movedFolderName).isNull()
        }
    }

    @Test
    fun `test that battery level monitoring works correctly`() = runTest {
        val lowBatteryInfo = BatteryInfo(15, false)
        whenever(monitorBatteryInfoUseCase()).thenReturn(flowOf(lowBatteryInfo))
        initViewModel()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.isLowBatteryLevel).isTrue()
        }
    }

    @Test
    fun `test that battery level monitoring shows not low when charging`() = runTest {
        val lowBatteryInfo = BatteryInfo(15, true)
        whenever(monitorBatteryInfoUseCase()).thenReturn(flowOf(lowBatteryInfo))
        initViewModel()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.isLowBatteryLevel).isFalse()
        }
    }

    @ParameterizedTest(name = "reason: {0}")
    @EnumSource(SyncPauseReason::class)
    fun `test that the sync pause reason is exposed in the state`(reason: SyncPauseReason) =
        runTest {
            whenever(monitorSyncPauseReasonUseCase()).thenReturn(flowOf(reason))
            initViewModel()

            underTest.uiState.test {
                assertThat(awaitItem().syncPauseReason).isEqualTo(reason)
            }
        }

    @Test
    fun `test that the sync pause reason is null when sync is allowed`() = runTest {
        whenever(monitorSyncPauseReasonUseCase()).thenReturn(flowOf(null))
        initViewModel()

        underTest.uiState.test {
            assertThat(awaitItem().syncPauseReason).isNull()
        }
    }

    @Test
    fun `test that checkBackgroundExecutionState shows the banner when the app is not exempt`() =
        runTest {
            whenever(getBackgroundExecutionStateUseCase()).thenReturn(
                backgroundExecutionState(isIgnoringBatteryOptimizations = false)
            )
            initViewModel()

            underTest.checkBackgroundExecutionState()
            advanceTimeBy(SyncFoldersViewModel.BATTERY_BANNER_DELAY.inWholeMilliseconds)
            runCurrent()

            val state = underTest.uiState.value
            assertThat(state.isBatteryOptimisationBannerShown).isTrue()
            assertThat(state.isBackgroundRestricted).isFalse()
        }

    @Test
    fun `test that checkBackgroundExecutionState hides the banner when the app is exempt`() =
        runTest {
            whenever(getBackgroundExecutionStateUseCase()).thenReturn(
                backgroundExecutionState(isIgnoringBatteryOptimizations = true)
            )
            initViewModel()

            underTest.checkBackgroundExecutionState()
            advanceTimeBy(SyncFoldersViewModel.BATTERY_BANNER_DELAY.inWholeMilliseconds)
            runCurrent()

            val state = underTest.uiState.value
            assertThat(state.isBatteryOptimisationBannerShown).isFalse()
            assertThat(state.isBackgroundRestricted).isFalse()
        }

    @Test
    fun `test that checkBackgroundExecutionState marks the banner restricted when the app is background restricted`() =
        runTest {
            whenever(getBackgroundExecutionStateUseCase()).thenReturn(
                backgroundExecutionState(
                    isIgnoringBatteryOptimizations = false,
                    isBackgroundRestricted = true,
                )
            )
            initViewModel()

            underTest.checkBackgroundExecutionState()
            advanceTimeBy(SyncFoldersViewModel.BATTERY_BANNER_DELAY.inWholeMilliseconds)
            runCurrent()

            val state = underTest.uiState.value
            assertThat(state.isBatteryOptimisationBannerShown).isTrue()
            assertThat(state.isBackgroundRestricted).isTrue()
        }

    @Test
    fun `test that checkBackgroundExecutionState does not show the banner before the delay`() =
        runTest {
            whenever(getBackgroundExecutionStateUseCase()).thenReturn(
                backgroundExecutionState(isIgnoringBatteryOptimizations = false)
            )
            initViewModel()

            underTest.checkBackgroundExecutionState()
            advanceTimeBy(SyncFoldersViewModel.BATTERY_BANNER_DELAY.inWholeMilliseconds - 1)
            runCurrent()

            assertThat(underTest.uiState.value.isBatteryOptimisationBannerShown).isFalse()
        }

    @Test
    fun `test that checkBackgroundExecutionState keeps the banner hidden when a check during the delay finds the app exempt`() =
        runTest {
            whenever(getBackgroundExecutionStateUseCase()).thenReturn(
                backgroundExecutionState(isIgnoringBatteryOptimizations = false),
                backgroundExecutionState(isIgnoringBatteryOptimizations = true),
            )
            initViewModel()

            underTest.checkBackgroundExecutionState()
            advanceTimeBy(SyncFoldersViewModel.BATTERY_BANNER_DELAY.inWholeMilliseconds - 1)
            underTest.checkBackgroundExecutionState()
            advanceTimeBy(SyncFoldersViewModel.BATTERY_BANNER_DELAY.inWholeMilliseconds)
            runCurrent()

            assertThat(underTest.uiState.value.isBatteryOptimisationBannerShown).isFalse()
        }

    @Test
    fun `test that checkBackgroundExecutionState hides the banner without the delay when a later check finds the app exempt`() =
        runTest {
            whenever(getBackgroundExecutionStateUseCase()).thenReturn(
                backgroundExecutionState(isIgnoringBatteryOptimizations = false),
                backgroundExecutionState(isIgnoringBatteryOptimizations = true),
            )
            initViewModel()
            underTest.checkBackgroundExecutionState()
            advanceTimeBy(SyncFoldersViewModel.BATTERY_BANNER_DELAY.inWholeMilliseconds)
            runCurrent()

            underTest.checkBackgroundExecutionState()
            runCurrent()

            assertThat(underTest.uiState.value.isBatteryOptimisationBannerShown).isFalse()
        }

    @Test
    fun `test that checkBackgroundExecutionState updates the restriction without the delay when the banner is shown`() =
        runTest {
            whenever(getBackgroundExecutionStateUseCase()).thenReturn(
                backgroundExecutionState(isIgnoringBatteryOptimizations = false),
                backgroundExecutionState(
                    isIgnoringBatteryOptimizations = false,
                    isBackgroundRestricted = true,
                ),
            )
            initViewModel()
            underTest.checkBackgroundExecutionState()
            advanceTimeBy(SyncFoldersViewModel.BATTERY_BANNER_DELAY.inWholeMilliseconds)
            runCurrent()

            underTest.checkBackgroundExecutionState()
            runCurrent()

            val state = underTest.uiState.value
            assertThat(state.isBatteryOptimisationBannerShown).isTrue()
            assertThat(state.isBackgroundRestricted).isTrue()
        }

    @Test
    fun `test that checkBackgroundExecutionState keeps the banner hidden when the read fails`() =
        runTest {
            whenever(getBackgroundExecutionStateUseCase()).thenThrow(RuntimeException())
            initViewModel()

            underTest.checkBackgroundExecutionState()
            advanceTimeBy(SyncFoldersViewModel.BATTERY_BANNER_DELAY.inWholeMilliseconds)
            runCurrent()

            assertThat(underTest.uiState.value.isBatteryOptimisationBannerShown).isFalse()
        }

    @Test
    fun `test that init enables the exclusions entry point when the SyncExclusions flag is on`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncExclusions)).thenReturn(true)
            initViewModel()

            underTest.uiState.test {
                assertThat(awaitItem().isExclusionsEnabled).isTrue()
            }
        }

    @Test
    fun `test that init hides the exclusions entry point when the SyncExclusions flag is off`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncExclusions)).thenReturn(false)
            initViewModel()

            underTest.uiState.test {
                assertThat(awaitItem().isExclusionsEnabled).isFalse()
            }
        }

    /** A flag the app cannot read is treated as off, so a failed read never opens the feature. */
    @Test
    fun `test that init hides the exclusions entry point when the SyncExclusions flag read throws`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncExclusions))
                .thenThrow(RuntimeException("flag unavailable"))
            initViewModel()

            underTest.uiState.test {
                assertThat(awaitItem().isExclusionsEnabled).isFalse()
            }
        }

    @Test
    fun `test that complete folder info use case is called for sync items`() = runTest {
        val nodeId = NodeId(1234L)
        val completeFolderInfo = mega.privacy.android.domain.entity.CompleteFolderInfo(
            numOfFiles = 10,
            numOfFolders = 5,
            totalSizeInBytes = 1024L,
            creationTime = 1000L
        )
        whenever(getCompleteFolderInfoUseCase(nodeId)).thenReturn(completeFolderInfo)
        initViewModel()

        underTest.uiState.test {
            val state = awaitItem()
            val syncItem = state.syncUiItems.find { it.megaStorageNodeId == nodeId }
            assertThat(syncItem).isNotNull()
            assertThat(syncItem?.numberOfFiles).isEqualTo(10)
            assertThat(syncItem?.numberOfFolders).isEqualTo(5)
            assertThat(syncItem?.totalSizeInBytes).isEqualTo(1024L)
            assertThat(syncItem?.creationTime).isEqualTo(1000L)
        }
    }

    @Test
    fun `test that complete folder info use case returns default values when folder info is null`() =
        runTest {
            val nodeId = NodeId(1234L)
            whenever(getCompleteFolderInfoUseCase(nodeId)).thenReturn(null)
            initViewModel()

            underTest.uiState.test {
                val state = awaitItem()
                val syncItem = state.syncUiItems.find { it.megaStorageNodeId == nodeId }
                assertThat(syncItem).isNotNull()
                assertThat(syncItem?.numberOfFiles).isEqualTo(0)
                assertThat(syncItem?.numberOfFolders).isEqualTo(0)
                assertThat(syncItem?.totalSizeInBytes).isEqualTo(0L)
                assertThat(syncItem?.creationTime).isEqualTo(0L)
            }
        }

    @Test
    fun `test that account detail monitoring triggers over quota check and sync refresh`() =
        runTest {
            val accountLevelDetail = mock<AccountLevelDetail> {
                on { accountType } doReturn AccountType.PRO_I
            }
            val accountDetail = mock<AccountDetail> {
                on { levelDetail } doReturn accountLevelDetail
            }
            whenever(monitorAccountDetailUseCase()).thenReturn(flowOf(accountDetail))
            whenever(isStorageOverQuotaUseCase()).thenReturn(true)

            initViewModel()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isStorageOverQuota).isTrue()
            }
        }

    @Test
    fun `test that sync items maintain expanded state when reloaded`() = runTest {
        val syncUiItem = syncUiItems.first()
        initViewModel()

        // Expand first item
        underTest.handleAction(SyncFoldersAction.CardExpanded(syncUiItem, true))

        // Simulate reload by emitting new data
        whenever(monitorSyncsUseCase()).thenReturn(flow {
            emit(folderPairs)
            awaitCancellation()
        })

        underTest.uiState.test {
            val state = awaitItem()
            val expandedItem = state.syncUiItems.find { it.id == syncUiItem.id }
            assertThat(expandedItem?.expanded).isTrue()
        }
    }

    @Test
    fun `test that stalled issues count is correctly calculated`() = runTest {
        val multipleStalledIssues = listOf(
            StalledIssue(
                syncId = 3L,
                nodeIds = listOf(NodeId(3L)),
                localPaths = listOf("DCIM/photo1.jpg"),
                issueType = StallIssueType.DownloadIssue,
                conflictName = "conflict1",
                nodeNames = listOf("Camera"),
                id = "1_1_0",
            ),
            StalledIssue(
                syncId = 4L,
                nodeIds = listOf(NodeId(4L)),
                localPaths = listOf("Backup/file1.txt"),
                issueType = StallIssueType.UploadIssue,
                conflictName = "conflict2",
                nodeNames = listOf("Backup"),
                id = "2_1_0",
            )
        )
        whenever(monitorStalledIssuesUseCase()).thenReturn(flowOf(multipleStalledIssues))
        initViewModel()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.stalledIssueCount).isEqualTo(2)
        }
    }

    @Test
    fun `test that sync ui items load with zero stalled issues count when monitor stalled issues use case does not emit`() =
        runTest {
            whenever(monitorStalledIssuesUseCase()).thenReturn(flow { awaitCancellation() })
            initViewModel()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isLoading).isFalse()
                assertThat(state.syncUiItems).hasSize(syncUiItems.size)
                assertThat(state.stalledIssueCount).isEqualTo(0)
                assertThat(state.syncUiItems.all { !it.hasStalledIssues }).isTrue()
            }
        }


    @Test
    fun `test that init exposes the card progress in the state`() = runTest {
        whenever(monitorSyncCardProgressUseCase()).thenReturn(flowOf(mapOf(3L to cardProgress())))

        initViewModel()

        underTest.uiState.test {
            assertThat(awaitItem().cardProgress).containsExactly(3L, cardProgress())
        }
    }

    @Test
    fun `test that uiState does not read the folder info again when the card progress updates`() =
        runTest {
            val cardProgressFlow = MutableStateFlow<Map<Long, SyncCardProgress>>(emptyMap())
            whenever(monitorSyncCardProgressUseCase()).thenReturn(cardProgressFlow)
            initViewModel()
            clearInvocations(getCompleteFolderInfoUseCase)

            cardProgressFlow.value = mapOf(3L to cardProgress())

            verifyNoInteractions(getCompleteFolderInfoUseCase)
            assertThat(underTest.uiState.value.cardProgress)
                .containsExactly(3L, cardProgress())
        }

    @Test
    fun `test that init keeps the last card progress when the card progress flow fails`() =
        runTest {
            whenever(monitorSyncCardProgressUseCase()).thenReturn(flow {
                emit(mapOf(3L to cardProgress()))
                throw IllegalStateException("card progress failed")
            })

            initViewModel()

            val state = underTest.uiState.value
            assertThat(state.cardProgress).containsExactly(3L, cardProgress())
            assertThat(state.syncUiItems).isEqualTo(syncUiItems)
        }

    @Test
    fun `test that init enables the sync progress cards when the SyncProgress flag is on`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncProgress)).thenReturn(true)
            initViewModel()

            underTest.uiState.test {
                assertThat(awaitItem().isSyncProgressEnabled).isTrue()
            }
        }

    @Test
    fun `test that init hides the sync progress cards when the SyncProgress flag is off`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncProgress)).thenReturn(false)
            initViewModel()

            underTest.uiState.test {
                assertThat(awaitItem().isSyncProgressEnabled).isFalse()
            }
        }

    @Test
    fun `test that init hides the sync progress cards when the SyncProgress flag read throws`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncProgress))
                .thenThrow(RuntimeException("flag unavailable"))
            initViewModel()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isSyncProgressEnabled).isFalse()
                assertThat(state.syncUiItems).isEqualTo(syncUiItems)
            }
        }

    @Test
    fun `test that pause run clicked pauses a sync through the user pause use case when the card offers pause`() =
        runTest {
            stubSyncProgress(mapOf(3L to cardProgress(SyncPauseAction.Pause)))
            whenever(pauseSyncByUserUseCase(3L)).thenReturn(true)
            initViewModel()

            underTest.handleAction(
                SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING))
            )

            verify(pauseSyncByUserUseCase).invoke(3L)
            verifyNoInteractions(pauseSyncUseCase, setUserPausedSyncsUseCase, resumeSyncByUserUseCase)
        }

    @Test
    fun `test that pause run clicked resumes a sync through the user resume use case when the card offers resume`() =
        runTest {
            stubSyncProgress(mapOf(3L to cardProgress(SyncPauseAction.Resume)))
            whenever(resumeSyncByUserUseCase(3L)).thenReturn(true)
            initViewModel()

            underTest.handleAction(
                SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.PAUSED))
            )

            verify(resumeSyncByUserUseCase).invoke(3L)
            verifyNoInteractions(resumeSyncUseCase, setUserPausedSyncsUseCase, pauseSyncByUserUseCase)
        }

    @Test
    fun `test that pause run clicked marks a sync that only a condition pauses instead of resuming it`() =
        runTest {
            stubSyncProgress(
                mapOf(
                    3L to cardProgress(
                        action = SyncPauseAction.Pause,
                        status = SyncCardStatus.Paused(
                            SyncPauseCause.Condition(SyncPauseReason.NoWifi)
                        ),
                    )
                )
            )
            whenever(pauseSyncByUserUseCase(3L)).thenReturn(true)
            initViewModel()

            underTest.handleAction(
                SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.PAUSED))
            )

            verify(pauseSyncByUserUseCase).invoke(3L)
            verify(resumeSyncUseCase, never()).invoke(any())
            verify(resumeSyncByUserUseCase, never()).invoke(any())
        }

    @Test
    fun `test that pause run clicked uses the old rule when the flag is off`() = runTest {
        stubSyncProgress(mapOf(3L to cardProgress(SyncPauseAction.Resume)), isEnabled = false)
        initViewModel()

        underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING)))

        verify(pauseSyncUseCase).invoke(3L)
        verify(setUserPausedSyncsUseCase).invoke(3L, true)
        verifyNoInteractions(pauseSyncByUserUseCase, resumeSyncByUserUseCase)
    }

    @Test
    fun `test that pause run clicked uses the old rule when the card has no progress yet`() =
        runTest {
            stubSyncProgress(emptyMap())
            initViewModel()

            underTest.handleAction(
                SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.PAUSED))
            )

            verify(resumeSyncUseCase).invoke(3L)
            verify(setUserPausedSyncsUseCase).invoke(3L, false)
            verifyNoInteractions(pauseSyncByUserUseCase, resumeSyncByUserUseCase)
        }

    @Test
    fun `test that pause run clicked uses the old rule when only another sync has progress`() =
        runTest {
            stubSyncProgress(mapOf(4L to cardProgress(SyncPauseAction.Resume)))
            initViewModel()

            underTest.handleAction(
                SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING))
            )

            verify(pauseSyncUseCase).invoke(3L)
            verify(setUserPausedSyncsUseCase).invoke(3L, true)
            verifyNoInteractions(pauseSyncByUserUseCase, resumeSyncByUserUseCase)
        }

    @Test
    fun `test that pause run clicked keeps the state when the user pause use case throws`() =
        runTest {
            stubSyncProgress(mapOf(3L to cardProgress(SyncPauseAction.Pause)))
            whenever(pauseSyncByUserUseCase(3L)).thenThrow(RuntimeException("pause failed"))
            initViewModel()
            val before = underTest.uiState.value.syncUiItems

            underTest.handleAction(
                SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING))
            )

            verify(pauseSyncByUserUseCase).invoke(3L)
            assertThat(underTest.uiState.value.syncUiItems).isEqualTo(before)
        }

    @Test
    fun `test that pause run clicked shows the target action on the card at once`() = runTest {
        stubSyncProgress(mapOf(3L to cardProgress(SyncPauseAction.Pause)))
        whenever(pauseSyncByUserUseCase(3L)).thenReturn(true)
        initViewModel()

        underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING)))

        assertThat(underTest.uiState.value.visibleCardProgress[3L]?.pauseAction)
            .isEqualTo(SyncPauseAction.Resume)
    }

    @Test
    fun `test that pause run clicked is ignored for a sync while its previous request runs`() =
        runTest {
            val gate = CompletableDeferred<Boolean>()
            stubSyncProgress(mapOf(3L to cardProgress(SyncPauseAction.Pause)))
            whenever(pauseSyncByUserUseCase(3L)).doSuspendableAnswer { gate.await() }
            initViewModel()

            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING)))
            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING)))
            gate.complete(false)

            verify(pauseSyncByUserUseCase, times(1)).invoke(3L)
            verifyNoInteractions(resumeSyncByUserUseCase)
        }

    @Test
    fun `test that pause run clicked clears the target when the card progress settles`() =
        runTest {
            val cardProgressFlow = MutableStateFlow(mapOf(3L to cardProgress(SyncPauseAction.Pause)))
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncProgress)).thenReturn(true)
            whenever(monitorSyncCardProgressUseCase()).thenReturn(cardProgressFlow)
            whenever(pauseSyncByUserUseCase(3L)).thenReturn(true)
            whenever(resumeSyncByUserUseCase(3L)).thenReturn(true)
            initViewModel()

            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING)))
            cardProgressFlow.value = mapOf(3L to cardProgress(SyncPauseAction.Resume))
            advanceTimeBy(TOGGLE_TAP_GUARD.inWholeMilliseconds)
            runCurrent()
            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.PAUSED)))

            verify(pauseSyncByUserUseCase).invoke(3L)
            verify(resumeSyncByUserUseCase).invoke(3L)
            assertThat(underTest.uiState.value.visibleCardProgress[3L]?.pauseAction)
                .isEqualTo(SyncPauseAction.Pause)
        }

    @Test
    fun `test that pause run clicked ignores a second tap within the tap guard when the card progress settles at once`() =
        runTest {
            val cardProgressFlow = MutableStateFlow(mapOf(3L to cardProgress(SyncPauseAction.Pause)))
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncProgress)).thenReturn(true)
            whenever(monitorSyncCardProgressUseCase()).thenReturn(cardProgressFlow)
            whenever(pauseSyncByUserUseCase(3L)).thenReturn(true)
            whenever(resumeSyncByUserUseCase(3L)).thenReturn(true)
            initViewModel()

            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING)))
            cardProgressFlow.value = mapOf(3L to cardProgress(SyncPauseAction.Resume))
            advanceTimeBy(265)
            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.PAUSED)))

            verify(pauseSyncByUserUseCase, times(1)).invoke(3L)
            verifyNoInteractions(resumeSyncByUserUseCase)
        }

    @Test
    fun `test that pause run clicked ignores a second tap within the tap guard when the request wrote nothing`() =
        runTest {
            stubSyncProgress(mapOf(3L to cardProgress(SyncPauseAction.Pause)))
            whenever(pauseSyncByUserUseCase(3L)).thenReturn(false)
            initViewModel()

            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING)))
            advanceTimeBy(265)
            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING)))

            verify(pauseSyncByUserUseCase, times(1)).invoke(3L)
        }

    @Test
    fun `test that pause run clicked accepts a tap after the tap guard`() =
        runTest {
            val cardProgressFlow = MutableStateFlow(mapOf(3L to cardProgress(SyncPauseAction.Pause)))
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncProgress)).thenReturn(true)
            whenever(monitorSyncCardProgressUseCase()).thenReturn(cardProgressFlow)
            whenever(pauseSyncByUserUseCase(3L)).thenReturn(true)
            whenever(resumeSyncByUserUseCase(3L)).thenReturn(true)
            initViewModel()

            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING)))
            cardProgressFlow.value = mapOf(3L to cardProgress(SyncPauseAction.Resume))
            advanceTimeBy(TOGGLE_TAP_GUARD.inWholeMilliseconds)
            runCurrent()
            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.PAUSED)))

            verify(pauseSyncByUserUseCase, times(1)).invoke(3L)
            verify(resumeSyncByUserUseCase, times(1)).invoke(3L)
        }

    @Test
    fun `test that pause run clicked shows the card action again when the settle wait times out`() =
        runTest {
            stubSyncProgress(mapOf(3L to cardProgress(SyncPauseAction.Pause)))
            whenever(pauseSyncByUserUseCase(3L)).thenReturn(true)
            initViewModel()

            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING)))
            advanceTimeBy(TOGGLE_SETTLE_TIMEOUT.inWholeMilliseconds + 1)
            runCurrent()

            assertThat(underTest.uiState.value.visibleCardProgress[3L]?.pauseAction)
                .isEqualTo(SyncPauseAction.Pause)
            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING)))
            verify(pauseSyncByUserUseCase, times(2)).invoke(3L)
        }

    @Test
    fun `test that pause run clicked shows the card action at once when the request wrote nothing`() =
        runTest {
            stubSyncProgress(mapOf(3L to cardProgress(SyncPauseAction.Pause)))
            whenever(pauseSyncByUserUseCase(3L)).thenReturn(false)
            initViewModel()

            underTest.handleAction(SyncFoldersAction.PauseRunClicked(getSyncUiItem(SyncStatus.SYNCING)))

            assertThat(underTest.uiState.value.visibleCardProgress[3L]?.pauseAction)
                .isEqualTo(SyncPauseAction.Pause)
        }

    @Test
    fun `test that card expanded still expands the card when the sync progress flag is on`() =
        runTest {
            stubSyncProgress(mapOf(3L to cardProgress(SyncPauseAction.Pause)))
            initViewModel()

            underTest.handleAction(SyncFoldersAction.CardExpanded(syncUiItems.first(), true))

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isSyncProgressEnabled).isTrue()
                assertThat(state.syncUiItems.first { it.id == 3L }.expanded).isTrue()
            }
        }

    private suspend fun stubSyncProgress(
        cardProgress: Map<Long, SyncCardProgress>,
        isEnabled: Boolean = true,
    ) {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SyncProgress)).thenReturn(isEnabled)
        whenever(monitorSyncCardProgressUseCase()).thenReturn(flow {
            emit(cardProgress)
            awaitCancellation()
        })
    }

    private fun cardProgress(
        action: SyncPauseAction = SyncPauseAction.Pause,
        status: SyncCardStatus = SyncCardStatus.Updating,
    ) = SyncCardProgress(
        status = status,
        percent = 42,
        itemsLeft = 7,
        uploadSpeed = 300L,
        downloadSpeed = null,
        pauseAction = action,
    )

    private fun getSyncUiItem(status: SyncStatus): SyncUiItem = SyncUiItem(
        id = 3L,
        syncType = SyncType.TYPE_TWOWAY,
        folderPairName = "folderPair",
        status = status,
        deviceStoragePath = "DCIM",
        megaStoragePath = "photos",
        megaStorageNodeId = NodeId(1234L),
        hasStalledIssues = false,
        expanded = false,
        uriPath = UriPath("content://com.android.externalstorage.documents/document/primary%3ADCIM"),
    )

    private fun initViewModel() {
        underTest = SyncFoldersViewModel(
            syncUiItemMapper = syncUiItemMapper,
            removeFolderPairUseCase = removeFolderPairUseCase,
            monitorSyncsUseCase = monitorSyncsUseCase,
            resumeSyncUseCase = resumeSyncUseCase,
            pauseSyncUseCase = pauseSyncUseCase,
            monitorStalledIssuesUseCase = monitorStalledIssuesUseCase,
            setUserPausedSyncsUseCase = setUserPausedSyncsUseCase,
            refreshSyncUseCase = refreshSyncUseCase,
            getBatteryInfoUseCase = getBatteryInfoUseCase,
            monitorBatteryInfoUseCase = monitorBatteryInfoUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            getNodePathByIdUseCase = getNodePathByIdUseCase,
            getCompleteFolderInfoUseCase = getCompleteFolderInfoUseCase,
            isStorageOverQuotaUseCase = isStorageOverQuotaUseCase,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            getRootNodeUseCase = getRootNodeUseCase,
            stopBackupUseCase = stopBackupUseCase,
            getCameraUploadsBackupUseCase = getCameraUploadsBackupUseCase,
            getMediaUploadsBackupUseCase = getMediaUploadsBackupUseCase,
            monitorCameraUploadsSettingsActionsUseCase = monitorCameraUploadsSettingsActionsUseCase,
            monitorCameraUploadsStatusInfoUseCase = monitorCameraUploadsStatusInfoUseCase,
            getPrimaryFolderNodeUseCase = getPrimaryFolderNodeUseCase,
            getPrimaryFolderPathUseCase = getPrimaryFolderPathUseCase,
            getSecondaryFolderNodeUseCase = getSecondaryFolderNodeUseCase,
            getSecondaryFolderPathUseCase = getSecondaryFolderPathUseCase,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            getPrimarySyncHandleUseCase = getPrimarySyncHandleUseCase,
            getSecondarySyncHandleUseCase = getSecondarySyncHandleUseCase,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            changeSyncLocalRootUseCase = changeSyncLocalRootUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            monitorSelectedMegaFolderUseCase = monitorSelectedMegaFolderUseCase,
            clearSelectedMegaFolderUseCase = clearSelectedMegaFolderUseCase,
            monitorSyncPauseReasonUseCase = monitorSyncPauseReasonUseCase,
            monitorSyncCardProgressUseCase = monitorSyncCardProgressUseCase,
            pauseSyncByUserUseCase = pauseSyncByUserUseCase,
            resumeSyncByUserUseCase = resumeSyncByUserUseCase,
            getBackgroundExecutionStateUseCase = getBackgroundExecutionStateUseCase,
        )
    }

    private fun backgroundExecutionState(
        isIgnoringBatteryOptimizations: Boolean,
        isBackgroundRestricted: Boolean = false,
    ) = BackgroundExecutionState(
        isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
        isBackgroundRestricted = isBackgroundRestricted,
        standbyBucket = AppStandbyBucket.Active,
        isPowerSaveMode = false,
        isDeviceIdleMode = false,
    )
}
