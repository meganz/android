package mega.privacy.android.feature.devicecenter.ui.menu

import com.google.common.truth.Truth.assertThat
import dagger.Lazy
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.nodecomponents.menu.menuaction.ManageSyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.MoveMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.PauseBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.PauseSyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveBackupFolderMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RenameMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ResumeBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ResumeSyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.StopBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.StopSyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.SyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuitem.ManageSyncBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.MoveBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.PauseBackupBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.PauseSyncBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.RemoveBackupFolderBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.RenameBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.ResumeBackupBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.ResumeSyncBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.StopBackupBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.StopSyncBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.SyncBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.provider.NodeMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.sync.NodeSync
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.usecase.backup.IsDeconfiguredBackupFolderUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetPrimarySyncHandleUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetSecondaryFolderNodeUseCase
import mega.privacy.android.domain.usecase.chat.GetMyChatsFilesFolderIdUseCase
import mega.privacy.android.domain.usecase.sync.GetControllableSyncUseCase
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER_OTHER_DEVICE
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import kotlin.reflect.KClass

/**
 * Evaluates the Device centre providers with the options that decide the menu of each kind of
 * folder row: the sync controls, the read-only options and the Device centre options.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DeviceCenterMenuOptionsProvidersTest {

    private val getControllableSyncUseCase = mock<GetControllableSyncUseCase>()
    private val isDeconfiguredBackupFolderUseCase = mock<IsDeconfiguredBackupFolderUseCase>()
    private val getPrimarySyncHandleUseCase = mock<GetPrimarySyncHandleUseCase>()
    private val getSecondaryFolderNodeUseCase = mock<GetSecondaryFolderNodeUseCase>()
    private val getMyChatsFilesFolderIdUseCase = mock<GetMyChatsFilesFolderIdUseCase>()

    private val cloudDriveOptions: Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> = setOf(
        SyncBottomSheetMenuItem(
            menuAction = SyncMenuAction(),
            getCameraUploadsFolderHandleUseCase = getPrimarySyncHandleUseCase,
            getMediaUploadsFolderHandleUseCase = getSecondaryFolderNodeUseCase,
            getMyChatsFilesFolderIdUseCase = getMyChatsFilesFolderIdUseCase,
        ),
        RenameBottomSheetMenuItem(RenameMenuAction()),
        MoveBottomSheetMenuItem(MoveMenuAction()),
        PauseSyncBottomSheetMenuItem(PauseSyncMenuAction(), getControllableSyncUseCase),
        ResumeSyncBottomSheetMenuItem(ResumeSyncMenuAction(), getControllableSyncUseCase),
        PauseBackupBottomSheetMenuItem(PauseBackupMenuAction(), getControllableSyncUseCase),
        ResumeBackupBottomSheetMenuItem(ResumeBackupMenuAction(), getControllableSyncUseCase),
        StopSyncBottomSheetMenuItem(StopSyncMenuAction(), getControllableSyncUseCase),
        StopBackupBottomSheetMenuItem(StopBackupMenuAction(), getControllableSyncUseCase),
        RemoveBackupFolderBottomSheetMenuItem(
            RemoveBackupFolderMenuAction(),
            isDeconfiguredBackupFolderUseCase,
        ),
    )

    private val thisDeviceProvider = DeviceCenterMenuOptionsProvider(
        cloudDriveOptions = { cloudDriveOptions },
        manageSyncMenuItem = {
            ManageSyncBottomSheetMenuItem(ManageSyncMenuAction(), getControllableSyncUseCase)
        },
    )
    private val otherDeviceProvider = OtherDeviceFolderMenuOptionsProvider(
        cloudDriveOptions = { cloudDriveOptions },
        removeConnectionMenuItem = Lazy { RemoveConnectionBottomSheetMenuItem(RemoveConnectionMenuAction()) },
    )

    @BeforeEach
    fun resetMocks() = runTest {
        reset(
            getControllableSyncUseCase,
            isDeconfiguredBackupFolderUseCase,
            getPrimarySyncHandleUseCase,
            getSecondaryFolderNodeUseCase,
            getMyChatsFilesFolderIdUseCase,
        )
        whenever(getControllableSyncUseCase(any())).thenReturn(null)
        whenever(isDeconfiguredBackupFolderUseCase(any())).thenReturn(false)
        whenever(getPrimarySyncHandleUseCase()).thenReturn(-1L)
        whenever(getSecondaryFolderNodeUseCase()).thenReturn(null)
        whenever(getMyChatsFilesFolderIdUseCase()).thenReturn(null)
    }

    @Test
    fun `test that the providers claim the Device centre sources`() {
        assertThat(thisDeviceProvider.supportedSourceType).isEqualTo(NodeSourceType.DEVICE_CENTER)
        assertThat(otherDeviceProvider.supportedSourceType)
            .isEqualTo(NodeSourceType.DEVICE_CENTER_OTHER_DEVICE)
    }

    @Test
    fun `test that a sync root of this device shows the sync controls and the cloud options`() =
        runTest {
            val folder = folder(isSynced = true)
            whenever(getControllableSyncUseCase(folder)).thenReturn(sync(SyncType.TYPE_TWOWAY))

            assertThat(visibleActions(thisDeviceProvider, folder, isInBackups = false))
                .containsExactly(
                    RenameMenuAction::class,
                    MoveMenuAction::class,
                    PauseSyncMenuAction::class,
                    StopSyncMenuAction::class,
                    ManageSyncMenuAction::class,
                )
        }

    @Test
    fun `test that a backup root of this device shows only the backup controls`() = runTest {
        val folder = folder(isSynced = true)
        whenever(getControllableSyncUseCase(folder)).thenReturn(sync(SyncType.TYPE_BACKUP))

        assertThat(visibleActions(thisDeviceProvider, folder, isInBackups = true))
            .containsExactly(PauseBackupMenuAction::class, StopBackupMenuAction::class)
    }

    @Test
    fun `test that an orphaned backup folder of this device shows Remove backup folder`() =
        runTest {
            val folder = folder(isSynced = false)
            whenever(isDeconfiguredBackupFolderUseCase(folder)).thenReturn(true)

            assertThat(visibleActions(thisDeviceProvider, folder, isInBackups = true))
                .containsExactly(RemoveBackupFolderMenuAction::class)
        }

    @Test
    fun `test that the camera uploads folder of this device shows no sync option`() = runTest {
        val folder = folder(isSynced = false)
        whenever(getPrimarySyncHandleUseCase()).thenReturn(FOLDER_HANDLE)

        assertThat(visibleActions(thisDeviceProvider, folder, isInBackups = false))
            .containsExactly(RenameMenuAction::class, MoveMenuAction::class)
    }

    @Test
    fun `test that a backup folder of another device shows Remove connection`() = runTest {
        val folder = folder(isSynced = false)

        assertThat(
            visibleActions(
                provider = otherDeviceProvider,
                folder = folder,
                isInBackups = true,
                sourceType = NodeSourceType.DEVICE_CENTER_OTHER_DEVICE,
            )
        ).containsExactly(RemoveConnectionMenuAction::class)
    }

    @Test
    fun `test that a sync folder of another device shows Remove connection and the cloud options`() =
        runTest {
            val folder = folder(isSynced = false)

            assertThat(
                visibleActions(
                    provider = otherDeviceProvider,
                    folder = folder,
                    isInBackups = false,
                    sourceType = NodeSourceType.DEVICE_CENTER_OTHER_DEVICE,
                )
            ).containsExactly(
                SyncMenuAction::class,
                RenameMenuAction::class,
                MoveMenuAction::class,
                RemoveConnectionMenuAction::class,
            )
        }

    private fun folder(isSynced: Boolean) = mock<TypedFolderNode> {
        on { id }.thenReturn(NodeId(FOLDER_HANDLE))
        on { this.isSynced }.thenReturn(isSynced)
        on { isTakenDown }.thenReturn(false)
        on { isNodeKeyDecrypted }.thenReturn(true)
        on { isS4Container }.thenReturn(false)
        on { isIncomingShare }.thenReturn(false)
    }

    private fun sync(type: SyncType) =
        NodeSync(syncId = 7L, type = type, isPausedByUser = false, canPause = true)

    private suspend fun visibleActions(
        provider: NodeMenuOptionsProvider,
        folder: TypedFolderNode,
        isInBackups: Boolean,
        sourceType: NodeSourceType = NodeSourceType.DEVICE_CENTER,
    ): List<KClass<out MenuActionWithIcon>> = provider.getBottomSheetOptions()
        .filter {
            it.shouldDisplay(
                isNodeInRubbish = false,
                accessPermission = if (isInBackups) AccessPermission.READ else AccessPermission.OWNER,
                isInBackups = isInBackups,
                node = folder,
                isConnected = true,
                nodeSourceType = sourceType,
            )
        }
        .map { it.menuAction::class }

    companion object {
        private const val FOLDER_HANDLE = 123L
    }
}
