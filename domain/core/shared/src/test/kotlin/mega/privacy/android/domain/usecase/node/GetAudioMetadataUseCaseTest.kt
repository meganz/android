package mega.privacy.android.domain.usecase.node

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.mediaplayer.AudioMetadata
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.repository.FileSystemRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File
import kotlin.time.Duration.Companion.seconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetAudioMetadataUseCaseTest {

    private lateinit var underTest: GetAudioMetadataUseCase

    private val getNodeContentUriUseCase = mock<GetNodeContentUriUseCase>()
    private val fileSystemRepository = mock<FileSystemRepository>()

    private val audioNode = mock<TypedFileNode> {
        on { type }.thenReturn(AudioFileTypeInfo("audio/mpeg", "mp3", 200.seconds))
    }
    private val metadata = AudioMetadata(title = "Title", artist = "Artist", album = "Album")

    @BeforeAll
    fun setUp() {
        underTest = GetAudioMetadataUseCase(
            getNodeContentUriUseCase = getNodeContentUriUseCase,
            fileSystemRepository = fileSystemRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getNodeContentUriUseCase, fileSystemRepository)
    }

    @Test
    fun `test that invoke returns null without reading when the node is not audio`() = runTest {
        val pdfNode = mock<TypedFileNode> { on { type }.thenReturn(PdfFileTypeInfo) }

        assertThat(underTest(pdfNode)).isNull()
        verifyNoInteractions(getNodeContentUriUseCase, fileSystemRepository)
    }

    @Test
    fun `test that invoke reads the local file when the node has a local copy`() = runTest {
        val file = File("/storage/song.mp3")
        whenever(getNodeContentUriUseCase(audioNode)).thenReturn(NodeContentUri.LocalContentUri(file))
        whenever(fileSystemRepository.getAudioMetadata(file.absolutePath)).thenReturn(metadata)

        assertThat(underTest(audioNode)).isEqualTo(metadata)
        verify(fileSystemRepository, never()).getAudioMetadataFromUrl(any())
    }

    @Test
    fun `test that invoke reads the streaming url when the node has no local copy`() = runTest {
        whenever(getNodeContentUriUseCase(audioNode))
            .thenReturn(NodeContentUri.RemoteContentUri(URL, shouldStopHttpSever = true))
        whenever(fileSystemRepository.getAudioMetadataFromUrl(URL)).thenReturn(metadata)

        assertThat(underTest(audioNode)).isEqualTo(metadata)
        verify(fileSystemRepository, never()).getAudioMetadata(any())
    }
}

private const val URL = "http://127.0.0.1:4443/song.mp3"
