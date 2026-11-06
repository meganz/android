package mega.privacy.android.app.presentation.qrcode

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.app.R
import mega.privacy.android.shared.account.presentation.mapper.AvatarContentMapper
import mega.privacy.android.shared.account.presentation.model.PhotoAvatarContent
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.app.presentation.qrcode.mapper.MyQRCodeTextErrorMapper
import mega.privacy.android.app.presentation.qrcode.mycode.model.MyCodeUIState
import mega.privacy.android.core.sharedcomponents.scanner.BarcodeScanResult
import mega.privacy.android.core.sharedcomponents.scanner.BarcodeScanner
import mega.privacy.android.data.mapper.transfer.TransfersActionGroupFinishNotificationBuilder
import mega.privacy.android.data.worker.AreNotificationsEnabledUseCase
import mega.privacy.android.domain.entity.contacts.InviteContactRequest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.qrcode.QRCodeQueryResults
import mega.privacy.android.domain.entity.qrcode.ScannedContactLinkResult
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.CopyToClipBoard
import mega.privacy.android.domain.usecase.GetMyAvatarColorUseCase
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.GetUserFullNameUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.account.qr.GetQRCodeFileUseCase
import mega.privacy.android.domain.usecase.avatar.GetMyAvatarFileUseCase
import mega.privacy.android.domain.usecase.contact.InviteContactWithHandleUseCase
import mega.privacy.android.domain.usecase.file.CheckFileNameCollisionsUseCase
import mega.privacy.android.domain.usecase.file.DoesUriPathHaveSufficientSpaceUseCase
import mega.privacy.android.domain.usecase.file.GetPathByDocumentContentUriUseCase
import mega.privacy.android.domain.usecase.file.SaveFileToDestinationUseCase
import mega.privacy.android.domain.usecase.qrcode.CreateContactLinkUseCase
import mega.privacy.android.domain.usecase.qrcode.DeleteQRCodeUseCase
import mega.privacy.android.domain.usecase.qrcode.ParseScannedContactLinkHandleUseCase
import mega.privacy.android.domain.usecase.qrcode.QueryScannedContactLinkUseCase
import mega.privacy.android.domain.usecase.qrcode.ResetContactLinkUseCase
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.jupiter.api.TestInstance
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.anyVararg
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File

