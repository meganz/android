package mega.privacy.android.app.presentation.documentscanner

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.app.presentation.documentscanner.SaveScannedDocumentsViewModel.Companion.DATE_TIME_FORMAT
import mega.privacy.android.app.presentation.documentscanner.SaveScannedDocumentsViewModel.Companion.EXTRA_CLOUD_DRIVE_PARENT_HANDLE
import mega.privacy.android.app.presentation.documentscanner.SaveScannedDocumentsViewModel.Companion.EXTRA_ORIGINATED_FROM_CHAT
import mega.privacy.android.app.presentation.documentscanner.SaveScannedDocumentsViewModel.Companion.EXTRA_SCAN_PDF_URI
import mega.privacy.android.app.presentation.documentscanner.SaveScannedDocumentsViewModel.Companion.EXTRA_SCAN_SOLO_IMAGE_URI
import mega.privacy.android.app.presentation.documentscanner.SaveScannedDocumentsViewModel.Companion.INITIAL_FILENAME_FORMAT
import mega.privacy.android.app.presentation.documentscanner.model.ScanDestination
import mega.privacy.android.app.presentation.documentscanner.model.ScanFileType
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.documentscanner.ScanFilenameValidationStatus
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetRootNodeIdUseCase
import mega.privacy.android.domain.usecase.documentscanner.ValidateScanFilenameUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.MoveScanToUploadFolderUseCase
import mega.privacy.android.domain.usecase.node.GetAncestorsIdsUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInCloudDriveUseCase
import mega.privacy.android.feature_flags.AppFeatures
import mega.privacy.mobile.analytics.event.DocumentScannerSaveImageToChatEvent
import mega.privacy.mobile.analytics.event.DocumentScannerSaveImageToCloudDriveEvent
import mega.privacy.mobile.analytics.event.DocumentScannerSavePDFToChatEvent
import mega.privacy.mobile.analytics.event.DocumentScannerSavePDFToCloudDriveEvent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.spy
import org.mockito.kotlin.whenever
import java.io.File
import java.util.Calendar
import java.util.Locale

