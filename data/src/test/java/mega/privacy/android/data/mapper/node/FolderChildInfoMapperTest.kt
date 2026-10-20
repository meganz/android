package mega.privacy.android.data.mapper.node

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.FolderChildInfo
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaFolderChildInfo
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FolderChildInfoMapperTest {

    private val underTest = FolderChildInfoMapper()

    private fun sdkInfo(
        error: Int = MegaError.API_OK,
        total: Int = 10,
        files: Int = 7,
        folders: Int = 3,
        media: Int = 0,
    ) = mock<MegaFolderChildInfo> {
        on { this.error } doReturn error
        on { totalNum } doReturn total
        on { numFiles } doReturn files
        on { numFolders } doReturn folders
        on { getNumByMimeType(MegaApiJava.FILE_TYPE_ALL_VISUAL_MEDIA) } doReturn media
    }

    @Test
    fun `test that the counts are mapped without media when they were not requested`() {
        val actual = underTest(info = sdkInfo(), hasMediaCounts = false)

        assertThat(actual).isEqualTo(
            FolderChildInfo(total = 10, files = 7, folders = 3, mediaFiles = null)
        )
        assertThat(actual?.hasMedia).isNull()
    }

    @Test
    fun `test that the visual media count is kept when media counts were requested`() {
        val actual = underTest(info = sdkInfo(media = 6), hasMediaCounts = true)

        assertThat(actual?.mediaFiles).isEqualTo(6)
        assertThat(actual?.hasMedia).isTrue()
    }

    @Test
    fun `test that a folder without photos or videos has no media`() {
        val actual = underTest(info = sdkInfo(), hasMediaCounts = true)

        assertThat(actual?.mediaFiles).isEqualTo(0)
        assertThat(actual?.hasMedia).isFalse()
    }

    @Test
    fun `test that a media count the SDK did not answer reads as none`() {
        val actual = underTest(info = sdkInfo(media = -1), hasMediaCounts = true)

        assertThat(actual?.mediaFiles).isEqualTo(0)
        assertThat(actual?.hasMedia).isFalse()
    }

    @Test
    fun `test that an SDK error maps to null so that it is not read as an empty folder`() {
        val actual = underTest(info = sdkInfo(error = MegaError.API_ENOENT), hasMediaCounts = true)

        assertThat(actual).isNull()
    }

    @Test
    fun `test that no counts map to null`() {
        assertThat(underTest(info = null, hasMediaCounts = true)).isNull()
    }
}
