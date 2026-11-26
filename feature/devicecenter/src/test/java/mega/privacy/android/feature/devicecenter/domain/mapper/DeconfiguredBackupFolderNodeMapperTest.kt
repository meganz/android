package mega.privacy.android.feature.devicecenter.domain.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.backup.BackupInfoType
import mega.privacy.android.domain.entity.backup.BackupInfoUserAgent
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.feature.devicecenter.domain.entity.DeviceFolderNode
import mega.privacy.android.feature.devicecenter.domain.entity.DeviceFolderStatus
import mega.privacy.android.feature.devicecenter.domain.usecase.mapper.DeconfiguredBackupFolderNodeMapper
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

internal class DeconfiguredBackupFolderNodeMapperTest {

    private val underTest = DeconfiguredBackupFolderNodeMapper()

    @Test
    fun `test that invoke maps the folder to an inactive backup folder of the device`() {
        val folder = mock<FolderNode> {
            on { id }.thenReturn(NodeId(123L))
            on { name }.thenReturn("bkp-20261009-1559")
        }

        assertThat(underTest(folder)).isEqualTo(
            DeviceFolderNode(
                id = "123",
                name = "bkp-20261009-1559",
                status = DeviceFolderStatus.Inactive,
                rootHandle = NodeId(123L),
                localFolderPath = "",
                type = BackupInfoType.BACKUP_UPLOAD,
                userAgent = BackupInfoUserAgent.ANDROID,
            )
        )
    }
}
