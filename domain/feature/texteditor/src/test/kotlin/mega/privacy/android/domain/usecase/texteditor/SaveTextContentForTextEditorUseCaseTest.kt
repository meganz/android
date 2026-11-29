package mega.privacy.android.domain.usecase.texteditor

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FileNameCollision
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.texteditor.TextEditorSaveResult
import mega.privacy.android.domain.entity.texteditor.TextEditorMode
import mega.privacy.android.domain.entity.texteditor.TextEncoding
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.cache.GetCacheFileUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetNodeAccessUseCase
import mega.privacy.android.domain.usecase.node.GetParentFolderIdUseCase
import mega.privacy.android.domain.usecase.node.namecollision.GetNodeNameCollisionRenameNameUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SaveTextContentForTextEditorUseCaseTest {

    private val ioDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher()
    private val getNodeByIdUseCase: GetNodeByIdUseCase = mock()
    private val getRootNodeUseCase: GetRootNodeUseCase = mock()
    private val getNodeNameCollisionRenameNameUseCase: GetNodeNameCollisionRenameNameUseCase =
        mock()
    private val getCacheFileUseCase: GetCacheFileUseCase = mock()
    private val fileSystemRepository: FileSystemRepository = mock()
    private val getNodeAccessUseCase: GetNodeAccessUseCase = mock()
    private val getParentFolderIdUseCase: GetParentFolderIdUseCase = mock()

    private val underTest = SaveTextContentForTextEditorUseCase(
        ioDispatcher = ioDispatcher,
        getNodeByIdUseCase = getNodeByIdUseCase,
        getRootNodeUseCase = getRootNodeUseCase,
        getNodeNameCollisionRenameNameUseCase = getNodeNameCollisionRenameNameUseCase,
        getCacheFileUseCase = getCacheFileUseCase,
        fileSystemRepository = fileSystemRepository,
        getNodeAccessUseCase = getNodeAccessUseCase,
        getParentFolderIdUseCase = getParentFolderIdUseCase,
    )

    @TempDir
    lateinit var tempDir: File

    @BeforeEach
    fun resetMocks() {
        reset(
            getNodeByIdUseCase,
            getRootNodeUseCase,
            getNodeNameCollisionRenameNameUseCase,
            getCacheFileUseCase,
            fileSystemRepository,
            getNodeAccessUseCase,
            getParentFolderIdUseCase,
        )
        getParentFolderIdUseCase.stub {
            onBlocking { invoke(any()) }.thenAnswer { (it.arguments[0] as Node).parentId }
        }
    }

    @Test
    fun `test that save returns UploadRequired when mode is Edit and node exists`() = runTest {
        val parentHandle = 100L
        val nodeHandle = 99L
        val node = mock<TypedFileNode> {
            on { id } doReturn NodeId(nodeHandle)
            on { parentId } doReturn NodeId(parentHandle)
        }
        val tempFile = File(tempDir, "notes.txt")
        whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
        whenever(getCacheFileUseCase(any(), any())).thenReturn(tempFile)

        val saveResult = underTest(
            nodeHandle = nodeHandle,
            text = "content",
            fileName = "notes.txt",
            mode = TextEditorMode.Edit,
            fromHome = false,
        )

        assertThat(saveResult).isInstanceOf(TextEditorSaveResult.UploadRequired::class.java)
        (saveResult as TextEditorSaveResult.UploadRequired).let {
            assertThat(it.tempPath).isEqualTo(tempFile.absolutePath)
            assertThat(it.parentHandle).isEqualTo(parentHandle)
            assertThat(it.isEditMode).isTrue()
            assertThat(it.fromHome).isFalse()
        }
        verify(fileSystemRepository)
            .writeTextToPath(tempFile.absolutePath, "content", TextEncoding.Utf8)
        verifyNoInteractions(getNodeNameCollisionRenameNameUseCase)
    }

    @Test
    fun `test that save uploads to the folder that contains the file when the node is an old version`() =
        runTest {
            val newerVersionHandle = 100L
            val folderHandle = 50L
            val nodeHandle = 99L
            val node = mock<TypedFileNode> {
                on { id } doReturn NodeId(nodeHandle)
                on { parentId } doReturn NodeId(newerVersionHandle)
            }
            whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
            whenever(getParentFolderIdUseCase(node)).thenReturn(NodeId(folderHandle))
            whenever(getCacheFileUseCase(any(), any())).thenReturn(File(tempDir, "notes.txt"))

            val saveResult = underTest(
                nodeHandle = nodeHandle,
                text = "content",
                fileName = "notes.txt",
                mode = TextEditorMode.Edit,
            )

            assertThat((saveResult as TextEditorSaveResult.UploadRequired).parentHandle)
                .isEqualTo(folderHandle)
        }

    @Test
    fun `test that save writes the file in the given encoding`() = runTest {
        val nodeHandle = 99L
        val node = mock<TypedFileNode> {
            on { id } doReturn NodeId(nodeHandle)
            on { parentId } doReturn NodeId(100L)
        }
        val tempFile = File(tempDir, "report.csv")
        val utf8Bom = TextEncoding("UTF-8", 3)
        whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
        whenever(getCacheFileUseCase(any(), any())).thenReturn(tempFile)

        underTest(
            nodeHandle = nodeHandle,
            text = "a,b",
            fileName = "report.csv",
            mode = TextEditorMode.Edit,
            encoding = utf8Bom,
        )

        verify(fileSystemRepository).writeTextToPath(tempFile.absolutePath, "a,b", utf8Bom)
    }

    @Test
    fun `test that save keeps the given encoding when the encoding can hold the text`() = runTest {
        val tempFile = stubEditSave("report.csv")
        val western = TextEncoding("windows-1252")

        underTest(
            nodeHandle = 99L,
            text = "café;€",
            fileName = "report.csv",
            mode = TextEditorMode.Edit,
            encoding = western,
        )

        verify(fileSystemRepository).writeTextToPath(tempFile.absolutePath, "café;€", western)
    }

    @Test
    fun `test that save writes UTF-8 with a byte order mark when the encoding cannot hold the text`() =
        runTest {
            val tempFile = stubEditSave("report.csv")

            underTest(
                nodeHandle = 99L,
                text = "café 😀 中文",
                fileName = "report.csv",
                mode = TextEditorMode.Edit,
                encoding = TextEncoding("windows-1252"),
            )

            verify(fileSystemRepository).writeTextToPath(
                tempFile.absolutePath,
                "café 😀 中文",
                TextEncoding("UTF-8", 3),
            )
        }

    @Test
    fun `test that save returns UploadRequired when mode is Create with folder as parent`() =
        runTest {
            val folderHandle = 5L
            val folderNode = mock<TypedFolderNode> {
                on { id } doReturn NodeId(folderHandle)
            }
            val tempFile = File(tempDir, "new-in-folder.txt")
            whenever(getNodeByIdUseCase(NodeId(folderHandle))).thenReturn(folderNode)
            whenever(getNodeNameCollisionRenameNameUseCase(any())).thenReturn("new-in-folder.txt")
            whenever(getCacheFileUseCase(any(), any())).thenReturn(tempFile)

            val saveResult = underTest(
                nodeHandle = folderHandle,
                text = "content in folder",
                fileName = "new-in-folder.txt",
                mode = TextEditorMode.Create,
                fromHome = false,
            )

            assertThat(saveResult).isInstanceOf(TextEditorSaveResult.UploadRequired::class.java)
            (saveResult as TextEditorSaveResult.UploadRequired).let {
                assertThat(it.tempPath).isEqualTo(tempFile.absolutePath)
                assertThat(it.parentHandle).isEqualTo(folderHandle)
                assertThat(it.isEditMode).isFalse()
                assertThat(it.fromHome).isFalse()
            }
            verify(fileSystemRepository)
                .writeTextToPath(tempFile.absolutePath, "content in folder", TextEncoding.Utf8)
        }

    @Test
    fun `test that save returns UploadRequired when mode is Create with root and fromHome true`() =
        runTest {
            val rootHandle = 1L
            val rootNode = mock<Node> {
                on { id } doReturn NodeId(rootHandle)
            }
            val tempFile = File(tempDir, "new.txt")
            whenever(getRootNodeUseCase()).thenReturn(rootNode)
            whenever(getNodeNameCollisionRenameNameUseCase(any())).thenReturn("new.txt")
            whenever(getCacheFileUseCase(any(), any())).thenReturn(tempFile)

            val saveResult = underTest(
                nodeHandle = 0L,
                text = "new content",
                fileName = "new.txt",
                mode = TextEditorMode.Create,
                fromHome = true,
            )

            assertThat(saveResult).isInstanceOf(TextEditorSaveResult.UploadRequired::class.java)
            (saveResult as TextEditorSaveResult.UploadRequired).let {
                assertThat(it.tempPath).isEqualTo(tempFile.absolutePath)
                assertThat(it.parentHandle).isEqualTo(rootHandle)
                assertThat(it.isEditMode).isFalse()
                assertThat(it.fromHome).isTrue()
            }
        }

    @Test
    fun `test that save throws when mode is View`() = runTest {
        val result = runCatching {
            underTest(
                nodeHandle = 1L,
                text = "content",
                fileName = "a.txt",
                mode = TextEditorMode.View,
            )
        }

        assertThat(result.isFailure).isTrue()
        val exception = result.exceptionOrNull()
        assertThat(exception).isInstanceOf(IllegalStateException::class.java)
        assertThat(exception?.message).contains("Could not resolve parent handle")
    }

    @Test
    fun `test that save throws when mode is Edit and node not found`() = runTest {
        whenever(getNodeByIdUseCase(NodeId(999L))).thenReturn(null)

        val result = runCatching {
            underTest(
                nodeHandle = 999L,
                text = "content",
                fileName = "a.txt",
                mode = TextEditorMode.Edit,
            )
        }

        assertThat(result.isFailure).isTrue()
        val exception = result.exceptionOrNull()
        assertThat(exception).isInstanceOf(IllegalStateException::class.java)
        assertThat(exception?.message).contains("Could not resolve parent handle")
    }

    @Test
    fun `test that save uses untitled when fileName is empty`() = runTest {
        val parentHandle = 100L
        val nodeHandle = 99L
        val node = mock<TypedFileNode> {
            on { id } doReturn NodeId(nodeHandle)
            on { parentId } doReturn NodeId(parentHandle)
        }
        val tempFile = File(tempDir, "untitled.txt")
        whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
        whenever(getCacheFileUseCase(any(), any())).thenReturn(tempFile)

        val saveResult = underTest(
            nodeHandle = nodeHandle,
            text = "content",
            fileName = "",
            mode = TextEditorMode.Edit,
            fromHome = false,
        )

        assertThat(saveResult).isInstanceOf(TextEditorSaveResult.UploadRequired::class.java)
        assertThat((saveResult as TextEditorSaveResult.UploadRequired).tempPath).isEqualTo(tempFile.absolutePath)
        verifyNoInteractions(getNodeNameCollisionRenameNameUseCase)
    }

    @Test
    fun `test that save throws when getCacheFileUseCase returns null`() = runTest {
        val parentHandle = 100L
        val nodeHandle = 99L
        val node = mock<TypedFileNode> {
            on { id } doReturn NodeId(nodeHandle)
            on { parentId } doReturn NodeId(parentHandle)
        }
        whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
        whenever(getNodeNameCollisionRenameNameUseCase(any())).thenReturn("notes.txt")
        whenever(getCacheFileUseCase(any(), any())).thenReturn(null)

        val result = runCatching {
            underTest(
                nodeHandle = nodeHandle,
                text = "content",
                fileName = "notes.txt",
                mode = TextEditorMode.Edit,
            )
        }

        assertThat(result.isFailure).isTrue()
        val exception = result.exceptionOrNull()
        assertThat(exception).isInstanceOf(IllegalStateException::class.java)
        assertThat(exception?.message).contains("Cannot get temp file")
    }

    @Test
    fun `test that save deletes stale directory and writes file when Edit and cache path is directory`() =
        runTest {
            val parentHandle = 100L
            val nodeHandle = 99L
            val node = mock<TypedFileNode> {
                on { id } doReturn NodeId(nodeHandle)
                on { parentId } doReturn NodeId(parentHandle)
            }
            val dirAsFile = File(tempDir, "notes.txt")
            dirAsFile.mkdirs()
            whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
            whenever(getCacheFileUseCase(any(), any())).thenReturn(dirAsFile)

            val saveResult = underTest(
                nodeHandle = nodeHandle,
                text = "content",
                fileName = "notes.txt",
                mode = TextEditorMode.Edit,
            )

            verify(fileSystemRepository).deleteFolderAndItsFiles(dirAsFile.absolutePath)
            assertThat(saveResult).isInstanceOf(TextEditorSaveResult.UploadRequired::class.java)
        }

    @Test
    fun `test that save writes to a separate folder when the temp file of an earlier save exists`() =
        runTest {
            val nodeHandle = 99L
            val node = mock<TypedFileNode> {
                on { id } doReturn NodeId(nodeHandle)
                on { parentId } doReturn NodeId(100L)
            }
            val earlierSaveFile = File(tempDir, "notes.txt").apply { writeText("earlier save") }
            whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
            whenever(getCacheFileUseCase(any(), any())).thenAnswer {
                File(tempDir, it.getArgument<String>(1))
            }

            val saveResult = underTest(
                nodeHandle = nodeHandle,
                text = "content",
                fileName = "notes.txt",
                mode = TextEditorMode.Edit,
            )

            val tempPath = (saveResult as TextEditorSaveResult.UploadRequired).tempPath
            assertThat(tempPath).isNotEqualTo(earlierSaveFile.absolutePath)
            assertThat(File(tempPath).name).isEqualTo("notes.txt")
            assertThat(File(tempPath).parentFile?.parentFile).isEqualTo(tempDir)
            verify(fileSystemRepository).createDirectory(File(tempPath).parent)
            verify(fileSystemRepository).writeTextToPath(tempPath, "content", TextEncoding.Utf8)
        }

    @ParameterizedTest(name = "access is {0}")
    @MethodSource("provideAccessWithoutVersioningRight")
    fun `test that save uses unique name when mode is Edit and node access cannot create a version`(
        access: AccessPermission,
    ) = runTest {
        val parentHandle = 100L
        val nodeHandle = 99L
        val node = mock<TypedFileNode> {
            on { id } doReturn NodeId(nodeHandle)
            on { parentId } doReturn NodeId(parentHandle)
        }
        val tempFile = File(tempDir, "notes (1).txt")
        whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
        whenever(getNodeAccessUseCase(NodeId(nodeHandle))).thenReturn(access)
        whenever(getNodeNameCollisionRenameNameUseCase(any())).thenReturn("notes (1).txt")
        whenever(getCacheFileUseCase(any(), any())).thenReturn(tempFile)

        val saveResult = underTest(
            nodeHandle = nodeHandle,
            text = "content",
            fileName = "notes.txt",
            mode = TextEditorMode.Edit,
        )

        assertThat((saveResult as TextEditorSaveResult.UploadRequired).tempPath)
            .isEqualTo(tempFile.absolutePath)
        verify(getNodeNameCollisionRenameNameUseCase).invoke(any())
    }

    @ParameterizedTest(name = "access is {0}")
    @MethodSource("provideAccessWithVersioningRight")
    fun `test that save keeps original name when mode is Edit and node access can create a version`(
        access: AccessPermission?,
    ) = runTest {
        val parentHandle = 100L
        val nodeHandle = 99L
        val node = mock<TypedFileNode> {
            on { id } doReturn NodeId(nodeHandle)
            on { parentId } doReturn NodeId(parentHandle)
        }
        val tempFile = File(tempDir, "notes.txt")
        whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
        whenever(getNodeAccessUseCase(NodeId(nodeHandle))).thenReturn(access)
        whenever(getCacheFileUseCase(any(), any())).thenReturn(tempFile)

        underTest(
            nodeHandle = nodeHandle,
            text = "content",
            fileName = "notes.txt",
            mode = TextEditorMode.Edit,
        )

        verifyNoInteractions(getNodeNameCollisionRenameNameUseCase)
    }

    @Test
    fun `test that save uses a unique name when path traversal components are stripped from the file name`() =
        runTest {
            val parentHandle = 100L
            val nodeHandle = 99L
            val node = mock<TypedFileNode> {
                on { id } doReturn NodeId(nodeHandle)
                on { parentId } doReturn NodeId(parentHandle)
            }
            val tempFile = File(tempDir, "evil.txt")
            whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
            whenever(getNodeAccessUseCase(NodeId(nodeHandle))).thenReturn(AccessPermission.FULL)
            whenever(getNodeNameCollisionRenameNameUseCase(any())).thenReturn("evil.txt")
            whenever(getCacheFileUseCase(any(), any())).thenReturn(tempFile)

            underTest(
                nodeHandle = nodeHandle,
                text = "content",
                fileName = "../../files/evil.txt",
                mode = TextEditorMode.Edit,
            )

            val collision = argumentCaptor<FileNameCollision>()
            verify(getNodeNameCollisionRenameNameUseCase).invoke(collision.capture())
            assertThat(collision.firstValue.name).isEqualTo("evil.txt")
            verify(getCacheFileUseCase).invoke(eq(TEXT_EDITOR_TEMP_FOLDER), eq("evil.txt"))
        }

    @Test
    fun `test that save uses a unique name when the file name reduces to the default name`() =
        runTest {
            val parentHandle = 100L
            val nodeHandle = 99L
            val node = mock<TypedFileNode> {
                on { id } doReturn NodeId(nodeHandle)
                on { parentId } doReturn NodeId(parentHandle)
            }
            val tempFile = File(tempDir, "untitled.txt")
            whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
            whenever(getNodeAccessUseCase(NodeId(nodeHandle))).thenReturn(AccessPermission.FULL)
            whenever(getNodeNameCollisionRenameNameUseCase(any())).thenReturn("untitled.txt")
            whenever(getCacheFileUseCase(any(), any())).thenReturn(tempFile)

            underTest(
                nodeHandle = nodeHandle,
                text = "content",
                fileName = "../..",
                mode = TextEditorMode.Edit,
            )

            val collision = argumentCaptor<FileNameCollision>()
            verify(getNodeNameCollisionRenameNameUseCase).invoke(collision.capture())
            assertThat(collision.firstValue.name).isEqualTo("untitled.txt")
            verify(getCacheFileUseCase).invoke(eq(TEXT_EDITOR_TEMP_FOLDER), eq("untitled.txt"))
        }

    @Test
    fun `test that save does not delete a cache directory when path traversal components are stripped`() =
        runTest {
            val parentHandle = 100L
            val nodeHandle = 99L
            val node = mock<TypedFileNode> {
                on { id } doReturn NodeId(nodeHandle)
                on { parentId } doReturn NodeId(parentHandle)
            }
            val dirInRoot = File(tempDir, "MEGA Offline").apply { mkdirs() }
            whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
            whenever(getNodeAccessUseCase(NodeId(nodeHandle))).thenReturn(AccessPermission.FULL)
            whenever(getNodeNameCollisionRenameNameUseCase(any()))
                .thenReturn("MEGA Offline", "MEGA Offline (1)")
            whenever(getCacheFileUseCase(any(), any()))
                .thenReturn(dirInRoot, File(tempDir, "MEGA Offline (1)"))

            underTest(
                nodeHandle = nodeHandle,
                text = "content",
                fileName = "../../files/MEGA Offline",
                mode = TextEditorMode.Edit,
            )

            verify(fileSystemRepository, never()).deleteFolderAndItsFiles(any())
        }

    @Test
    fun `test that save keeps the original name when the file name contains a backslash`() =
        runTest {
            val parentHandle = 100L
            val nodeHandle = 99L
            val node = mock<TypedFileNode> {
                on { id } doReturn NodeId(nodeHandle)
                on { parentId } doReturn NodeId(parentHandle)
            }
            val tempFile = File(tempDir, "a\\b.txt")
            whenever(getNodeByIdUseCase(NodeId(nodeHandle))).thenReturn(node)
            whenever(getNodeAccessUseCase(NodeId(nodeHandle))).thenReturn(AccessPermission.FULL)
            whenever(getCacheFileUseCase(any(), any())).thenReturn(tempFile)

            underTest(
                nodeHandle = nodeHandle,
                text = "content",
                fileName = "a\\b.txt",
                mode = TextEditorMode.Edit,
            )

            verify(getCacheFileUseCase).invoke(eq(TEXT_EDITOR_TEMP_FOLDER), eq("a\\b.txt"))
            verifyNoInteractions(getNodeNameCollisionRenameNameUseCase)
        }

    private suspend fun stubEditSave(fileName: String): File {
        val node = mock<TypedFileNode> {
            on { id } doReturn NodeId(99L)
            on { parentId } doReturn NodeId(100L)
        }
        val tempFile = File(tempDir, fileName)
        whenever(getNodeByIdUseCase(NodeId(99L))).thenReturn(node)
        whenever(getCacheFileUseCase(any(), any())).thenReturn(tempFile)
        return tempFile
    }

    private fun provideAccessWithoutVersioningRight() = Stream.of(
        Arguments.of(AccessPermission.READ),
        Arguments.of(AccessPermission.READWRITE),
    )

    private fun provideAccessWithVersioningRight() = Stream.of(
        Arguments.of(AccessPermission.FULL),
        Arguments.of(AccessPermission.OWNER),
        Arguments.of(AccessPermission.UNKNOWN),
        Arguments.of(null),
    )
}
