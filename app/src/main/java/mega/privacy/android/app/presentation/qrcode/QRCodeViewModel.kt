package mega.privacy.android.app.presentation.qrcode

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.app.R
import mega.privacy.android.shared.account.presentation.mapper.AvatarContentMapper
import mega.privacy.android.app.presentation.extensions.getState
import mega.privacy.android.app.presentation.qrcode.mapper.MyQRCodeTextErrorMapper
import mega.privacy.android.app.presentation.qrcode.model.QRCodeUIState
import mega.privacy.android.app.presentation.qrcode.mycode.model.MyCodeUIState
import mega.privacy.android.app.utils.AlertsAndWarnings
import com.google.mlkit.common.MlKitException
import mega.privacy.android.core.sharedcomponents.scanner.BarcodeScanResult
import mega.privacy.android.core.sharedcomponents.scanner.BarcodeScanner
import mega.privacy.android.core.sharedcomponents.scanner.BarcodeScannerModuleIsNotInstalled
import mega.privacy.android.data.mapper.transfer.TransfersActionGroupFinishNotificationBuilder
import mega.privacy.android.data.worker.AreNotificationsEnabledUseCase
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.contacts.InviteContactRequest
import mega.privacy.android.domain.entity.document.DocumentEntity
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.transfer.ActiveTransferTotals
import mega.privacy.android.domain.entity.transfer.TransferType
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
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import java.io.File
import java.io.IOException
import javax.inject.Inject

/**
 * ViewModel for QRCodeActivity
 */
