package mega.privacy.android.feature.sync.ui.mapper.stalledissue

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class UserFacingCloudPathMapperTest {

    private val underTest = UserFacingCloudPathMapper()

    @Test
    fun `test that invoke starts a backup path at the backup folder`() {
        assertThat(underTest("//in/Backups/BwOeQALCaKTdGf5fHloGOfdQ/BackupC/deep/d1/file.txt"))
            .isEqualTo("/BackupC/deep/d1/file.txt")
    }

    @Test
    fun `test that invoke returns the root when the path is the device folder`() {
        assertThat(underTest("//in/Backups/BwOeQALCaKTdGf5fHloGOfdQ")).isEqualTo("/")
    }

    @Test
    fun `test that invoke does not change a cloud drive path`() {
        assertThat(underTest("/SPQA_SyncA/folder/file.txt")).isEqualTo("/SPQA_SyncA/folder/file.txt")
    }

    @Test
    fun `test that invoke does not change a path that only contains the vault name`() {
        assertThat(underTest("/in/Backups/file.txt")).isEqualTo("/in/Backups/file.txt")
    }
}