/**
 * Test cases for [QRCodeViewModel]
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class QRCodeViewModelTest {

    private lateinit var underTest: QRCodeViewModel

    private val copyToClipBoard = mock<CopyToClipBoard>()
    private val createContactLinkUseCase: CreateContactLinkUseCase = mock()
    private val deleteQRCodeUseCase: DeleteQRCodeUseCase = mock()
    private val getQRCodeFileUseCase: GetQRCodeFileUseCase = mock()
    private val resetContactLinkUseCase: ResetContactLinkUseCase = mock()
    private val getMyAvatarColorUseCase: GetMyAvatarColorUseCase = mock()
    private val getMyAvatarFileUseCase: GetMyAvatarFileUseCase = mock()
    private val getUserFullNameUseCase: GetUserFullNameUseCase = mock()
    private val queryScannedContactLinkUseCase = mock<QueryScannedContactLinkUseCase>()
    private val parseScannedContactLinkHandleUseCase = mock<ParseScannedContactLinkHandleUseCase>()
    private val inviteContactWithHandleUseCase = mock<InviteContactWithHandleUseCase>()
    private val avatarContentMapper = mock<AvatarContentMapper>()
    private val myQRCodeTextErrorMapper = mock<MyQRCodeTextErrorMapper>()
    private val scannerHandler = mock<BarcodeScanner>()
    private val doesUriPathHaveSufficientSpaceUseCase =
        mock<DoesUriPathHaveSufficientSpaceUseCase>()
    private val getRootNodeUseCase = mock<GetRootNodeUseCase>()
    private val monitorStorageStateEventUseCase = mock<MonitorStorageStateEventUseCase>()
    private val checkFileNameCollisionsUseCase = mock<CheckFileNameCollisionsUseCase>()
    private val saveFileToDestinationUseCase = mock<SaveFileToDestinationUseCase>()
    private val getPathByDocumentContentUriUseCase = mock<GetPathByDocumentContentUriUseCase>()
    private val context = mock<Context>()
    private val areNotificationsEnabledUseCase: AreNotificationsEnabledUseCase = mock()
    private val notificationManager: NotificationManagerCompat = mock()
    private val transfersActionGroupFinishNotificationBuilder: TransfersActionGroupFinishNotificationBuilder =
        mock()

    private val initialContactLink = "https://contact_link1"

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())

        underTest = QRCodeViewModel(
            copyToClipBoard = copyToClipBoard,
            createContactLinkUseCase = createContactLinkUseCase,
            getQRCodeFileUseCase = getQRCodeFileUseCase,
            deleteQRCodeUseCase = deleteQRCodeUseCase,
            resetContactLinkUseCase = resetContactLinkUseCase,
            getMyAvatarColorUseCase = getMyAvatarColorUseCase,
            getUserFullNameUseCase = getUserFullNameUseCase,
            getMyAvatarFileUseCase = getMyAvatarFileUseCase,
            queryScannedContactLinkUseCase = queryScannedContactLinkUseCase,
            parseScannedContactLinkHandleUseCase = parseScannedContactLinkHandleUseCase,
            inviteContactWithHandleUseCase = inviteContactWithHandleUseCase,
            avatarContentMapper = avatarContentMapper,
            myQRCodeTextErrorMapper = myQRCodeTextErrorMapper,
            scannerHandler = scannerHandler,
            doesUriPathHaveSufficientSpaceUseCase = doesUriPathHaveSufficientSpaceUseCase,
            getRootNodeUseCase = getRootNodeUseCase,
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            checkFileNameCollisionsUseCase = checkFileNameCollisionsUseCase,
            saveFileToDestinationUseCase = saveFileToDestinationUseCase,
            getPathByDocumentContentUriUseCase = getPathByDocumentContentUriUseCase,
            areNotificationsEnabledUseCase = areNotificationsEnabledUseCase,
            notificationManager = notificationManager,
            transfersActionGroupFinishNotificationBuilder = transfersActionGroupFinishNotificationBuilder,
            context = context,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `test that initial state is correct`() = runTest {
        underTest.uiState.test {
            val initialState = awaitItem()
            with(initialState) {
                assertThat(myQRCodeState).isEqualTo(MyCodeUIState.Idle)
                assertThat(resultMessage).isInstanceOf(consumed().javaClass)
                assertThat(inviteContactResult).isInstanceOf(consumed().javaClass)
                assertThat(scannedContactLinkResult).isInstanceOf(consumed().javaClass)
                assertThat(uploadFile).isInstanceOf(consumed().javaClass)
                assertThat(showCollision).isInstanceOf(consumed().javaClass)
                assertThat(scannedContactEmail).isNull()
                assertThat(scannedContactAvatarContent).isNull()
            }
        }
    }

    @Test
    fun `test that no contact link text can be copied to clipboard when it is initial state`() =
        runTest {
            underTest.copyContactLink(showConfirmation = true)
            verifyNoInteractions(copyToClipBoard)
        }

    @Test
    fun `test that copyContactLink shows the link copied message when showConfirmation is true`() =
        runTest {
            prepareQRCode()

            underTest.copyContactLink(showConfirmation = true)

            verify(copyToClipBoard).invoke(any(), eq(initialContactLink))
            val result = underTest.uiState.value.resultMessage
            assertThat((result as? StateEventWithContentTriggered)?.content?.first)
                .isEqualTo(sharedR.string.general_link_copied_clipboard)
        }

    @Test
    fun `test that copyContactLink does not show a message when showConfirmation is false`() =
        runTest {
            prepareQRCode()

            underTest.copyContactLink(showConfirmation = false)

            verify(copyToClipBoard).invoke(any(), eq(initialContactLink))
            assertThat(underTest.uiState.value.resultMessage).isInstanceOf(consumed().javaClass)
        }

    @Test
    fun `test that bitmap can be used`() = runTest {
        val expectedBitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        assertThat(expectedBitmap.width).isEqualTo(100)
    }

    @Test
    fun `test that QRCode can be reset successfully`() = runTest {
        prepareQRCode()
        val localAvatarFile = mock<File> {
            on { exists() }.thenReturn(true)
            on { length() }.thenReturn(100)
        }
        val newContactLink = "https://contact_link2"
        whenever(resetContactLinkUseCase()).thenReturn(newContactLink)
        whenever(getMyAvatarFileUseCase(isForceRefresh = false)).thenReturn(localAvatarFile)
        whenever(myQRCodeTextErrorMapper(any())).thenReturn("error")

        underTest.resetQRCode()
        underTest.uiState.test {
            val result = awaitItem()
            assertThat(result.myQRCodeState).isInstanceOf(MyCodeUIState.QRCodeAvailable::class.java)
            assertThat((result.myQRCodeState as MyCodeUIState.QRCodeAvailable).contactLink)
                .isEqualTo(newContactLink)
        }
    }

    @Test
    fun `test that QRCode reset fails when resetContactLink use case throws exception`() = runTest {
        prepareQRCode()

        whenever(resetContactLinkUseCase()).thenAnswer { throw Exception() }
        whenever(myQRCodeTextErrorMapper(any())).thenReturn("error")
        underTest.resetQRCode()
        underTest.uiState.test {
            val result = awaitItem()
            assertThat((result.myQRCodeState as MyCodeUIState.QRCodeAvailable).contactLink)
                .isEqualTo(initialContactLink)
        }
    }

    @Test
    fun `test that QR Code can be deleted successfully`() = runTest {
        prepareQRCode()
        underTest.deleteQRCode()
        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.myQRCodeState).isInstanceOf(MyCodeUIState.QRCodeDeleted::class.java)
        }
    }

    @Test
    fun `test that error message is shown when delete QR code fails`() = runTest {
        prepareQRCode()

        whenever(deleteQRCodeUseCase(any())).thenAnswer { throw Exception() }
        whenever(myQRCodeTextErrorMapper(any())).thenReturn("error")

        underTest.deleteQRCode()
        underTest.uiState.test {
            val result = awaitItem()
            assertThat((result.myQRCodeState as MyCodeUIState.QRCodeAvailable).contactLink)
                .isEqualTo(initialContactLink)
        }
    }

    @Test
    fun `test that inviteContactResult is set correctly when send invite is success`() =
        runTest {
            whenever(inviteContactWithHandleUseCase(any(), any(), anyOrNull()))
                .thenReturn(InviteContactRequest.Sent)
            underTest.uiState.test {
                awaitItem()
                underTest.sendInvite(123L, "abc@gmail.com")
                val newValue = awaitItem()
                assertThat(newValue.inviteContactResult).isInstanceOf(triggered(InviteContactRequest.Sent).javaClass)
            }
        }

    @Test
    fun `test that inviteContactResult is set to InvalidStatus when send invite throws exception`() =
        runTest {
            whenever(inviteContactWithHandleUseCase(any(), any(), anyOrNull()))
                .thenAnswer { throw RuntimeException() }
            underTest.uiState.test {
                awaitItem()
                underTest.sendInvite(123L, "abc@gmail.com")
                val newValue = awaitItem()
                assertThat(newValue.inviteContactResult).isInstanceOf(triggered(InviteContactRequest.InvalidStatus).javaClass)
            }
        }

    @Test
    fun `test that scannedContactLinkResult is set correctly when queryContactLink is invoked`() =
        runTest {
            val handle = "1234"
            val name = "abc"
            val avatarFile = mock<File> {
                on { exists() }.thenReturn(true)
                on { length() }.thenReturn(100)
            }
            val avatarColor = 4040
            val scanResult = ScannedContactLinkResult(
                name,
                "abc@gmail.com",
                12345,
                false,
                QRCodeQueryResults.CONTACT_QUERY_OK,
                avatarFile,
                avatarColor
            )
            val avatar = PhotoAvatarContent(path = "photo_path", size = 1L, showBorder = true)
            whenever(avatarContentMapper(name, avatarFile, false, 36.sp, avatarColor))
                .thenReturn(avatar)

            whenever(queryScannedContactLinkUseCase(handle)).thenReturn(scanResult)
            underTest.queryContactLink(mock(), handle)
            underTest.uiState.test {
                val result = awaitItem()
                assertThat(result.scannedContactLinkResult).isInstanceOf(triggered(scanResult).javaClass)
                assertThat(result.scannedContactAvatarContent).isEqualTo(avatar)
            }
        }

    @Test
    fun `test that scannedContactAvatarContent is set to null when resetScannedContactAvatarContent is invoked`() =
        runTest {
            val handle = "1234"
            val name = "abc"
            val avatarFile = mock<File> {
                on { exists() }.thenReturn(true)
                on { length() }.thenReturn(100)
            }
            val avatarColor = 4040
            val scanResult = ScannedContactLinkResult(
                name,
                "abc@gmail.com",
                12345,
                false,
                QRCodeQueryResults.CONTACT_QUERY_OK,
                avatarFile,
                avatarColor
            )
            whenever(
                avatarContentMapper(name, avatarFile, false, 36.sp, avatarColor)
            ).thenReturn(PhotoAvatarContent(path = "photo_path", size = 1L, showBorder = true))

            whenever(queryScannedContactLinkUseCase(handle)).thenReturn(scanResult)
            underTest.queryContactLink(mock(), handle)
            underTest.uiState.test {
                underTest.resetScannedContactAvatar()
                val result = expectMostRecentItem()
                assertThat(result.scannedContactAvatarContent).isNull()
            }
        }

    @Test
    fun `test that scannedContactEmail is set to null when resetScannedContactEmail is invoked`() =
        runTest {
            whenever(inviteContactWithHandleUseCase(any(), any(), anyOrNull()))
                .thenReturn(InviteContactRequest.Sent)
            underTest.sendInvite(123L, "abc@gmail.com")
            underTest.uiState.test {
                underTest.resetScannedContactEmail()
                val result = expectMostRecentItem()
                assertThat(result.scannedContactEmail).isNull()
            }
        }

    @Test
    fun `test that scanCancel is set to triggered when BarcodeScanResult Cancelled is returned from scanCode`() =
        runTest {
            whenever(scannerHandler.scanBarcode()).thenReturn(BarcodeScanResult.Cancelled)
            underTest.scanCode(mock())
            underTest.uiState.test {
                val result = awaitItem()
                assertThat(result.scanCancel).isEqualTo(triggered)
            }
        }

    @Test
    fun `test that scanned contact is queried with parsed handle when scanCode returns a valid contact link`() =
        runTest {
            val contactLink = "https://mega.nz/C!wf8jTYRB"
            val handle = "wf8jTYRB"
            val name = "abc"
            val avatarColor = 4040
            val scanResult = ScannedContactLinkResult(
                name,
                "abc@gmail.com",
                12345,
                false,
                QRCodeQueryResults.CONTACT_QUERY_OK,
                null,
                avatarColor
            )
            whenever(scannerHandler.scanBarcode())
                .thenReturn(BarcodeScanResult.Success(contactLink))
            whenever(parseScannedContactLinkHandleUseCase(contactLink)).thenReturn(handle)
            whenever(queryScannedContactLinkUseCase(handle)).thenReturn(scanResult)
            whenever(avatarContentMapper(name, null, false, 36.sp, avatarColor))
                .thenReturn(PhotoAvatarContent(path = "photo_path", size = 1L, showBorder = true))

            underTest.scanCode(mock())

            underTest.uiState.test {
                val result = awaitItem()
                assertThat(result.scannedContactLinkResult).isInstanceOf(triggered(scanResult).javaClass)
            }
        }

    @Test
    fun `test that invalid code message is shown when scanCode returns a value that is not a contact link`() =
        runTest {
            val scannedCode = "https://mega.io/C!wf8jTYRB"
            whenever(scannerHandler.scanBarcode())
                .thenReturn(BarcodeScanResult.Success(scannedCode))
            whenever(parseScannedContactLinkHandleUseCase(scannedCode)).thenReturn(null)

            underTest.scanCode(mock())

            underTest.uiState.test {
                val result = awaitItem()
                assertThat(((result.resultMessage as? StateEventWithContentTriggered)?.content)?.first)
                    .isEqualTo(R.string.invalid_code)
            }
            verifyNoInteractions(queryScannedContactLinkUseCase)
        }

    @Test
    fun `test that scanCancel is set to consumed when resetScanCancel is invoked`() = runTest {
        underTest.uiState.test {
            underTest.resetScanCancel()
            val result = expectMostRecentItem()
            assertThat(result.scanCancel).isEqualTo(consumed)
        }
    }

    private suspend fun prepareQRCode() {
        val localAvatarFile = mock<File> {
            on { exists() }.thenReturn(true)
            on { length() }.thenReturn(100)
        }

        whenever(createContactLinkUseCase(any())).thenReturn(initialContactLink)
        whenever(getMyAvatarFileUseCase(any())).thenReturn(localAvatarFile)
        whenever(getUserFullNameUseCase(any())).thenReturn("FullName")
        whenever(getMyAvatarColorUseCase()).thenReturn(0xFFFFF)

        whenever(
            avatarContentMapper.invoke(
                fullName = "FullName",
                localFile = localAvatarFile,
                showBorder = true,
                textSize = 38.sp,
                backgroundColor = 0xFFFFF
            )
        ).thenReturn(PhotoAvatarContent(path = "photo_path", size = 1L, showBorder = true))
        underTest.createQRCode(true)
    }

    @Test
    fun `test that state is updated correctly if a file upload needs to start`() = runTest {
        val file = mock<File> {
            on { absolutePath }.thenReturn("/test/path/qr_code.png")
            on { name }.thenReturn("qr_code.png")
        }
        val message = "Uploading qr_code.png"
        val parentHandle = 123L
        val expected = triggered(
            TransferTriggerEvent.StartUpload.Files(
                mapOf(file.absolutePath to null),
                NodeId(parentHandle),
                specificStartMessage = message,
                pitagTrigger = PitagTrigger.NotApplicable,
            )
        )
        whenever(context.getString(any(), anyVararg())) doReturn message

        underTest.uiState.map { it.uploadEvent }.test {
            awaitItem()
            underTest.uploadFile(file, parentHandle)
            assertThat(awaitItem()).isEqualTo(expected)
        }
    }

    @Test
    fun `test that saveToFileSystem shows error when QR file is null`() = runTest {
        whenever(getQRCodeFileUseCase()).thenReturn(null)
        val expected = R.string.error_download_qr

        underTest.uiState.map { it.resultMessage }.test {
            awaitItem()
            underTest.saveToFileSystem(UriPath("/test/destination"))
            val result = awaitItem()
            assertThat(((result as? StateEventWithContentTriggered)?.content)?.first)
                .isEqualTo(expected)
        }
    }

    @Test
    fun `test that saveToFileSystem shows error when QR file throws exception`() = runTest {
        whenever(getQRCodeFileUseCase()).thenThrow(RuntimeException("failed"))
        val expected = R.string.error_download_qr

        underTest.uiState.map { it.resultMessage }.test {
            awaitItem()
            underTest.saveToFileSystem(UriPath("/test/destination"))
            val result = awaitItem()
            assertThat(((result as? StateEventWithContentTriggered)?.content)?.first)
                .isEqualTo(expected)
        }
    }

    @Test
    fun `test that saveToFileSystem shows error when insufficient space`() = runTest {
        val size = 1000L
        val qrFile = mock<File> {
            on { length() }.thenReturn(size)
        }
        val destinationUri = UriPath("/test/destination")
        whenever(getQRCodeFileUseCase()).thenReturn(qrFile)
        whenever(doesUriPathHaveSufficientSpaceUseCase(destinationUri, size)).thenReturn(false)
        val expected = R.string.error_not_enough_free_space

        underTest.uiState.map { it.resultMessage }.test {
            awaitItem()
            underTest.saveToFileSystem(destinationUri)
            val result = awaitItem()
            assertThat(((result as? StateEventWithContentTriggered)?.content)?.first)
                .isEqualTo(expected)
        }
    }


    @Test
    fun `test that saveToFileSystem saves file successfully`() = runTest {
        val size = 1000L
        val qrFile = mock<File> {
            on { length() }.thenReturn(size)
            on { name }.thenReturn("qr_code.png")
        }
        val destinationUri =
            UriPath("content://com.android.externalstorage.documents/tree/primary%3ADownload")
        val displayPath = "/storage/emulated/0/Download"
        whenever(getQRCodeFileUseCase()).thenReturn(qrFile)
        whenever(doesUriPathHaveSufficientSpaceUseCase(destinationUri, size)).thenReturn(true)
        whenever(getPathByDocumentContentUriUseCase(destinationUri.value)).thenReturn(
            displayPath
        )
        whenever(areNotificationsEnabledUseCase()).thenReturn(true)

        underTest.uiState.map { it.resultMessage }.test {
            awaitItem()
            underTest.saveToFileSystem(destinationUri)
            val result = awaitItem()
            assertThat(((result as? StateEventWithContentTriggered)?.content)?.first).isEqualTo(
                R.string.success_download_qr
            )
            assertThat(((result as? StateEventWithContentTriggered)?.content)?.second?.singleOrNull())
                .isEqualTo(displayPath)
        }
    }

    @Test
    fun `test that saveToFileSystem handles IOException correctly`() = runTest {
        val qrFile = mock<File> {
            on { length() }.thenReturn(1000L)
        }
        val destinationUri = UriPath("/test/destination")
        whenever(getQRCodeFileUseCase()).thenReturn(qrFile)
        whenever(doesUriPathHaveSufficientSpaceUseCase(destinationUri, 1000L)).thenReturn(true)
        whenever(getPathByDocumentContentUriUseCase(destinationUri.value)).thenReturn("/test/path")
        whenever(saveFileToDestinationUseCase(any(), any())).thenAnswer {
            throw java.io.IOException(
                "IO Error"
            )
        }
        val expected = R.string.general_error

        underTest.uiState.map { it.resultMessage }.test {
            awaitItem()
            underTest.saveToFileSystem(destinationUri)
            val result = awaitItem()
            assertThat(((result as? StateEventWithContentTriggered)?.content)?.first)
                .isEqualTo(expected)
        }
    }
}