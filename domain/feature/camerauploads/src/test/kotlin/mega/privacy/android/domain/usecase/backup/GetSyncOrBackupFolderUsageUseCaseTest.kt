package mega.privacy.android.domain.usecase.backup

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.backup.BackupInfo
import mega.privacy.android.domain.entity.backup.BackupInfoType
import mega.privacy.android.domain.entity.node.FolderUsageResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeRelationship
import mega.privacy.android.domain.usecase.node.DetermineNodeRelationshipUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetSyncOrBackupFolderUsageUseCaseTest {

    private lateinit var underTest: GetSyncOrBackupFolderUsageUseCase

    private val getBackupInfoUseCase = mock<GetBackupInfoUseCase>()
    private val getDeviceIdUseCase = mock<GetDeviceIdUseCase>()
    private val determineNodeRelationshipUseCase = mock<DetermineNodeRelationshipUseCase>()

    private val nodeId = NodeId(1L)
    private val rootHandle = NodeId(2L)

    @BeforeAll
    fun setUp() {
        underTest = GetSyncOrBackupFolderUsageUseCase(
            getBackupInfoUseCase = getBackupInfoUseCase,
            getDeviceIdUseCase = getDeviceIdUseCase,
            determineNodeRelationshipUseCase = determineNodeRelationshipUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getBackupInfoUseCase, getDeviceIdUseCase, determineNodeRelationshipUseCase)
    }

    @ParameterizedTest(name = "relationship {0} returns {1}")
    @MethodSource("provideRelationships")
    fun `test that invoke returns the usage of a sync of this device`(
        relationship: NodeRelationship,
        expected: FolderUsageResult,
    ) = runTest {
        whenever(getDeviceIdUseCase()).thenReturn(CURRENT_DEVICE_ID)
        val backups = listOf(backupInfo(BackupInfoType.TWO_WAY_SYNC, CURRENT_DEVICE_ID))
        whenever(getBackupInfoUseCase()).thenReturn(backups)
        whenever(determineNodeRelationshipUseCase(nodeId, rootHandle)).thenReturn(relationship)

        assertThat(underTest(nodeId)).isEqualTo(expected)
    }

    private fun provideRelationships() = listOf(
        Arguments.of(NodeRelationship.ExactMatch, FolderUsageResult.UsedBySyncOrBackup(BACKUP_NAME)),
        Arguments.of(
            NodeRelationship.TargetIsAncestor,
            FolderUsageResult.UsedBySyncOrBackupChild(BACKUP_NAME),
        ),
        Arguments.of(
            NodeRelationship.TargetIsDescendant,
            FolderUsageResult.UsedBySyncOrBackupParent(BACKUP_NAME),
        ),
        Arguments.of(NodeRelationship.NoMatch, FolderUsageResult.NotUsed),
    )

    @ParameterizedTest(name = "type {0}")
    @EnumSource(
        value = BackupInfoType::class,
        names = ["TWO_WAY_SYNC", "BACKUP_UPLOAD", "UP_SYNC", "DOWN_SYNC"],
    )
    fun `test that invoke checks every sync or backup type of this device`(
        type: BackupInfoType,
    ) = runTest {
        whenever(getDeviceIdUseCase()).thenReturn(CURRENT_DEVICE_ID)
        val backups = listOf(backupInfo(type, CURRENT_DEVICE_ID))
        whenever(getBackupInfoUseCase()).thenReturn(backups)
        whenever(determineNodeRelationshipUseCase(nodeId, rootHandle))
            .thenReturn(NodeRelationship.ExactMatch)

        assertThat(underTest(nodeId)).isEqualTo(FolderUsageResult.UsedBySyncOrBackup(BACKUP_NAME))
    }

    @ParameterizedTest(name = "type {0}")
    @EnumSource(value = BackupInfoType::class, names = ["CAMERA_UPLOADS", "MEDIA_UPLOADS"])
    fun `test that invoke returns NotUsed when the folder is used by Camera Uploads`(
        type: BackupInfoType,
    ) = runTest {
        whenever(getDeviceIdUseCase()).thenReturn(CURRENT_DEVICE_ID)
        val backups = listOf(backupInfo(type, CURRENT_DEVICE_ID))
        whenever(getBackupInfoUseCase()).thenReturn(backups)

        assertThat(underTest(nodeId)).isEqualTo(FolderUsageResult.NotUsed)
        verify(determineNodeRelationshipUseCase, never()).invoke(any(), any())
    }

    @Test
    fun `test that invoke returns NotUsed when the sync belongs to another device`() = runTest {
        whenever(getDeviceIdUseCase()).thenReturn(CURRENT_DEVICE_ID)
        val backups = listOf(backupInfo(BackupInfoType.TWO_WAY_SYNC, "otherDevice"))
        whenever(getBackupInfoUseCase()).thenReturn(backups)

        assertThat(underTest(nodeId)).isEqualTo(FolderUsageResult.NotUsed)
        verify(determineNodeRelationshipUseCase, never()).invoke(any(), any())
    }

    @Test
    fun `test that invoke returns NotUsed when the device id is unknown`() = runTest {
        whenever(getDeviceIdUseCase()).thenReturn(null)

        assertThat(underTest(nodeId)).isEqualTo(FolderUsageResult.NotUsed)
        verify(getBackupInfoUseCase, never()).invoke()
    }

    private fun backupInfo(type: BackupInfoType, deviceId: String) = mock<BackupInfo> {
        on { this.type }.thenReturn(type)
        on { this.deviceId }.thenReturn(deviceId)
        on { this.rootHandle }.thenReturn(rootHandle)
        on { this.name }.thenReturn(BACKUP_NAME)
    }

    private companion object {
        const val CURRENT_DEVICE_ID = "currentDevice"
        const val BACKUP_NAME = "Backup"
    }
}
