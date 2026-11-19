package mega.privacy.android.domain.usecase.zipbrowser

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.transfer.Transfer
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.entity.transfer.pending.PendingTransfer
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.TransferRepository
import mega.privacy.android.domain.repository.ZipArchiveRepository
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ClearUnusedZipStagingFoldersUseCaseTest {

    private val zipArchiveRepository = mock<ZipArchiveRepository>()
    private val transferRepository = mock<TransferRepository>()
    private val rootNodeExistsUseCase = mock<RootNodeExistsUseCase>()

    private val underTest = ClearUnusedZipStagingFoldersUseCase(
        zipArchiveRepository = zipArchiveRepository,
        transferRepository = transferRepository,
        rootNodeExistsUseCase = rootNodeExistsUseCase,
    )

    @BeforeEach
    fun resetMocks() {
        reset(zipArchiveRepository, transferRepository, rootNodeExistsUseCase)
        rootNodeExistsUseCase.stub { onBlocking { invoke() } doReturn true }
        transferRepository.stub {
            onBlocking { getInProgressTransfersFromSdk() } doReturn emptyList()
            onBlocking {
                getPendingTransfersByType(TransferType.GENERAL_UPLOAD)
            } doReturn emptyList()
        }
    }

    @Test
    fun `test that invoke keeps the folders of the queued uploads only`() = runTest {
        val transfers = listOf(
            transfer(TransferType.GENERAL_UPLOAD, "/cache/zip_browser_save/a/x.txt"),
            transfer(TransferType.DOWNLOAD, "/storage/Download/y.txt"),
        )
        transferRepository.stub {
            onBlocking { getInProgressTransfersFromSdk() } doReturn transfers
        }

        underTest(checksQueuedUploads = true)

        verify(zipArchiveRepository).clearUnusedStagingFolders(
            eq(setOf("/cache/zip_browser_save/a/x.txt")),
            any(),
        )
    }

    @Test
    fun `test that invoke keeps the folders of the uploads that the SDK has not received yet`() =
        runTest {
            val pending = listOf(
                pendingTransfer("file:///cache/zip_browser_save/b/y.txt"),
                pendingTransfer("/cache/zip_browser_save/c/z.txt"),
            )
            transferRepository.stub {
                onBlocking {
                    getPendingTransfersByType(TransferType.GENERAL_UPLOAD)
                } doReturn pending
            }

            underTest(checksQueuedUploads = true)

            verify(zipArchiveRepository).clearUnusedStagingFolders(
                eq(setOf("/cache/zip_browser_save/b/y.txt", "/cache/zip_browser_save/c/z.txt")),
                any(),
            )
        }

    @Test
    fun `test that invoke deletes only folders without files when the nodes are not fetched`() =
        runTest {
            rootNodeExistsUseCase.stub { onBlocking { invoke() } doReturn false }

            underTest(checksQueuedUploads = true)

            verify(zipArchiveRepository).clearUnusedStagingFolders(isNull(), any())
            verifyNoInteractions(transferRepository)
        }

    @Test
    fun `test that invoke deletes only folders without files when the queue is not checked`() =
        runTest {
            underTest(checksQueuedUploads = false)

            verify(zipArchiveRepository).clearUnusedStagingFolders(isNull(), any())
            verifyNoInteractions(transferRepository)
        }

    @Test
    fun `test that invoke deletes only folders without files when the queue cannot be read`() =
        runTest {
            transferRepository.stub {
                onBlocking { getInProgressTransfersFromSdk() } doThrow RuntimeException("no sdk")
            }

            underTest(checksQueuedUploads = true)

            verify(zipArchiveRepository).clearUnusedStagingFolders(isNull(), any())
        }

    @Test
    fun `test that invoke rethrows a cancellation while reading the queue`() = runTest {
        transferRepository.stub {
            onBlocking { getInProgressTransfersFromSdk() } doThrow CancellationException("stop")
        }

        assertThrows<CancellationException> { underTest(checksQueuedUploads = true) }
        verify(zipArchiveRepository, never()).clearUnusedStagingFolders(anyOrNull(), any())
    }

    private fun pendingTransfer(path: String) = mock<PendingTransfer> {
        on { uriPath } doReturn UriPath(path)
    }

    private fun transfer(type: TransferType, path: String) = mock<Transfer> {
        on { transferType } doReturn type
        on { localPath } doReturn path
    }
}
