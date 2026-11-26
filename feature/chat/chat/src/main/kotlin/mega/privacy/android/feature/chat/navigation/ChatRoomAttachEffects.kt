package mega.privacy.android.feature.chat.navigation

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.privacy.android.core.sharedcomponents.handler.rememberAppSettingsHandler
import mega.privacy.android.domain.entity.chat.messages.meta.LocationMessage
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.chat.room.attachment.ChatRoomAttachmentViewModel
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.view.ChatRoomAttachOption
import mega.privacy.android.feature.chat.room.view.ChatRoomAttachTexts
import mega.privacy.android.feature.chat.room.view.LOCATION_BUTTON_MIN_SDK
import mega.privacy.android.navigation.camera.CameraArg
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.AddContactsNavKey
import mega.privacy.android.navigation.destination.ShareFilesToChatNavKey
import mega.privacy.android.navigation.megaActivityResultContract
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Runs the actions that the chat room attach sheets return, and sends what the pickers return
 * through [viewModel].
 *
 * The pickers are launched here and not in the sheets, because a sheet closes when it returns its
 * result and the picker result must still reach the chat room.
 *
 * @param navigationHandler Opens the attach sheets and the pickers, and returns their results.
 * @param transferHandler Uploads the device files, so that the upload continues after the chat
 * room closes.
 * @param chatId Id of the chat room.
 * @param chatTitle Title of the chat room, which the in-app camera shows.
 * @param hasAnyContact Whether the user has contacts to send.
 * @param texts Texts that the caller supplies.
 * @param viewModel Sends the attachments to the chat room.
 * @param pickLocation Opens the location picker to send a new location message.
 * @param onSendLocation Sends the location that the location picker returns, or changes the
 * location of the location message that the user edits.
 */
@Composable
internal fun ChatRoomAttachEffects(
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
    chatId: Long,
    chatTitle: String,
    hasAnyContact: Boolean,
    texts: ChatRoomAttachTexts,
    viewModel: ChatRoomAttachmentViewModel,
    pickLocation: () -> Unit,
    onSendLocation: (ChatRoomAttachResult.SendLocation) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackBarHostState.current
    val coroutineScope = rememberCoroutineScope()
    val cameraArg by rememberUpdatedState(
        CameraArg(title = texts.cameraTitle(chatTitle), buttonText = texts.send)
    )
    val currentHasAnyContact by rememberUpdatedState(hasAnyContact)
    val noContacts by rememberUpdatedState(texts.noContacts)
    val currentPickLocation by rememberUpdatedState(pickLocation)
    val currentOnSendLocation by rememberUpdatedState(onSendLocation)

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris -> viewModel.onGalleryFilesPicked(uris.map { UriPath(it.toString()) }) }
    // The system file picker grants a persistable read permission, which the upload needs
    // because it continues after the chat room closes.
    val deviceFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> viewModel.onGalleryFilesPicked(uris.map { UriPath(it.toString()) }) }
    val context = LocalContext.current
    val cameraContract = remember(context) { InAppCameraContract(context.applicationContext) }
    val cameraLauncher = rememberLauncherForActivityResult(cameraContract) { uri ->
        uri?.let {
            viewModel.onAttachFiles(listOf(UriPath(it.toString())), PitagTrigger.CameraCapture)
        }
    }
    val cameraSettingsHandler = rememberAppSettingsHandler(
        message = stringResource(sharedR.string.camera_denied_info_message),
        actionLabel = texts.allow,
        Manifest.permission.CAMERA,
        onPermissionsGranted = { cameraLauncher.launch(cameraArg) },
    )
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.CAMERA] == true) {
            cameraLauncher.launch(cameraArg)
        } else {
            cameraSettingsHandler.onPermissionDenied()
        }
    }

    LaunchedEffect(navigationHandler, chatId) {
        navigationHandler.monitorResult<ChatRoomAttachResult>(ChatRoomAttachResult.KEY)
            .filter { it?.chatId == chatId }
            .collect {
                val result = navigationHandler
                    .takeResult<ChatRoomAttachResult>(ChatRoomAttachResult.KEY)
                    ?.takeIf { it.chatId == chatId }
                when (result) {
                    is ChatRoomAttachResult.GalleryItem -> viewModel.onAttachFiles(
                        listOf(UriPath(result.uri)),
                        PitagTrigger.Picker,
                    )

                    is ChatRoomAttachResult.TakePicture -> cameraPermissionLauncher.launch(
                        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                    )

                    is ChatRoomAttachResult.CloudDriveFiles ->
                        navigationHandler.navigate(ShareFilesToChatNavKey(chatId = chatId))

                    is ChatRoomAttachResult.DeviceFiles ->
                        deviceFilesLauncher.launch(arrayOf("*/*"))

                    is ChatRoomAttachResult.SendGiphy -> viewModel.onSendGiphy(result.giphy)

                    is ChatRoomAttachResult.SendLocation -> currentOnSendLocation(result)

                    is ChatRoomAttachResult.Option -> when (result.option) {
                        ChatRoomAttachOption.Gallery ->
                            galleryLauncher.launch(PickVisualMediaRequest())

                        ChatRoomAttachOption.File ->
                            navigationHandler.navigate(ChatRoomAttachFileSheetNavKey(chatId))

                        ChatRoomAttachOption.Contact -> if (currentHasAnyContact) {
                            navigationHandler.navigate(
                                AddContactsNavKey(preselectedHandles = emptyList())
                            )
                        } else {
                            coroutineScope.launch {
                                snackbarHostState?.showAutoDurationSnackbar(noContacts)
                            }
                        }

                        ChatRoomAttachOption.Gif ->
                            navigationHandler.navigate(ChatRoomGiphyPickerNavKey(chatId))

                        ChatRoomAttachOption.Location -> currentPickLocation()

                        // The document scanner has no destination in the single-activity app
                        // yet.
                        ChatRoomAttachOption.Scan -> Unit
                    }

                    null -> Unit
                }
            }
    }

    LaunchedEffect(navigationHandler) {
        navigationHandler.monitorResult<List<NodeId>>(ShareFilesToChatNavKey.RESULT)
            .filterNotNull()
            .collect {
                navigationHandler.takeResult<List<NodeId>>(ShareFilesToChatNavKey.RESULT)
                    ?.let(viewModel::onAttachNodes)
            }
    }

    LaunchedEffect(navigationHandler) {
        navigationHandler.monitorResult<List<String>>(AddContactsNavKey.KEY)
            .filterNotNull()
            .collect {
                navigationHandler.takeResult<List<String>>(AddContactsNavKey.KEY)
                    ?.let(viewModel::onAttachContacts)
            }
    }

    EventEffect(
        event = uiState.transferEvent,
        onConsumed = viewModel::onTransferEventConsumed,
        action = transferHandler::setTransferEvent,
    )

    EventEffect(
        event = uiState.attachNodesFailedEvent,
        onConsumed = viewModel::onAttachNodesFailedEventConsumed,
    ) {
        snackbarHostState?.showAutoDurationSnackbar(texts.filesNotSent)
    }
}

