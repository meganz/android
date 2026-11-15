package mega.privacy.android.feature.zipbrowser.presentation.extractall

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.domain.usecase.canceltoken.InvalidateCancelTokenUseCase
import mega.privacy.android.domain.usecase.transfers.pending.DeleteAllPendingTransfersUseCase
import mega.privacy.android.domain.usecase.transfers.pending.InsertPendingUploadsForFilesUseCase
import mega.privacy.android.domain.usecase.transfers.pending.MonitorPendingTransfersUntilResolvedUseCase
import mega.privacy.android.domain.usecase.transfers.uploads.StartUploadsWorkerAndWaitUntilIsStartedUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntriesForUploadUseCase
import mega.privacy.android.domain.usecase.zipbrowser.GetZipArchiveIndexUseCase
import mega.privacy.android.domain.usecase.zipbrowser.SaveZipEntriesToFolderUseCase
import mega.privacy.android.feature.zipbrowser.presentation.extractall.mapper.ZipExtractAllOutcomeMapper
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllDestination
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllOutcome
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllRequest
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllStopReason
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipExtractAllRunnerTest {

    private val getZipArchiveIndexUseCase = mock<GetZipArchiveIndexUseCase>()
    private val saveZipEntriesToFolderUseCase = mock<SaveZipEntriesToFolderUseCase>()
    private val extractZipEntriesForUploadUseCase = mock<ExtractZipEntriesForUploadUseCase>()
    private val insertPendingUploadsForFilesUseCase = mock<InsertPendingUploadsForFilesUseCase>()
    private val startUploadsWorkerAndWaitUntilIsStartedUseCase =
        mock<StartUploadsWorkerAndWaitUntilIsStartedUseCase>()
    private val monitorPendingTransfersUntilResolvedUseCase =
        mock<MonitorPendingTransfersUntilResolvedUseCase>()
    private val invalidateCancelTokenUseCase = mock<InvalidateCancelTokenUseCase>()
    private val deleteAllPendingTransfersUseCase = mock<DeleteAllPendingTransfersUseCase>()

    private val underTest = ZipExtractAllRunner(
        getZipArchiveIndexUseCase = getZipArchiveIndexUseCase,
        saveZipEntriesToFolderUseCase = saveZipEntriesToFolderUseCase,
        extractZipEntriesForUploadUseCase = extractZipEntriesForUploadUseCase,
        insertPendingUploadsForFilesUseCase = insertPendingUploadsForFilesUseCase,
        startUploadsWorkerAndWaitUntilIsStartedUseCase = startUploadsWorkerAndWaitUntilIsStartedUseCase,
        monitorPendingTransfersUntilResolvedUseCase = monitorPendingTransfersUntilResolvedUseCase,
        invalidateCancelTokenUseCase = invalidateCancelTokenUseCase,
        deleteAllPendingTransfersUseCase = deleteAllPendingTransfersUseCase,
        zipExtractAllOutcomeMapper = ZipExtractAllOutcomeMapper(),
    )

    private val deviceRequest = ZipExtractAllRequest(
        archivePath = ARCHIVE,
        archiveName = "Summer Trip.zip",
        destination = ZipExtractAllDestination.Device(TREE),
    )
    private val cloudRequest = deviceRequest.copy(
        destination = ZipExtractAllDestination.CloudDrive(NodeId(FOLDER_ID)),
    )

    @BeforeEach
    fun setUp() {
        reset(
            getZipArchiveIndexUseCase,
            saveZipEntriesToFolderUseCase,
            extractZipEntriesForUploadUseCase,
            insertPendingUploadsForFilesUseCase,
            startUploadsWorkerAndWaitUntilIsStartedUseCase,
            monitorPendingTransfersUntilResolvedUseCase,
            invalidateCancelTokenUseCase,
            deleteAllPendingTransfersUseCase,
        )
        whenever(monitorPendingTransfersUntilResolvedUseCase(TransferType.GENERAL_UPLOAD))
            .thenReturn(flowOf(emptyList()))
        val index = ZipArchiveIndex(
            archivePath = ARCHIVE,
            entries = listOf(
                entry(0, "Photos", isDirectory = true),
                entry(1, "Photos/a.jpg"),
                entry(2, "cover.jpg"),
            ).associateBy { it.path },
            isEncrypted = false,
        )
        getZipArchiveIndexUseCase.stub { onBlocking { invoke(ARCHIVE) } doAnswer { index } }
    }

    @Test
    fun `test that a device extraction puts every top level item in a folder named after the zip`() =
        runTest {
            val finished = ZipBatchExtractionState.Finished(
                extractedPaths = listOf("Summer Trip/Photos/a.jpg", "Summer Trip/cover.jpg"),
                failures = emptyMap(),
            )
            whenever(
                saveZipEntriesToFolderUseCase(
                    any(),
                    any(),
                    any(),
                    anyOrNull(),
                    anyOrNull(),
                    anyOrNull(),
                )
            )
                .thenReturn(flowOf(finished))

            val result = underTest(deviceRequest, password = null) {}

            verify(saveZipEntriesToFolderUseCase)(
                ARCHIVE,
                listOf("Photos", "cover.jpg"),
                UriPath(TREE),
                null,
                "Summer Trip",
            )
            assertThat(result.outcome).isEqualTo(
                ZipExtractAllOutcome.Finished(
                    totalCount = 2,
                    succeededCount = 2,
                    failedNames = emptyList(),
                    failureReason = null,
                )
            )
        }

    @Test
    fun `test that progress is passed on while the batch runs`() = runTest {
        val progress = ZipBatchExtractionState.InProgress(1, 2, "cover.jpg", 5L, 10L)
        whenever(
            saveZipEntriesToFolderUseCase(
                any(),
                any(),
                any(),
                anyOrNull(),
                anyOrNull(),
                anyOrNull(),
            )
        )
            .thenReturn(
                flowOf(progress, ZipBatchExtractionState.Finished(listOf("a"), emptyMap()))
            )
        val reported = mutableListOf<ZipBatchExtractionState.InProgress>()

        underTest(deviceRequest, password = null) { reported += it }

        assertThat(reported).containsExactly(progress)
    }

    @Test
    fun `test that a cloud extraction uploads the folder named after the zip`() = runTest {
        val root = "/cache/zip_browser_save/1/Summer Trip"
        whenever(
            extractZipEntriesForUploadUseCase(
                any(),
                any(),
                anyOrNull(),
                anyOrNull(),
                anyOrNull(),
            )
        )
            .thenReturn(
                flowOf(
                    ZipBatchExtractionState.Finished(
                        extractedPaths = listOf("$root/Photos/a.jpg", "$root/cover.jpg"),
                        failures = emptyMap(),
                        rootPaths = listOf(root),
                    )
                )
            )

        val result = underTest(cloudRequest, password = null) {}

        verify(extractZipEntriesForUploadUseCase)(
            ARCHIVE,
            listOf("Photos", "cover.jpg"),
            null,
            "Summer Trip",
        )
        verify(insertPendingUploadsForFilesUseCase)(
            pathsAndNames = mapOf(root to null),
            parentFolderId = NodeId(FOLDER_ID),
            isHighPriority = false,
            pitagTrigger = PitagTrigger.NotApplicable,
        )
        verify(startUploadsWorkerAndWaitUntilIsStartedUseCase)()
        assertThat((result.outcome as ZipExtractAllOutcome.Finished).succeededCount).isEqualTo(2)
    }

    @Test
    fun `test that the cancel token is let go and the pending transfers deleted once the upload has been scanned`() = runTest {
        val root = "/cache/zip_browser_save/1/Summer Trip"
        whenever(
            extractZipEntriesForUploadUseCase(
                any(),
                any(),
                anyOrNull(),
                anyOrNull(),
                anyOrNull(),
            )
        )
            .thenReturn(
                flowOf(
                    ZipBatchExtractionState.Finished(
                        extractedPaths = listOf("$root/cover.jpg"),
                        failures = emptyMap(),
                        rootPaths = listOf(root),
                    )
                )
            )

        underTest(cloudRequest, password = null) {}

        inOrder(
            insertPendingUploadsForFilesUseCase,
            startUploadsWorkerAndWaitUntilIsStartedUseCase,
            monitorPendingTransfersUntilResolvedUseCase,
            invalidateCancelTokenUseCase,
            deleteAllPendingTransfersUseCase,
        ) {
            verify(insertPendingUploadsForFilesUseCase)(any(), any(), any(), any())
            verify(startUploadsWorkerAndWaitUntilIsStartedUseCase)()
            verify(monitorPendingTransfersUntilResolvedUseCase)(TransferType.GENERAL_UPLOAD)
            verify(invalidateCancelTokenUseCase)()
            verify(deleteAllPendingTransfersUseCase)()
        }
    }

    @Test
    fun `test that nothing is uploaded when no file came out`() = runTest {
        whenever(
            extractZipEntriesForUploadUseCase(
                any(),
                any(),
                anyOrNull(),
                anyOrNull(),
                anyOrNull(),
            )
        )
            .thenReturn(
                flowOf(
                    ZipBatchExtractionState.Finished(
                        extractedPaths = emptyList(),
                        failures = mapOf("cover.jpg" to ZipArchiveException.PasswordRequired),
                    )
                )
            )

        underTest(cloudRequest, password = null) {}

        verifyNoInteractions(insertPendingUploadsForFilesUseCase)
    }

    @Test
    fun `test that an upload that cannot start is reported`() = runTest {
        whenever(
            extractZipEntriesForUploadUseCase(
                any(),
                any(),
                anyOrNull(),
                anyOrNull(),
                anyOrNull(),
            )
        )
            .thenReturn(
                flowOf(
                    ZipBatchExtractionState.Finished(
                        extractedPaths = listOf("/root/cover.jpg"),
                        failures = emptyMap(),
                        rootPaths = listOf("/root"),
                    )
                )
            )
        startUploadsWorkerAndWaitUntilIsStartedUseCase.stub {
            onBlocking { invoke() } doAnswer { throw IllegalStateException("no worker") }
        }

        val result = underTest(cloudRequest, password = null) {}

        assertThat(result.outcome)
            .isEqualTo(ZipExtractAllOutcome.Stopped(ZipExtractAllStopReason.UploadNotStarted))
    }

    @Test
    fun `test that a lost connection is reported as such`() = runTest {
        whenever(
            saveZipEntriesToFolderUseCase(
                any(),
                any(),
                any(),
                anyOrNull(),
                anyOrNull(),
                anyOrNull(),
            )
        )
            .thenReturn(
                flowOf(ZipBatchExtractionState.Failed(ZipArchiveException.RemoteReadFailed()))
            )

        val result = underTest(deviceRequest, password = null) {}

        assertThat(result.outcome)
            .isEqualTo(ZipExtractAllOutcome.Stopped(ZipExtractAllStopReason.NoConnection))
    }

    @Test
    fun `test that an archive that cannot be read is reported`() = runTest {
        getZipArchiveIndexUseCase.stub {
            onBlocking { invoke(ARCHIVE) } doAnswer { throw ZipArchiveException.Corrupted() }
        }

        val result = underTest(deviceRequest, password = null) {}

        assertThat(result.outcome)
            .isEqualTo(ZipExtractAllOutcome.Stopped(ZipExtractAllStopReason.Unreadable))
        verifyNoInteractions(saveZipEntriesToFolderUseCase)
    }

    private fun entry(index: Int, path: String, isDirectory: Boolean = false) = ZipArchiveEntry(
        index = index,
        path = path,
        name = path.substringAfterLast('/'),
        parentPath = path.substringBeforeLast('/', "").takeIf { it.isNotEmpty() },
        size = 1L,
        modificationTime = 0L,
        isDirectory = isDirectory,
        isEncrypted = false,
        isNameDecodable = true,
    )

    private companion object {
        const val ARCHIVE = "/storage/Summer Trip.zip"
        const val TREE = "content://tree/primary%3ADownload"
        const val FOLDER_ID = 42L
    }
}
