package mega.privacy.android.domain.usecase.offline

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.mediaplayer.AudioMetadata
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.repository.FileSystemRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import kotlin.time.Duration.Companion.seconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetOfflineAudioMetadataUseCaseTest {

    private lateinit var underTest: GetOfflineAudioMetadataUseCase

    private val fileSystemRepository = mock<FileSystemRepository>()

    private val nodeInfo = OtherOfflineNodeInformation(
        id = 1,
        path = "/",
        name = "song.mp3",
        handle = "123",
        isFolder = false,
        lastModifiedTime = null,
        parentId = -1,
    )

    @BeforeAll
    fun setUp() {
        underTest = GetOfflineAudioMetadataUseCase(fileSystemRepository = fileSystemRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(fileSystemRepository)
    }

    @Test
    fun `test that invoke returns null without reading when the file is not audio`() = runTest {
        val pdf = OfflineFileInformation(
            nodeInfo = nodeInfo,
            fileTypeInfo = PdfFileTypeInfo,
            absolutePath = PATH,
        )

        assertThat(underTest(pdf)).isNull()
        verifyNoInteractions(fileSystemRepository)
    }

    @Test
    fun `test that invoke returns null without reading when the file type is unknown`() = runTest {
        val unknown = OfflineFileInformation(nodeInfo = nodeInfo, absolutePath = PATH)

        assertThat(underTest(unknown)).isNull()
        verifyNoInteractions(fileSystemRepository)
    }

    @Test
    fun `test that invoke reads the offline copy when the file is audio`() = runTest {
        val metadata = AudioMetadata(title = "Title", artist = "Artist", album = "Album")
        val audio = OfflineFileInformation(
            nodeInfo = nodeInfo,
            fileTypeInfo = AudioFileTypeInfo("audio/mpeg", "mp3", 200.seconds),
            absolutePath = PATH,
        )
        whenever(fileSystemRepository.getAudioMetadata(PATH)).thenReturn(metadata)

        assertThat(underTest(audio)).isEqualTo(metadata)
    }
}

private const val PATH = "/data/offline/song.mp3"