/**
 * Test class for [SaveScannedDocumentsViewModel]
 */
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SaveScannedDocumentsViewModelTest {

    private lateinit var underTest: SaveScannedDocumentsViewModel

    private val validateScanFilenameUseCase = spy<ValidateScanFilenameUseCase>()
    private val moveScanToUploadFolderUseCase = mock<MoveScanToUploadFolderUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val getRootNodeIdUseCase = mock<GetRootNodeIdUseCase>()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()
    private val isNodeInCloudDriveUseCase = mock<IsNodeInCloudDriveUseCase>()
    private val getAncestorsIdsUseCase = mock<GetAncestorsIdsUseCase>()
    private var savedStateHandle = SavedStateHandle(mapOf())

    private val cloudDriveParentHandle = 123456L
    private val pdfUriPath = "/data/user/0/app_location/cache/test_scan.pdf"
    private val pdfUri = mock<Uri> {
        on { toString() } doReturn "/data/user/0/app_location/cache/test_scan.pdf"
        on { path } doReturn pdfUriPath
    }
    private val soloImageUri = mock<Uri> {
        on { toString() } doReturn "/data/user/0/app_location/cache/test_solo_scan.jpg"
        on { path } doReturn "/data/user/0/app_location/cache/test_solo_scan.jpg"
    }

    private var originalLocale = Locale.getDefault()

    private fun initViewModel() {
        underTest = SaveScannedDocumentsViewModel(
            validateScanFilenameUseCase = validateScanFilenameUseCase,
            moveScanToUploadFolderUseCase = moveScanToUploadFolderUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getRootNodeIdUseCase = getRootNodeIdUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            isNodeInCloudDriveUseCase = isNodeInCloudDriveUseCase,
            getAncestorsIdsUseCase = getAncestorsIdsUseCase,
            args = SaveScannedDocumentsViewModel.Args(
                originatedFromChat = savedStateHandle[EXTRA_ORIGINATED_FROM_CHAT] ?: false,
                savedStateHandle[EXTRA_CLOUD_DRIVE_PARENT_HANDLE] ?: -1,
                savedStateHandle[EXTRA_SCAN_PDF_URI] ?: Uri.EMPTY,
                savedStateHandle[EXTRA_SCAN_SOLO_IMAGE_URI] ?: Uri.EMPTY,
                savedStateHandle[INITIAL_FILENAME_FORMAT] ?: ""
            ),
        )
    }

    @BeforeEach
    fun reset() {
        savedStateHandle = SavedStateHandle(mapOf())
        reset(
            moveScanToUploadFolderUseCase,
            getFeatureFlagValueUseCase,
            getRootNodeIdUseCase,
            getNodeByIdUseCase,
            isNodeInCloudDriveUseCase,
            getAncestorsIdsUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun `test that state parameters without any logic checking are immediately set upon initialization`() =
        runTest {
            val originatedFromChat = false
            savedStateHandle[EXTRA_ORIGINATED_FROM_CHAT] =
                originatedFromChat
            savedStateHandle[EXTRA_CLOUD_DRIVE_PARENT_HANDLE] =
                cloudDriveParentHandle
            savedStateHandle[EXTRA_SCAN_PDF_URI] = pdfUri
            savedStateHandle[EXTRA_SCAN_SOLO_IMAGE_URI] = soloImageUri

            initViewModel()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.originatedFromChat).isEqualTo(originatedFromChat)
                assertThat(state.cloudDriveParentHandle).isEqualTo(cloudDriveParentHandle)
                assertThat(state.pdfUri).isEqualTo(pdfUri)
                assertThat(state.soloImageUri).isEqualTo(soloImageUri)
            }
        }

    @Test
    fun `test that the default scan destination is set to cloud drive upon initialization if document scanning is accessed anywhere other than chat`() =
        runTest {
            savedStateHandle[EXTRA_ORIGINATED_FROM_CHAT] = false

            initViewModel()

            underTest.uiState.test {
                assertThat(awaitItem().scanDestination).isEqualTo(ScanDestination.CloudDrive)
            }
        }

    @Test
    fun `test that the default scan destination is set to chat upon initialization if document scanning is accessed from chat`() =
        runTest {
            savedStateHandle[EXTRA_ORIGINATED_FROM_CHAT] = true

            initViewModel()

            underTest.uiState.test {
                assertThat(awaitItem().scanDestination).isEqualTo(ScanDestination.Chat)
            }
        }

    @Test
    fun `test that the default scan file type is set to PDF upon initialization`() =
        runTest {
            initViewModel()

            underTest.uiState.test {
                assertThat(awaitItem().scanFileType).isEqualTo(ScanFileType.Pdf)
            }
        }

    @Test
    fun `test that the default filename ends with PDF upon initialization`() = runTest {
        val calendar = Calendar.getInstance()
        Locale.setDefault(Locale.ENGLISH)
        Mockito.mockStatic(Calendar::class.java).use {
            val format = "Scanned_%1\$s"
            whenever(Calendar.getInstance()) doReturn calendar
            val dateString = String.format(
                Locale.getDefault(),
                DATE_TIME_FORMAT,
                calendar,
            )

            savedStateHandle[INITIAL_FILENAME_FORMAT] = format

            val expectedFilename = String.format(
                Locale.getDefault(),
                format,
                dateString,
            ) + ".pdf"

            initViewModel()

            underTest.uiState.test {
                assertThat(awaitItem().filename).isEqualTo(expectedFilename)
            }
        }
    }

    @Test
    fun `test that both filename and filename validation status are updated when the filename changes`() =
        runTest {
            val filename = "New Scan.pdf"

            initViewModel()
            // Just to ensure that the selected scan file type is a PDF
            underTest.onScanFileTypeSelected(ScanFileType.Pdf)
            underTest.onFilenameChanged(filename)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.filename).isEqualTo(filename)
                assertThat(state.filenameValidationStatus).isEqualTo(
                    ScanFilenameValidationStatus.ValidFilename
                )
            }
        }

    @Test
    fun `test that the snackbar is shown when confirming a valid filename with an incorrect extension`() =
        runTest {
            initViewModel()

            underTest.onFilenameConfirmed("New Filename.jpg")

            underTest.uiState.test {
                assertThat(awaitItem().snackbarMessage).isEqualTo(
                    triggered(
                        ScanFilenameValidationStatus.IncorrectFilenameExtension
                    )
                )
            }
        }

    @Test
    fun `test that the snackbar is shown when confirming a valid filename without an extension`() =
        runTest {
            initViewModel()

            underTest.onFilenameConfirmed("New Filename")

            underTest.uiState.test {
                assertThat(awaitItem().snackbarMessage).isEqualTo(
                    triggered(
                        ScanFilenameValidationStatus.MissingFilenameExtension
                    )
                )
            }
        }

    @Test
    fun `test that the snackbar is not shown when confirming a filename with invalid characters`() =
        runTest {
            initViewModel()

            underTest.onFilenameConfirmed("New Filename?.pdf")

            underTest.uiState.test {
                assertThat(awaitItem().snackbarMessage).isEqualTo(consumed())
            }
        }

    @Test
    fun `test that the snackbar is not shown when confirming a valid filename`() = runTest {
        initViewModel()

        underTest.onFilenameConfirmed("New Filename.pdf")

        underTest.uiState.test {
            assertThat(awaitItem().snackbarMessage).isEqualTo(consumed())
        }
    }

    @Test
    fun `test that the snackbar is shown when proceeding to upload the scanned documents using a blank filename`() =
        runTest {
            initViewModel()

            underTest.onFilenameChanged("")
            underTest.onSaveButtonClicked()

            underTest.uiState.test {
                assertThat(awaitItem().snackbarMessage).isEqualTo(
                    triggered(ScanFilenameValidationStatus.EmptyFilename)
                )
            }
        }

    @Test
    fun `test that the snackbar is shown when proceeding to upload the scanned documents using a valid filename with an incorrect extension`() =
        runTest {
            initViewModel()

            underTest.onScanFileTypeSelected(ScanFileType.Pdf)
            underTest.onFilenameChanged("New Filename.jpg")
            underTest.onSaveButtonClicked()

            underTest.uiState.test {
                assertThat(awaitItem().snackbarMessage).isEqualTo(
                    triggered(
                        ScanFilenameValidationStatus.IncorrectFilenameExtension
                    )
                )
            }
        }

    @Test
    fun `test that the snackbar is not shown when proceeding to upload the scanned documents using a filename with invalid characters`() =
        runTest {
            initViewModel()

            underTest.onFilenameChanged("New Filename?.pdf")
            underTest.onSaveButtonClicked()

            underTest.uiState.test {
                assertThat(awaitItem().snackbarMessage).isEqualTo(consumed())
            }
        }

    @Test
    fun `test that the snackbar is not shown when proceeding to upload the scanned documents using a valid filename`() =
        runTest {
            initViewModel()

            underTest.onFilenameChanged("New Filename.pdf")
            underTest.onSaveButtonClicked()

            underTest.uiState.test {
                assertThat(awaitItem().snackbarMessage).isEqualTo(consumed())
            }
        }

    @Test
    fun `test that the filename is unchanged when the new scan file type suffix exists in the filename`() =
        runTest {
            val previousFilename = "New Scan.pdf"
            val newScanFileType = ScanFileType.Pdf

            initViewModel()
            // First, set the new filename
            underTest.onFilenameChanged(previousFilename)
            // Then, change the scan file type
            underTest.onScanFileTypeSelected(newScanFileType)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.filename).isEqualTo(previousFilename)
                assertThat(state.scanFileType).isEqualTo(newScanFileType)
            }
        }

    @Test
    fun `test that the filename suffix ends in pdf when the old scan file type is JPG and the new scan file type is PDF`() =
        runTest {
            val previousFilename = "New Scan.pdf"
            val previousScanFileType = ScanFileType.Pdf
            val newScanFileType = ScanFileType.Jpg

            initViewModel()
            // First, set the old filename and scan file type
            underTest.onFilenameChanged(previousFilename)
            underTest.onScanFileTypeSelected(previousScanFileType)

            // Then, change to a different scan file type
            underTest.onScanFileTypeSelected(newScanFileType)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.filename).isEqualTo("New Scan${newScanFileType.fileSuffix}")
                assertThat(state.scanFileType).isEqualTo(newScanFileType)
            }
        }

    @Test
    fun `test that the filename suffix ends in jpg when the old scan file type is PDF and the new scan file type is JPG`() =
        runTest {
            val previousFilename = "New Scan.jpg"
            val previousScanFileType = ScanFileType.Jpg
            val newScanFileType = ScanFileType.Pdf

            initViewModel()
            // First, set the old filename and scan file type
            underTest.onFilenameChanged(previousFilename)
            underTest.onScanFileTypeSelected(previousScanFileType)

            // Then, change to a different scan file type
            underTest.onScanFileTypeSelected(newScanFileType)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.filename).isEqualTo("New Scan${newScanFileType.fileSuffix}")
                assertThat(state.scanFileType).isEqualTo(newScanFileType)
            }
        }

    @Test
    fun `test that the new filename suffix is simply appended when the old filename does not contain the suffix of the old or new scan file type`() =
        runTest {
            val newScanFileType = ScanFileType.Jpg

            initViewModel()
            // First, set the old filename and scan file type
            underTest.onFilenameChanged("New Scan.pdf")
            underTest.onScanFileTypeSelected(ScanFileType.Pdf)

            // Next, update the filename without the suffix
            underTest.onFilenameChanged("New Scan")
            // Then, change to a different scan file type
            underTest.onScanFileTypeSelected(newScanFileType)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.filename).isEqualTo("New Scan${newScanFileType.fileSuffix}")
                assertThat(state.scanFileType).isEqualTo(newScanFileType)
            }
        }

    @Test
    fun `test that the scans are not uploaded when the filename is valid but the Uri to be uploaded is missing`() =
        runTest {
            // This assumes that no URIs for both PDF and Solo Image were not initialized
            initViewModel()

            underTest.onFilenameChanged("new_filename.pdf")
            underTest.onScanFileTypeSelected(ScanFileType.Pdf)
            underTest.onScanDestinationSelected(ScanDestination.CloudDrive)
            // Trigger the scan uploading process
            underTest.onSaveButtonClicked()

            underTest.uiState.test {
                assertThat(awaitItem().uploadScansEvent).isEqualTo(consumed())
            }
        }

    @Test
    fun `test that the scans are not uploaded when the filename and Uri to be uploaded are valid but the Uri path is missing`() =
        runTest {
            // Initialize the PDF and Solo Image URIs with null Uri paths
            val modifiedPdfUri = mock<Uri> {
                on { toString() } doReturn "/data/user/0/app_location/cache/test_scan.pdf"
                on { path } doReturn null
            }
            val modifiedSoloImageUri = mock<Uri> {
                on { toString() } doReturn "/data/user/0/app_location/cache/test_solo_scan.jpg"
                on { path } doReturn null
            }
            savedStateHandle[EXTRA_ORIGINATED_FROM_CHAT] =
                false
            savedStateHandle[EXTRA_CLOUD_DRIVE_PARENT_HANDLE] =
                cloudDriveParentHandle
            savedStateHandle[EXTRA_SCAN_PDF_URI] = modifiedPdfUri
            savedStateHandle[EXTRA_SCAN_SOLO_IMAGE_URI] =
                modifiedSoloImageUri

            initViewModel()

            underTest.onFilenameChanged("new_filename.pdf")
            underTest.onScanFileTypeSelected(ScanFileType.Pdf)
            underTest.onScanDestinationSelected(ScanDestination.CloudDrive)
            // Trigger the scan uploading process
            underTest.onSaveButtonClicked()

            underTest.uiState.test {
                assertThat(awaitItem().uploadScansEvent).isEqualTo(consumed())
            }
        }

    @Test
    fun `test that the scans are not uploaded when the filename and Uri and its path are valid but an error occurred in the renaming process`() =
        runTest {
            val newFilename = "new_filename.pdf"
            // Initialize the PDF and Solo Image URIs
            savedStateHandle[EXTRA_ORIGINATED_FROM_CHAT] = false
            savedStateHandle[EXTRA_CLOUD_DRIVE_PARENT_HANDLE] =
                cloudDriveParentHandle
            savedStateHandle[EXTRA_SCAN_PDF_URI] = pdfUri
            savedStateHandle[EXTRA_SCAN_SOLO_IMAGE_URI] = soloImageUri
            whenever(
                moveScanToUploadFolderUseCase(
                    originalUriPath = UriPath(pdfUriPath),
                    newFilename = newFilename,
                )
            ).thenThrow(RuntimeException())

            initViewModel()

            underTest.onFilenameChanged(newFilename)
            underTest.onScanFileTypeSelected(ScanFileType.Pdf)
            underTest.onScanDestinationSelected(ScanDestination.CloudDrive)
            // Trigger the scan uploading process
            assertDoesNotThrow { underTest.onSaveButtonClicked() }

            underTest.uiState.test {
                assertThat(awaitItem().uploadScansEvent).isEqualTo(consumed())
            }
        }

    @Test
    fun `test that onSaveButtonClicked moves the already moved scan when the scan is saved again`() =
        runTest {
            val newFilename = "new_filename.pdf"
            val movedPath = "/data/user/0/app_location/cache/scansMEGA/first/new_filename.pdf"
            val movedFile = mock<File> {
                on { absolutePath } doReturn movedPath
            }
            val movedAgainFile = mock<File> {
                on { absolutePath } doReturn "/data/user/0/app_location/cache/scansMEGA/second/new_filename.pdf"
            }
            savedStateHandle[EXTRA_SCAN_PDF_URI] = pdfUri
            whenever(
                moveScanToUploadFolderUseCase(
                    originalUriPath = UriPath(pdfUriPath),
                    newFilename = newFilename,
                )
            ).thenReturn(movedFile)
            whenever(
                moveScanToUploadFolderUseCase(
                    originalUriPath = UriPath(movedPath),
                    newFilename = newFilename,
                )
            ).thenReturn(movedAgainFile)

            initViewModel()
            underTest.onFilenameChanged(newFilename)
            underTest.onScanFileTypeSelected(ScanFileType.Pdf)
            underTest.onSaveButtonClicked()
            underTest.onUploadScansEventConsumed()
            underTest.onSaveButtonClicked()

            underTest.uiState.test {
                assertThat(awaitItem().uploadScansEvent).isEqualTo(triggered(movedAgainFile))
            }
        }

    @Test
    fun `test that the scans with the correct filename are uploaded`() = runTest {
        val newFilename = "new_filename.pdf"
        val fileToUpload = mock<File>()
        savedStateHandle[EXTRA_ORIGINATED_FROM_CHAT] = false
        savedStateHandle[EXTRA_CLOUD_DRIVE_PARENT_HANDLE] =
            cloudDriveParentHandle
        savedStateHandle[EXTRA_SCAN_PDF_URI] = pdfUri
        savedStateHandle[EXTRA_SCAN_SOLO_IMAGE_URI] = soloImageUri
        whenever(
            moveScanToUploadFolderUseCase(
                originalUriPath = UriPath(pdfUriPath),
                newFilename = newFilename,
            )
        ).thenReturn(fileToUpload)

        initViewModel()

        underTest.onFilenameChanged(newFilename)
        underTest.onScanFileTypeSelected(ScanFileType.Pdf)
        underTest.onScanDestinationSelected(ScanDestination.CloudDrive)
        // Trigger the scan uploading process
        underTest.onSaveButtonClicked()

        underTest.uiState.test {
            assertThat(awaitItem().uploadScansEvent).isEqualTo(triggered(fileToUpload))
        }
    }

    @Test
    fun `test that the resulting scan file type is changed to PDF format`() =
        testScanFileType(ScanFileType.Pdf)

    @Test
    fun `test that the resulting scan file type is changed to JPG format`() =
        testScanFileType(ScanFileType.Jpg)

    private fun testScanFileType(scanFileType: ScanFileType) = runTest {
        initViewModel()
        underTest.onScanFileTypeSelected(scanFileType)

        underTest.uiState.test {
            assertThat(awaitItem().scanFileType).isEqualTo(scanFileType)
        }
    }

    @Test
    fun `test that the scan destination is changed to cloud drive`() =
        testScanDestination(ScanDestination.CloudDrive)

    @Test
    fun `test that the scan destination is changed to chat`() =
        testScanDestination(ScanDestination.Chat)

    private fun testScanDestination(scanDestination: ScanDestination) = runTest {
        initViewModel()
        underTest.onScanDestinationSelected(scanDestination)

        underTest.uiState.test {
            assertThat(awaitItem().scanDestination).isEqualTo(scanDestination)
        }
    }

    @Test
    fun `test that the snackbar message is consumed`() = runTest {
        initViewModel()
        underTest.onSnackbarMessageConsumed()

        underTest.uiState.test {
            assertThat(awaitItem().snackbarMessage).isEqualTo(consumed())
        }
    }

    @Test
    fun `test that the state event to upload the scanned documents is consumed`() = runTest {
        initViewModel()
        underTest.onUploadScansEventConsumed()

        underTest.uiState.test {
            assertThat(awaitItem().uploadScansEvent).isEqualTo(consumed())
        }
    }

    @ParameterizedTest(name = "when scan file type is {0} and the destination is {1}")
    @MethodSource("provideScanFileTypeAndDestination")
    fun `test that correct analytics event is tracked`(
        scanFileType: ScanFileType,
        scanDestination: ScanDestination,
    ) = runTest {
        initViewModel()
        underTest.logDocumentScanEvent(scanFileType, scanDestination)
        when {
            scanFileType == ScanFileType.Pdf && scanDestination == ScanDestination.CloudDrive ->
                assertThat(analyticsExtension.events.first()).isInstanceOf(
                    DocumentScannerSavePDFToCloudDriveEvent::class.java
                )

            scanFileType == ScanFileType.Pdf && scanDestination == ScanDestination.Chat ->
                assertThat(analyticsExtension.events.first()).isInstanceOf(
                    DocumentScannerSavePDFToChatEvent::class.java
                )

            scanFileType == ScanFileType.Jpg && scanDestination == ScanDestination.CloudDrive ->
                assertThat(analyticsExtension.events.first()).isInstanceOf(
                    DocumentScannerSaveImageToCloudDriveEvent::class.java
                )

            scanFileType == ScanFileType.Jpg && scanDestination == ScanDestination.Chat ->
                assertThat(analyticsExtension.events.first()).isInstanceOf(
                    DocumentScannerSaveImageToChatEvent::class.java
                )
        }
    }

    private fun provideScanFileTypeAndDestination() = listOf(
        Arguments.of(ScanFileType.Pdf, ScanDestination.CloudDrive),
        Arguments.of(ScanFileType.Pdf, ScanDestination.Chat),
        Arguments.of(ScanFileType.Jpg, ScanDestination.CloudDrive),
        Arguments.of(ScanFileType.Jpg, ScanDestination.Chat),
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `test that isCloudExplorerAvailable is true when CloudExplorer feature flag is enabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(AppFeatures.CloudExplorer)).thenReturn(true)

            initViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().isCloudExplorerAvailable).isTrue()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `test that isCloudExplorerAvailable is false when CloudExplorer feature flag is disabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(AppFeatures.CloudExplorer)).thenReturn(false)

            initViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().isCloudExplorerAvailable).isFalse()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `test that isCloudExplorerAvailable defaults to false when the feature flag lookup throws`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(AppFeatures.CloudExplorer))
                .thenThrow(RuntimeException("boom"))

            initViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().isCloudExplorerAvailable).isFalse()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `test that parentsList stays empty when cloudDriveParentHandle is not provided`() =
        runTest {
            initViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().parentsList).isEmpty()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `test that parentsList stays empty when cloudDriveParentHandle equals root node`() =
        runTest {
            savedStateHandle[EXTRA_CLOUD_DRIVE_PARENT_HANDLE] = cloudDriveParentHandle
            whenever(getRootNodeIdUseCase()).thenReturn(NodeId(cloudDriveParentHandle))

            initViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().parentsList).isEmpty()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `test that parentsList drops the root from the ancestor chain for a cloud drive folder`() =
        runTest {
            val parentNodeId = NodeId(cloudDriveParentHandle)
            val ancestorImmediate = NodeId(20L)
            val ancestorRoot = NodeId(10L)
            val parentNode = mock<TypedNode>()

            savedStateHandle[EXTRA_CLOUD_DRIVE_PARENT_HANDLE] = cloudDriveParentHandle
            whenever(getRootNodeIdUseCase()).thenReturn(ancestorRoot)
            whenever(getNodeByIdUseCase(parentNodeId)).thenReturn(parentNode)
            whenever(isNodeInCloudDriveUseCase(cloudDriveParentHandle)).thenReturn(true)
            whenever(getAncestorsIdsUseCase(parentNode)).thenReturn(
                listOf(ancestorImmediate, ancestorRoot)
            )

            initViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.parentsList).containsExactly(
                    ancestorImmediate,
                    parentNodeId,
                ).inOrder()
                assertThat(state.nodeSourceType).isEqualTo(NodeSourceType.CLOUD_DRIVE)
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `test that parentsList keeps the full ancestor chain marked as incoming shares when node is not in cloud drive`() =
        runTest {
            val parentNodeId = NodeId(cloudDriveParentHandle)
            val topShare = NodeId(30L)
            val parentNode = mock<TypedNode>()

            savedStateHandle[EXTRA_CLOUD_DRIVE_PARENT_HANDLE] = cloudDriveParentHandle
            whenever(getRootNodeIdUseCase()).thenReturn(NodeId(99L))
            whenever(getNodeByIdUseCase(parentNodeId)).thenReturn(parentNode)
            whenever(isNodeInCloudDriveUseCase(cloudDriveParentHandle)).thenReturn(false)
            whenever(getAncestorsIdsUseCase(parentNode)).thenReturn(listOf(topShare))

            initViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.parentsList).containsExactly(topShare, parentNodeId).inOrder()
                assertThat(state.nodeSourceType).isEqualTo(NodeSourceType.INCOMING_SHARES)
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `test that parentsList stays empty when getNodeByIdUseCase returns null`() = runTest {
        savedStateHandle[EXTRA_CLOUD_DRIVE_PARENT_HANDLE] = cloudDriveParentHandle
        whenever(getRootNodeIdUseCase()).thenReturn(NodeId(99L))
        whenever(getNodeByIdUseCase(NodeId(cloudDriveParentHandle))).thenReturn(null)

        initViewModel()
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().parentsList).isEmpty()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `test that parentsList stays empty when use case throws`() = runTest {
        savedStateHandle[EXTRA_CLOUD_DRIVE_PARENT_HANDLE] = cloudDriveParentHandle
        whenever(getRootNodeIdUseCase()).thenThrow(RuntimeException("boom"))

        initViewModel()
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().parentsList).isEmpty()
        }
    }

    companion object {
        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()
    }
}