@HiltViewModel
class QRCodeViewModel @Inject constructor(
    private val copyToClipBoard: CopyToClipBoard,
    private val createContactLinkUseCase: CreateContactLinkUseCase,
    private val getQRCodeFileUseCase: GetQRCodeFileUseCase,
    private val deleteQRCodeUseCase: DeleteQRCodeUseCase,
    private val resetContactLinkUseCase: ResetContactLinkUseCase,
    private val getMyAvatarColorUseCase: GetMyAvatarColorUseCase,
    private val getUserFullNameUseCase: GetUserFullNameUseCase,
    private val getMyAvatarFileUseCase: GetMyAvatarFileUseCase,
    private val queryScannedContactLinkUseCase: QueryScannedContactLinkUseCase,
    private val parseScannedContactLinkHandleUseCase: ParseScannedContactLinkHandleUseCase,
    private val inviteContactWithHandleUseCase: InviteContactWithHandleUseCase,
    private val avatarContentMapper: AvatarContentMapper,
    private val myQRCodeTextErrorMapper: MyQRCodeTextErrorMapper,
    private val scannerHandler: BarcodeScanner,
    private val doesUriPathHaveSufficientSpaceUseCase: DoesUriPathHaveSufficientSpaceUseCase,
    private val getRootNodeUseCase: GetRootNodeUseCase,
    private val monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase,
    private val checkFileNameCollisionsUseCase: CheckFileNameCollisionsUseCase,
    @ApplicationContext private val context: Context,
    private val areNotificationsEnabledUseCase: AreNotificationsEnabledUseCase,
    private val notificationManager: NotificationManagerCompat,
    private val transfersActionGroupFinishNotificationBuilder: TransfersActionGroupFinishNotificationBuilder,
    private val saveFileToDestinationUseCase: SaveFileToDestinationUseCase,
    private val getPathByDocumentContentUriUseCase: GetPathByDocumentContentUriUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QRCodeUIState())

    /**
     * UI state
     */
    val uiState = _uiState.asStateFlow()

    /**
     * Create QR code.
     */
    fun createQRCode(showLoader: Boolean) {
        Timber.d("create QR code")
        viewModelScope.launch {
            runCatching {
                _uiState.update { it.copy(myQRCodeState = MyCodeUIState.CreatingQRCode(showLoader)) }
                createContactLinkUseCase(renew = false)
            }.fold(
                onSuccess = { contactLink ->
                    val fullName = getUserFullNameUseCase(forceRefresh = true)
                    val avatarBgColor = getMyAvatarColorUseCase()
                    val localFile = runCatching { getMyAvatarFileUseCase(true) }.getOrNull()

                    val avatarContent =
                        avatarContentMapper(
                            fullName = fullName,
                            localFile = localFile,
                            showBorder = true,
                            textSize = 38.sp,
                            backgroundColor = avatarBgColor,
                        )
                    _uiState.update {
                        it.copy(
                            myQRCodeState = MyCodeUIState.QRCodeAvailable(
                                contactLink = contactLink,
                                avatarBgColor = avatarBgColor,
                                avatarContent = avatarContent,
                                qrCodeFilePath = getQRCodeFileUseCase()?.absolutePath,
                            )
                        )
                    }
                },
                onFailure = { error ->
                    Timber.e(error)
                    _uiState.update { it.copy(myQRCodeState = MyCodeUIState.Idle) }
                }
            )
        }
    }

    /**
     * Reset QR code
     */
    fun resetQRCode() {
        Timber.d("reset QR code")
        viewModelScope.launch {
            val qrCodeBackup = qrCodeBackup()
            runCatching {
                _uiState.update { it.copy(myQRCodeState = MyCodeUIState.CreatingQRCode()) }
                resetContactLinkUseCase()
            }.fold(
                onSuccess = { contactLink ->
                    _uiState.update { it.copy(myQRCodeState = MyCodeUIState.QRCodeResetDone) }
                    val fullName = getUserFullNameUseCase(forceRefresh = true)
                    val avatarBgColor = getMyAvatarColorUseCase()
                    val avatarContent = avatarContentMapper(
                        fullName = fullName,
                        localFile = runCatching { getMyAvatarFileUseCase(true) }.getOrNull(),
                        showBorder = true,
                        textSize = 38.sp,
                        backgroundColor = getMyAvatarColorUseCase(),
                    )
                    _uiState.update {
                        it.copy(
                            myQRCodeState = MyCodeUIState.QRCodeAvailable(
                                contactLink = contactLink,
                                avatarBgColor = avatarBgColor,
                                avatarContent = avatarContent,
                                qrCodeFilePath = getQRCodeFileUseCase()?.absolutePath,
                            )
                        )
                    }
                },
                onFailure = { error ->
                    Timber.e(error)
                    _uiState.update {
                        it.copy(myQRCodeState = MyCodeUIState.Error(myQRCodeTextErrorMapper(error)))
                    }
                    qrCodeBackup?.let { _uiState.update { it.copy(myQRCodeState = qrCodeBackup) } }
                }
            )
        }
    }

    private fun qrCodeBackup(): MyCodeUIState.QRCodeAvailable? =
        (uiState.value.myQRCodeState as? MyCodeUIState.QRCodeAvailable)?.copy()

    /**
     * Copy contact link to system clip board
     *
     * @param showConfirmation true to show a message after the link is copied
     */
    fun copyContactLink(showConfirmation: Boolean) {
        Timber.d("copyLink")
        (uiState.value.myQRCodeState as? MyCodeUIState.QRCodeAvailable)?.let {
            copyToClipBoard(label = "contact link", it.contactLink)
            if (showConfirmation) {
                setResultMessage(sharedR.string.general_link_copied_clipboard)
            }
        }
    }

    /**
     * Delete QR code
     */
    fun deleteQRCode() {
        Timber.d("deleteQRCode")
        val qrCodeBackup = qrCodeBackup()
        viewModelScope.launch {
            runCatching {
                (uiState.value.myQRCodeState as? MyCodeUIState.QRCodeAvailable)?.let {
                    deleteQRCodeUseCase(contactLink = it.contactLink)
                }
            }.fold(
                onSuccess = {
                    _uiState.update { it.copy(myQRCodeState = MyCodeUIState.QRCodeDeleted) }
                },
                onFailure = { error ->
                    Timber.e(error)
                    _uiState.update {
                        it.copy(myQRCodeState = MyCodeUIState.Error(myQRCodeTextErrorMapper(error)))
                    }
                    qrCodeBackup?.let { _uiState.update { it.copy(myQRCodeState = qrCodeBackup) } }
                }
            )
        }
    }

    /**
     * Send invitation to new contact
     */
    fun sendInvite(contactHandle: Long, contactEmail: String) {
        viewModelScope.launch {
            runCatching { inviteContactWithHandleUseCase(contactEmail, contactHandle, null) }
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(
                            inviteContactResult = triggered(result),
                            scannedContactEmail = contactEmail
                        )
                    }
                }.onFailure { throwable ->
                    Timber.e(throwable)
                    _uiState.update { it.copy(inviteContactResult = triggered(InviteContactRequest.InvalidStatus)) }
                }
        }
    }

    /**
     * Query details of scanned contact and update the ui state
     *
     * @param scannedHandle Base 64 handle of the scanned qr code
     */
    fun queryContactLink(context: Context, scannedHandle: String) {
        viewModelScope.launch {
            runCatching { queryScannedContactLinkUseCase(scannedHandle) }
                .onSuccess { result ->
                    val scannedContactAvatar = avatarContentMapper(
                        fullName = result.contactName,
                        localFile = result.avatarFile,
                        backgroundColor = result.avatarColor
                            ?: context.getColor(R.color.red_600_red_300),
                        showBorder = false,
                        textSize = 36.sp
                    )
                    _uiState.update {
                        it.copy(
                            scannedContactLinkResult = triggered(result),
                            scannedContactAvatarContent = scannedContactAvatar,
                        )
                    }
                }
                .onFailure { Timber.e(it) }
        }
    }

    /**
     * Start scanning of qr code
     */
    fun scanCode(context: Context) {
        viewModelScope.launch {
            runCatching { scannerHandler.scanBarcode() }
                .onSuccess { scanResult ->
                    when (scanResult) {
                        is BarcodeScanResult.Success -> {
                            scanResult.rawValue?.let { contactLink ->
                                parseScannedContactLinkHandleUseCase(contactLink)
                                    ?.let { handle -> queryContactLink(context, handle) }
                                    ?: setResultMessage(R.string.invalid_code)
                            }
                        }

                        BarcodeScanResult.Cancelled -> {
                            _uiState.update { it.copy(scanCancel = triggered) }
                        }
                    }
                }
                .onFailure { error ->
                    Timber.e(error)
                    when {
                        // The module has not been installed, but it is currently installing.
                        // Let the user click the scan QR button again.
                        error is BarcodeScannerModuleIsNotInstalled -> Unit
                        // On some devices (e.g. Pixel running Android 14+), pressing back in the
                        // GMS barcode scanner fires onFailure with MlKitException.INTERNAL instead
                        // of onCanceled. This is a known GMS library bug with no official fix.
                        // Treat it as a silent cancellation to avoid showing a misleading error.
                        // See: https://issuetracker.google.com/issues/261579118
                        error is MlKitException && error.errorCode == MlKitException.INTERNAL -> Unit
                        else -> setResultMessage(sharedR.string.general_text_error)
                    }
                }
        }
    }

    /**
     * Save qr code file to cloud drive
     */
    fun saveToCloudDrive() {
        viewModelScope.launch {
            val parentHandle = getRootNodeUseCase()?.id?.longValue ?: return@launch
            val qrFile = getQRCodeFileUseCase()
            if (qrFile == null) {
                setResultMessage(R.string.error_upload_qr)
                return@launch
            }

            val storageState = monitorStorageStateEventUseCase.getState()
            if (storageState === StorageState.PayWall) {
                AlertsAndWarnings.showOverDiskQuotaPaywallWarning(context)
                return@launch
            }

            runCatching {
                checkFileNameCollisionsUseCase(
                    files = listOf(qrFile.let {
                        DocumentEntity(
                            name = it.name,
                            size = it.length(),
                            lastModified = it.lastModified(),
                            uri = UriPath(it.toUri().toString()),
                        )
                    }),
                    parentNodeId = NodeId(parentHandle),
                    pitagTrigger = PitagTrigger.NotApplicable,
                )
            }.onSuccess { fileCollisions ->
                fileCollisions.firstOrNull()?.let { collision ->
                    _uiState.update { it.copy(showCollision = triggered(collision)) }
                } ?: _uiState.update {
                    it.copy(uploadFile = triggered(Pair(qrFile, parentHandle)))
                }
            }.onFailure {
                Timber.e(it, "Cannot check name collisions")
                setResultMessage(R.string.error_upload_qr)
            }
        }
    }

    /**
     * Save file to selected path on the device
     */
    fun saveToFileSystem(parentPath: UriPath) {
        viewModelScope.launch {
            val qrFile = runCatching { getQRCodeFileUseCase() }
                .onFailure { Timber.e(it) }
                .getOrNull()

            if (qrFile == null) {
                setResultMessage(R.string.error_download_qr)
                return@launch
            }

            if (
                runCatching { doesUriPathHaveSufficientSpaceUseCase(parentPath, qrFile.length()) }
                    .onFailure { Timber.e(it) }
                    .getOrDefault(true)
                    .not()
            ) {
                setResultMessage(R.string.error_not_enough_free_space)
                return@launch
            }

            try {
                val displayPath = runCatching {
                    getPathByDocumentContentUriUseCase(parentPath.value)
                }.getOrNull() ?: parentPath.value
                saveFileToDestinationUseCase(qrFile, parentPath)
                setResultMessage(R.string.success_download_qr, arrayOf(displayPath))
                showQrCodeSavedSuccessfullyNotification(
                    destination = displayPath,
                    fileName = qrFile.name,
                    bytes = qrFile.length()
                )
            } catch (e: IOException) {
                Timber.e(e)
                setResultMessage(R.string.general_error)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun showQrCodeSavedSuccessfullyNotification(
        destination: String,
        fileName: String,
        bytes: Long,
    ) {
        viewModelScope.launch {
            if (areNotificationsEnabledUseCase()) {
                notificationManager.notify(
                    QR_CODE_SAVED_SUCCESSFULLY_NOTIFICATION_ID,
                    transfersActionGroupFinishNotificationBuilder(
                        createSimulatedGroup(destination, fileName, bytes),
                        TransferType.DOWNLOAD
                    ),
                )
            }
        }
    }

    /**
     * Creates a simulated transfer group for QR file, is not a real transfer because is generated locally, but from user perspective should be the same
     */
    private fun createSimulatedGroup(
        destination: String,
        fileName: String,
        bytes: Long,
    ) = ActiveTransferTotals.ActionGroup(
        groupId = -1,
        totalFiles = 1,
        finishedFiles = 1,
        completedFiles = 1,
        alreadyTransferred = 0,
        destination = destination,
        selectedNames = listOf(fileName),
        singleTransferTag = null,
        startTime = 0,
        pausedFiles = 0,
        totalBytes = bytes,
        transferredBytes = bytes,
        pendingTransferNodeId = null,
    )

    /**
     * Set finish activity on scan complete
     */
    fun setFinishActivityOnScanComplete(finish: Boolean) {
        _uiState.update { it.copy(finishActivityOnScanComplete = finish) }
    }

    /**
     * Show result message of a operation
     *
     * @param messageId String ID of the message
     */
    private fun setResultMessage(messageId: Int, formatArgs: Array<Any> = emptyArray()) =
        _uiState.update { it.copy(resultMessage = triggered(Pair(messageId, formatArgs))) }

    /**
     * Reset and notify resultMessage is consumed
     */
    fun resetResultMessage() = _uiState.update { it.copy(resultMessage = consumed()) }

    /**
     * Reset and notify scannedContactLinkResult is consumed
     */
    fun resetScannedContactLinkResult() =
        _uiState.update { it.copy(scannedContactLinkResult = consumed()) }

    /**
     * Reset and notify inviteContactResult is consumed
     */
    fun resetInviteContactResult() = _uiState.update { it.copy(inviteContactResult = consumed()) }

    /**
     * Reset scannedContactEmail
     */
    fun resetScannedContactEmail() = _uiState.update { it.copy(scannedContactEmail = null) }

    /**
     * Reset scannedContactAvatarContent
     */
    fun resetScannedContactAvatar() =
        _uiState.update { it.copy(scannedContactAvatarContent = null) }

    /**
     * Reset and notify showCollision is consumed
     */
    fun resetShowCollision() = _uiState.update { it.copy(showCollision = consumed()) }

    /**
     * Reset and notify uploadFile is consumed
     */
    fun resetUploadFile() = _uiState.update { it.copy(uploadFile = consumed()) }

    /**
     *Reset and notify scan cancel is consumed
     */
    fun resetScanCancel() = _uiState.update { it.copy(scanCancel = consumed) }

    /**
     * Upload file to cloud drive.
     */
    fun uploadFile(qrFile: File, parentHandle: Long) {
        _uiState.update { state ->
            state.copy(
                uploadEvent = triggered(
                    TransferTriggerEvent.StartUpload.Files(
                        mapOf(qrFile.absolutePath to null),
                        NodeId(parentHandle),
                        specificStartMessage = context.getString(
                            sharedR.string.transfers_start_upload_profile_qr_code_message,
                            qrFile.name,
                        ),
                        pitagTrigger = PitagTrigger.NotApplicable,
                    )
                )
            )
        }
    }

    /**
     * Notify upload event is consumed
     */
    fun onUploadEventConsumed() {
        _uiState.update { it.copy(uploadEvent = consumed()) }
    }

    companion object {
        private const val QR_CODE_SAVED_SUCCESSFULLY_NOTIFICATION_ID = 6
    }
}