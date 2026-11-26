package mega.privacy.android.domain.usecase.node

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.transfer.Transfer
import mega.privacy.android.domain.entity.transfer.TransferAppData
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.usecase.transfers.downloads.DownloadNodeUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.Files

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DownloadSafFileForNodeAndAwaitUseCaseTest {

    private val getNodePreviewDownloadPathUseCase: GetNodePreviewDownloadPathUseCase = mock()
    private val downloadNodeUseCase: DownloadNodeUseCase = mock()

    private lateinit var underTest: DownloadSafFileForNodeAndAwaitUseCase

    @BeforeEach
    fun setUp() {
        reset(
            getNodePreviewDownloadPathUseCase,
            downloadNodeUseCase,
        )
        underTest = DownloadSafFileForNodeAndAwaitUseCase(
            getNodePreviewDownloadPathUseCase = getNodePreviewDownloadPathUseCase,
            downloadNodeUseCase = downloadNodeUseCase,
        )
    }

    @Test
    fun `test that invoke returns existing dest file when size and modification time match the node`() =
        runTest {
            val node = mockNode("existing.pdf")
            val tempDir = Files.createTempDirectory("saf_dest_1").toFile()
            try {
                val dest = createCachedFile(tempDir, "existing.pdf", NODE_SIZE, NODE_MODIFICATION_TIME)
                whenever(getNodePreviewDownloadPathUseCase(node)).thenReturn(tempDir.absolutePath)

                val result = underTest(node)

                assertThat(result).isEqualTo(dest)
                verify(downloadNodeUseCase, never()).invoke(any(), any(), any(), any())
            } finally {
                tempDir.deleteRecursively()
            }
        }

    @Test
    fun `test that invoke calls download use case with SafDownload app data when no cached file exists`() =
        runTest {
            val node: TypedFileNode = mock()
            whenever(node.name).thenReturn("new.doc")
            val tempDir = Files.createTempDirectory("saf_dest_2").toFile()
            try {
                whenever(getNodePreviewDownloadPathUseCase(node)).thenReturn(tempDir.absolutePath)
                val finishEvent = TransferEvent.TransferFinishEvent(
                    transfer = mock(),
                    error = null,
                )
                whenever(
                    downloadNodeUseCase(
                        node = eq(node),
                        destinationPath = eq(tempDir.absolutePath),
                        appData = eq(listOf(TransferAppData.SafDownload)),
                        isHighPriority = eq(true),
                    )
                ).thenReturn(
                    flow {
                        File(tempDir, "new.doc").apply {
                            createNewFile()
                            writeText("ok")
                        }
                        emit(finishEvent)
                    }
                )

                val result = underTest(node)

                assertThat(result).isEqualTo(File(tempDir, "new.doc"))
                verify(downloadNodeUseCase).invoke(
                    node = eq(node),
                    destinationPath = eq(tempDir.absolutePath),
                    appData = eq(listOf(TransferAppData.SafDownload)),
                    isHighPriority = eq(true),
                )
            } finally {
                tempDir.deleteRecursively()
            }
        }

    @Test
    fun `test that invoke waits for finish event before returning the file`() = runTest {
        val node: TypedFileNode = mock()
        whenever(node.name).thenReturn("wait.bin")
        val tempDir = Files.createTempDirectory("saf_dest_3").toFile()
        try {
            whenever(getNodePreviewDownloadPathUseCase(node)).thenReturn(tempDir.absolutePath)
            val updateTransfer: Transfer = mock()
            val finishTransfer: Transfer = mock()
            whenever(downloadNodeUseCase(any(), any(), any(), any())).thenReturn(
                flow {
                    emit(TransferEvent.TransferStartEvent(updateTransfer))
                    emit(TransferEvent.TransferUpdateEvent(updateTransfer))
                    File(tempDir, "wait.bin").apply {
                        createNewFile()
                        writeText("done")
                    }
                    emit(TransferEvent.TransferFinishEvent(finishTransfer, error = null))
                }
            )

            val result = underTest(node)

            assertThat(result.readText()).isEqualTo("done")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `test that invoke throws FileNotFoundException when finish event reports an error`() =
        runTest {
            val node: TypedFileNode = mock()
            whenever(node.name).thenReturn("failed.bin")
            val tempDir = Files.createTempDirectory("saf_dest_4").toFile()
            try {
                whenever(getNodePreviewDownloadPathUseCase(node)).thenReturn(tempDir.absolutePath)
                val error: MegaException = mock()
                whenever(downloadNodeUseCase(any(), any(), any(), any())).thenReturn(
                    flowOf(TransferEvent.TransferFinishEvent(mock(), error = error))
                )

                assertThrows<FileNotFoundException> { underTest(node) }
            } finally {
                tempDir.deleteRecursively()
            }
        }

    @Test
    fun `test that invoke throws FileNotFoundException when file is not produced after finish`() =
        runTest {
            val node: TypedFileNode = mock()
            whenever(node.name).thenReturn("missing.txt")
            val tempDir = Files.createTempDirectory("saf_dest_5").toFile()
            try {
                whenever(getNodePreviewDownloadPathUseCase(node)).thenReturn(tempDir.absolutePath)
                whenever(downloadNodeUseCase(any(), any(), any(), any())).thenReturn(
                    flowOf(TransferEvent.TransferFinishEvent(mock(), error = null))
                )

                assertThrows<FileNotFoundException> { underTest(node) }
            } finally {
                tempDir.deleteRecursively()
            }
        }

    @Test
    fun `test that invoke throws FileNotFoundException and neither returns nor deletes a file outside the download directory when node name contains path traversal`() =
        runTest {
            val root = Files.createTempDirectory("saf_traversal").toFile()
            try {
                val downloadDir = File(root, "cache/preview").apply { mkdirs() }
                val secretFile = File(root, "databases/session.db").apply {
                    parentFile?.mkdirs()
                    createNewFile()
                    writeText("session-secret")
                }
                val node: TypedFileNode = mock()
                whenever(node.name).thenReturn("../../databases/session.db")
                whenever(getNodePreviewDownloadPathUseCase(node))
                    .thenReturn(downloadDir.absolutePath)

                assertThrows<FileNotFoundException> { underTest(node) }

                assertThat(secretFile.exists()).isTrue()
                assertThat(secretFile.readText()).isEqualTo("session-secret")
                verify(downloadNodeUseCase, never()).invoke(any(), any(), any(), any())
            } finally {
                root.deleteRecursively()
            }
        }

    @Test
    fun `test that invoke downloads again when the cached file size differs from the node`() =
        runTest {
            val node = mockNode(CACHED_NAME)
            val tempDir = Files.createTempDirectory("saf_dest_size").toFile()
            try {
                createCachedFile(tempDir, CACHED_NAME, NODE_SIZE + 1, NODE_MODIFICATION_TIME)
                stubDownloadWritesFile(node, tempDir, "fresh")

                val result = underTest(node)

                assertThat(result.readText()).isEqualTo("fresh")
                verify(downloadNodeUseCase).invoke(any(), any(), any(), any())
            } finally {
                tempDir.deleteRecursively()
            }
        }

    @Test
    fun `test that invoke downloads again when the cached file modification time differs from the node`() =
        runTest {
            val node = mockNode(CACHED_NAME)
            val tempDir = Files.createTempDirectory("saf_dest_mtime").toFile()
            try {
                createCachedFile(tempDir, CACHED_NAME, NODE_SIZE, NODE_MODIFICATION_TIME + 1)
                stubDownloadWritesFile(node, tempDir, "fresh")

                val result = underTest(node)

                assertThat(result.readText()).isEqualTo("fresh")
                verify(downloadNodeUseCase).invoke(any(), any(), any(), any())
            } finally {
                tempDir.deleteRecursively()
            }
        }

    @Test
    fun `test that invoke throws FileNotFoundException when the preview folder cannot be created`() =
        runTest {
            val node = mockNode(CACHED_NAME)
            val cause = IOException("Cannot create the preview folder")
            whenever(getNodePreviewDownloadPathUseCase(node)).thenAnswer { throw cause }

            val exception = assertThrows<FileNotFoundException> { underTest(node) }

            assertThat(exception).hasCauseThat().isSameInstanceAs(cause)
            verify(downloadNodeUseCase, never()).invoke(any(), any(), any(), any())
        }

    @Test
    fun `test that invoke throws FileNotFoundException when the destination path cannot be resolved`() =
        runTest {
            val tempDir = Files.createTempDirectory("saf_invalid_path").toFile()
            try {
                val node = mockNode("invalid\u0000name.pdf")
                whenever(getNodePreviewDownloadPathUseCase(node)).thenReturn(tempDir.absolutePath)

                val exception = assertThrows<FileNotFoundException> { underTest(node) }

                assertThat(exception).hasCauseThat().isInstanceOf(IOException::class.java)
                verify(downloadNodeUseCase, never()).invoke(any(), any(), any(), any())
            } finally {
                tempDir.deleteRecursively()
            }
        }

    private fun mockNode(name: String): TypedFileNode = mock {
        whenever(it.name).thenReturn(name)
        whenever(it.size).thenReturn(NODE_SIZE)
        whenever(it.modificationTime).thenReturn(NODE_MODIFICATION_TIME)
    }

    private fun createCachedFile(
        dir: File,
        name: String,
        size: Long,
        modificationTimeSeconds: Long,
    ) = File(dir, name).apply {
        writeBytes(ByteArray(size.toInt()) { 1 })
        setLastModified(modificationTimeSeconds * 1000L)
    }

    private suspend fun stubDownloadWritesFile(node: TypedFileNode, dir: File, content: String) {
        whenever(getNodePreviewDownloadPathUseCase(node)).thenReturn(dir.absolutePath)
        whenever(downloadNodeUseCase(any(), any(), any(), any())).thenReturn(
            flow {
                File(dir, node.name).writeText(content)
                emit(TransferEvent.TransferFinishEvent(mock(), error = null))
            }
        )
    }

    private companion object {
        const val CACHED_NAME = "report.pdf"
        const val NODE_SIZE = 16L
        const val NODE_MODIFICATION_TIME = 1_700_000_000L
    }
}
