package mega.privacy.android.core.nodecomponents.components.offline

import android.content.Intent
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.mapper.NodeContentUriIntentMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeShareContentUrisIntentMapper
import mega.privacy.android.core.sharedcomponents.snackbar.SnackBarHandler
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.UnknownFileTypeInfo
import mega.privacy.android.domain.entity.UrlFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.ZipFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeShareContentUri
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.usecase.GetPathFromNodeContentUseCase
import mega.privacy.android.domain.usecase.favourites.GetOfflineFileUseCase
import mega.privacy.android.domain.usecase.node.ExportNodesUseCase
import mega.privacy.android.domain.usecase.node.GetFileTypeInfoByContentFromPathUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineFilesUseCase
import mega.privacy.android.shared.nodes.R as NodesR
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import java.io.File
import java.util.stream.Stream
import kotlin.time.Duration

@ExtendWith(CoroutineMainDispatcherExtension::class)
@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class OfflineNodeActionsViewModelTest {
    private val getOfflineFileUseCase: GetOfflineFileUseCase = mock()
    private val getOfflineFilesUseCase: GetOfflineFilesUseCase = mock()
    private val getFileTypeInfoByContentFromPathUseCase: GetFileTypeInfoByContentFromPathUseCase =
        mock()
    private val exportNodesUseCase: ExportNodesUseCase = mock()
    private val getPathFromNodeContentUseCase: GetPathFromNodeContentUseCase = mock()
    private val snackBarHandler: SnackBarHandler = mock()
    private val nodeContentUriIntentMapper: NodeContentUriIntentMapper = mock()
    private val nodeShareContentUrisIntentMapper: NodeShareContentUrisIntentMapper = mock()

    private lateinit var underTest: OfflineNodeActionsViewModel

    @BeforeEach
    fun setUp() {
        runBlocking {
            stubCommon()
        }
        initViewModel()
    }

    private suspend fun stubCommon() {
        whenever(getOfflineFilesUseCase(any())).thenReturn(mapOf())
        whenever(exportNodesUseCase(any(), any())).thenReturn(mapOf())
    }

    private fun initViewModel() {
        underTest = OfflineNodeActionsViewModel(
            getOfflineFileUseCase = getOfflineFileUseCase,
            getOfflineFilesUseCase = getOfflineFilesUseCase,
            getFileTypeInfoByContentFromPathUseCase = getFileTypeInfoByContentFromPathUseCase,
            exportNodesUseCase = exportNodesUseCase,
            getPathFromNodeContentUseCase = getPathFromNodeContentUseCase,
            getOfflineFileInformationByIdUseCase = mock(),
            snackBarHandler = snackBarHandler,
            nodeContentUriIntentMapper = nodeContentUriIntentMapper,
            nodeShareContentUrisIntentMapper = nodeShareContentUrisIntentMapper,
        )
    }

    @Test
    fun `test that handleShareOfflineNodes emits shareFilesEvent when all nodes are files`() =
        runTest {
            val file = mock<File>()
            val nodeInfo = mock<OtherOfflineNodeInformation>()
            val offlineFileInformation: OfflineFileInformation = mock {
                on { this.nodeInfo } doReturn nodeInfo
                on { id } doReturn 123
                on { isFolder } doReturn false
                on { handle } doReturn "123"
                on { path } doReturn "path"
                on { name } doReturn "name"
                on { isFolder } doReturn false
                on { lastModifiedTime } doReturn null
                on { parentId } doReturn -1
            }
            whenever(getOfflineFilesUseCase(listOf(nodeInfo))).thenReturn(
                mapOf(123 to file)
            )

            underTest.handleShareOfflineNodes(listOf(offlineFileInformation), true)
            verify(getOfflineFilesUseCase).invoke(any())

            underTest.uiState.test {
                val res = awaitItem()
                assertThat(res.shareFilesEvent)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat((res.shareFilesEvent as StateEventWithContentTriggered).content)
                    .containsExactly(file)
            }
        }

    @Test
    fun `test that handleShareOfflineNodes calls exportNodesUseCase when a node is folder and online`() =
        runTest {
            val offlineFileInformation: OfflineFileInformation = mock()
            whenever(offlineFileInformation.isFolder).thenReturn(true)
            whenever(offlineFileInformation.handle).thenReturn("123")
            underTest.handleShareOfflineNodes(listOf(offlineFileInformation), true)
            verify(exportNodesUseCase).invoke(any(), any())
        }

    @Test
    fun `test that sharesNodeLinksEvent is sent with correct title and formatted links when node is folder`() =
        runTest {
            val offlineFileInformation = mock<OfflineFileInformation> {
                on { name } doReturn "name1"
                on { isFolder } doReturn true
                on { handle } doReturn "123"
            }
            val offlineFileInformation2: OfflineFileInformation = mock<OfflineFileInformation> {
                on { name } doReturn "name2"
                on { isFolder } doReturn true
                on { handle } doReturn "456"
            }
            whenever(
                exportNodesUseCase(
                    listOf(123, 456),
                    "OfflineNodeActionsViewModel"
                )
            ).thenReturn(
                mapOf(
                    123L to "link1",
                    456L to "link2"
                )
            )
            underTest.handleShareOfflineNodes(
                listOf(
                    offlineFileInformation,
                    offlineFileInformation2
                ), true
            )

            underTest.uiState.test {
                val res = awaitItem()
                assertThat(res.sharesNodeLinksEvent)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat((res.sharesNodeLinksEvent as StateEventWithContentTriggered).content)
                    .isEqualTo("name1" to "link1\n\nlink2")
            }
        }

    @Test
    fun `test that handleShareOfflineNodes post snackbar error message when offline and node is a folder`() =
        runTest {
            val offlineFileInformation: OfflineFileInformation = mock()
            whenever(offlineFileInformation.isFolder).thenReturn(true)
            whenever(offlineFileInformation.handle).thenReturn("123")
            underTest.handleShareOfflineNodes(listOf(offlineFileInformation), false)
            verify(snackBarHandler).postSnackbarMessage(NodesR.string.error_server_connection_problem)
        }

    @ParameterizedTest(name = "File type is {0}")
    @MethodSource("provideOfflineNodeType")
    fun `test that invoke is called when offline node is provided with different file types`(
        type: FileTypeInfo,
        expected: OfflineNodeActionUiEntity,
    ) = runTest {
        val nodeInfo = mock<OtherOfflineNodeInformation>()
        val nodeFileInfo = mock<OfflineFileInformation>().stub {
            on { this.nodeInfo } doReturn nodeInfo
            on { this.fileTypeInfo } doReturn type
            on { handle } doReturn "123"
            on { parentId } doReturn -1
            on { path } doReturn "path"
        }

        val file = File("path")
        val content = NodeContentUri.LocalContentUri(file)
        whenever(getOfflineFileUseCase(nodeInfo)).thenReturn(file)

        underTest.handleOpenOfflineFile(nodeFileInfo, parentId = -1)

        when (type) {
            is UrlFileTypeInfo -> {
                verify(getPathFromNodeContentUseCase).invoke(content)
            }

            else -> {
                verifyNoMoreInteractions(getPathFromNodeContentUseCase)
            }
        }

        underTest.uiState.test {
            val res = awaitItem()
            assertThat(res.openFileEvent)
                .isInstanceOf(StateEventWithContentTriggered::class.java)
            assertThat((res.openFileEvent as StateEventWithContentTriggered).content)
                .isInstanceOf(expected::class.java)
        }
    }

    @Test
    fun `test that text file is considered as other file type when size is too large`() =
        runTest {
            val nodeInfo = mock<OtherOfflineNodeInformation>()

            val nodeFileInfo = mock<OfflineFileInformation>().stub {
                on { this.nodeInfo } doReturn nodeInfo
                on { fileTypeInfo } doReturn TextFileTypeInfo("text/plain", "txt")
                on { handle } doReturn "123"
                on { path } doReturn "path"
                on { name } doReturn "name"
                on { isFolder } doReturn false
                on { lastModifiedTime } doReturn null
                on { parentId } doReturn -1
            }

            val file = mock<File> {
                on { length() } doReturn TextFileTypeInfo.Companion.MAX_SIZE_OPENABLE_TEXT_FILE + 100L
            }
            whenever(getOfflineFileUseCase(nodeInfo)).thenReturn(file)

            underTest.handleOpenOfflineFile(nodeFileInfo, parentId = -1)

            underTest.uiState.test {
                val res = awaitItem()
                assertThat(res.openFileEvent)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat((res.openFileEvent as StateEventWithContentTriggered).content)
                    .isInstanceOf(OfflineNodeActionUiEntity.Other::class.java)
            }
        }

    @Test
    fun `test that URL file type is handled when handleOpenOfflineFile is invoked`() =
        runTest {
            val nodeInfo = mock<OtherOfflineNodeInformation>()
            val nodeFileInfo = mock<OfflineFileInformation>().stub {
                on { this.nodeInfo } doReturn nodeInfo
                on { fileTypeInfo } doReturn UrlFileTypeInfo
                on { handle } doReturn "123"
                on { path } doReturn "path"
                on { name } doReturn "name"
                on { isFolder } doReturn false
                on { lastModifiedTime } doReturn null
                on { parentId } doReturn -1
            }
            val file = mock<File>()
            whenever(getOfflineFileUseCase(nodeInfo)).thenReturn(file)

            underTest.handleOpenOfflineFile(nodeFileInfo, parentId = -1)

            verify(getPathFromNodeContentUseCase).invoke(NodeContentUri.LocalContentUri(file))
            underTest.uiState.test {
                val res = awaitItem()
                assertThat(res.openFileEvent)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat((res.openFileEvent as StateEventWithContentTriggered).content)
                    .isInstanceOf(OfflineNodeActionUiEntity.Uri::class.java)
            }
        }

    @Test
    fun `test that handleOpenOfflineFile uses the listed folder as the media parent when the stored parent differs`() =
        runTest {
            val listedParentId = -1
            val nodeInfo = mock<OtherOfflineNodeInformation>()
            val nodeFileInfo = mock<OfflineFileInformation>().stub {
                on { this.nodeInfo } doReturn nodeInfo
                on { fileTypeInfo } doReturn AudioFileTypeInfo(
                    extension = "mp3",
                    mimeType = "audio",
                    duration = Duration.INFINITE
                )
                on { handle } doReturn "123"
                on { path } doReturn "path"
                on { parentId } doReturn 7
            }
            whenever(getOfflineFileUseCase(nodeInfo)).thenReturn(File("path"))

            underTest.handleOpenOfflineFile(nodeFileInfo, parentId = listedParentId)

            underTest.uiState.test {
                val content = (awaitItem().openFileEvent as StateEventWithContentTriggered).content
                assertThat((content as OfflineNodeActionUiEntity.AudioOrVideo).parentId)
                    .isEqualTo(listedParentId)
            }
        }

    @Test
    fun `test that handleOpenOfflineFile uses the listed folder as the image parent when the stored parent differs`() =
        runTest {
            val listedParentId = -1
            val nodeInfo = mock<OtherOfflineNodeInformation>()
            val nodeFileInfo = mock<OfflineFileInformation>().stub {
                on { this.nodeInfo } doReturn nodeInfo
                on { fileTypeInfo } doReturn StaticImageFileTypeInfo(
                    extension = "jpeg",
                    mimeType = "image",
                )
                on { handle } doReturn "123"
                on { path } doReturn "path"
                on { parentId } doReturn 7
            }
            whenever(getOfflineFileUseCase(nodeInfo)).thenReturn(File("path"))

            underTest.handleOpenOfflineFile(nodeFileInfo, parentId = listedParentId)

            underTest.uiState.test {
                val content = (awaitItem().openFileEvent as StateEventWithContentTriggered).content
                assertThat((content as OfflineNodeActionUiEntity.Image).parentId)
                    .isEqualTo(listedParentId)
            }
        }

    private fun provideOfflineNodeType() = Stream.of(
        Arguments.of(
            PdfFileTypeInfo,
            mock<OfflineNodeActionUiEntity.Pdf>()
        ),
        Arguments.of(
            VideoFileTypeInfo(
                extension = "mp4",
                mimeType = "video",
                duration = Duration.INFINITE
            ),
            mock<OfflineNodeActionUiEntity.AudioOrVideo>()
        ),
        Arguments.of(
            AudioFileTypeInfo(
                extension = "mp3",
                mimeType = "audio",
                duration = Duration.INFINITE
            ),
            mock<OfflineNodeActionUiEntity.AudioOrVideo>()
        ),
        Arguments.of(
            StaticImageFileTypeInfo(
                extension = "jpeg",
                mimeType = "image",
            ),
            mock<OfflineNodeActionUiEntity.Image>()
        ),
        Arguments.of(
            TextFileTypeInfo(
                mimeType = "text/plain",
                extension = "txt"
            ),
            mock<OfflineNodeActionUiEntity.Text>()
        ),
        Arguments.of(
            UrlFileTypeInfo,
            mock<OfflineNodeActionUiEntity.Uri>()
        ),
        Arguments.of(
            ZipFileTypeInfo(
                mimeType = "application/zip",
                extension = "zip"
            ),
            mock<OfflineNodeActionUiEntity.Zip>()
        ),
        Arguments.of(
            UnknownFileTypeInfo(
                mimeType = "abc",
                extension = "abc"
            ),
            mock<OfflineNodeActionUiEntity.Other>()
        ),
    )

    @Test
    fun `test that applyNodeContentUri calls correct mapper when invoked`() = runTest {
        val file = mock<File>()
        val nodeContentUri = NodeContentUri.LocalContentUri(file)
        val intent = mock<Intent>()

        underTest.applyNodeContentUri(intent, file, "audio", true)

        verify(nodeContentUriIntentMapper).invoke(intent, nodeContentUri, "audio", true)
    }

    @Test
    fun `test that applyShareContentUris calls correct mapper with single file`() = runTest {
        val file = mock<File> {
            on { name } doReturn "test.txt"
        }
        val files = listOf(file)
        val mimeType = "text/plain"
        val expectedIntent = mock<Intent>()
        val expectedContentUri = NodeShareContentUri.LocalContentUris(files)

        whenever(
            nodeShareContentUrisIntentMapper(
                title = "test.txt",
                content = expectedContentUri,
                mimeType = mimeType
            )
        ).thenReturn(expectedIntent)

        val result = underTest.applyShareContentUris(files, mimeType)

        verify(nodeShareContentUrisIntentMapper).invoke(
            title = "test.txt",
            content = expectedContentUri,
            mimeType = mimeType
        )
        assertThat(result).isEqualTo(expectedIntent)
    }

    @Test
    fun `test that applyShareContentUris calls correct mapper with multiple files`() = runTest {
        val file1 = mock<File> {
            on { name } doReturn "file1.txt"
        }
        val file2 = mock<File> {
            on { name } doReturn "file2.pdf"
        }
        val file3 = mock<File> {
            on { name } doReturn "file3.jpg"
        }
        val files = listOf(file1, file2, file3)
        val mimeType = "*/*"
        val expectedIntent = mock<Intent>()
        val expectedContentUri = NodeShareContentUri.LocalContentUris(files)

        whenever(
            nodeShareContentUrisIntentMapper(
                title = "file1.txt,file2.pdf,file3.jpg",
                content = expectedContentUri,
                mimeType = mimeType
            )
        ).thenReturn(expectedIntent)

        val result = underTest.applyShareContentUris(files, mimeType)

        verify(nodeShareContentUrisIntentMapper).invoke(
            title = "file1.txt,file2.pdf,file3.jpg",
            content = expectedContentUri,
            mimeType = mimeType
        )
        assertThat(result).isEqualTo(expectedIntent)
    }

    @Test
    fun `test that applyShareContentUris handles empty file list`() = runTest {
        val files = emptyList<File>()
        val mimeType = "*/*"
        val expectedIntent = mock<Intent>()
        val expectedContentUri = NodeShareContentUri.LocalContentUris(files)

        whenever(
            nodeShareContentUrisIntentMapper(
                title = "",
                content = expectedContentUri,
                mimeType = mimeType
            )
        ).thenReturn(expectedIntent)

        val result = underTest.applyShareContentUris(files, mimeType)

        verify(nodeShareContentUrisIntentMapper).invoke(
            title = "",
            content = expectedContentUri,
            mimeType = mimeType
        )
        assertThat(result).isEqualTo(expectedIntent)
    }

    @AfterEach
    fun resetMocks() {
        reset(
            getOfflineFilesUseCase,
            exportNodesUseCase,
            snackBarHandler,
            nodeContentUriIntentMapper,
            nodeShareContentUrisIntentMapper,
            getOfflineFileUseCase,
            getPathFromNodeContentUseCase,
            getFileTypeInfoByContentFromPathUseCase,
        )
    }
}