/**
 * Remembers the action that opens the location picker of a chat room.
 *
 * The picker needs the precise location of the device. When the app cannot read it, the action
 * asks for it with the permission dialog if [isPreciseLocationRequestable] is true. From API 37,
 * only a tap on the system location button of the attach sheet can grant the precise location.
 * The picker that changes a location message has no such button, so it opens without the device
 * location, because the user can still select a place on the map. The picker of a new location
 * message shows [permissionDeniedMessage], because the user denied the location button.
 *
 * @param navigationHandler Opens the location picker.
 * @param permissionDeniedMessage Message that shows when the app cannot read the precise location.
 * @return The action. It receives the location picker to open.
 */
@Composable
internal fun rememberChatLocationPicker(
    navigationHandler: NavigationHandler,
    permissionDeniedMessage: String,
    isPreciseLocationRequestable: Boolean = Build.VERSION.SDK_INT < LOCATION_BUTTON_MIN_SDK,
): (ChatRoomLocationPickerNavKey) -> Unit {
    val context = LocalContext.current
    val snackbarHostState = LocalSnackBarHostState.current
    val coroutineScope = rememberCoroutineScope()
    val currentPermissionDeniedMessage by rememberUpdatedState(permissionDeniedMessage)
    // The permission dialog can outlive the activity, so the picker to open must be saved.
    var pendingPicker by rememberSaveable(stateSaver = LocationPickerSaver) {
        mutableStateOf<ChatRoomLocationPickerNavKey?>(null)
    }
    val openPicker = { picker: ChatRoomLocationPickerNavKey -> navigationHandler.navigate(picker) }
    val showPermissionDenied = {
        coroutineScope.launch {
            snackbarHostState?.showAutoDurationSnackbar(currentPermissionDeniedMessage)
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val picker = pendingPicker
        if (results[Manifest.permission.ACCESS_FINE_LOCATION] == true && picker != null) {
            openPicker(picker)
        } else {
            showPermissionDenied()
        }
        pendingPicker = null
    }
    return { picker ->
        when {
            isFineLocationGranted(context) -> openPicker(picker)
            isPreciseLocationRequestable -> {
                pendingPicker = picker
                // The system shows the precise location option only when the request also
                // contains the approximate location.
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    )
                )
            }

            picker.editingMessageId != null -> openPicker(picker)
            else -> showPermissionDenied()
        }
    }
}

/**
 * The location picker that changes the location of a location message. The map opens at the
 * location of the message when the message is loaded.
 *
 * @param chatId Id of the chat room.
 * @param messageId Id of the location message.
 * @param messages The messages that are loaded.
 */
internal fun editLocationPicker(
    chatId: Long,
    messageId: Long,
    messages: List<ChatMessageItem>,
): ChatRoomLocationPickerNavKey {
    val location = messages
        .firstOrNull { it.id == messageId }
        ?.let { it.message as? LocationMessage }
        ?.chatGeolocationInfo
    return ChatRoomLocationPickerNavKey(
        chatId = chatId,
        editingMessageId = messageId,
        initialLatitude = location?.latitude?.toDouble(),
        initialLongitude = location?.longitude?.toDouble(),
    )
}

private val LocationPickerSaver = Saver<ChatRoomLocationPickerNavKey?, String>(
    save = { picker -> picker?.let { Json.encodeToString(it) } },
    restore = { json -> Json.decodeFromString<ChatRoomLocationPickerNavKey>(json) },
)

private fun isFineLocationGranted(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

/**
 * The in-app camera of the app. The app supplies the camera through a Hilt entry point, so the
 * contract is read only when the camera opens.
 */
private class InAppCameraContract(
    private val applicationContext: Context,
) : ActivityResultContract<CameraArg, Uri?>() {

    private val delegate by lazy {
        applicationContext.megaActivityResultContract.inAppCameraResultContract
    }

    override fun createIntent(context: Context, input: CameraArg): Intent =
        delegate.createIntent(context, input)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        delegate.parseResult(resultCode, intent)
}
