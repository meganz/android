package mega.privacy.android.feature.chat.navigation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.entity.chat.Giphy
import mega.privacy.android.feature.chat.components.message.giphy.giphyUrl
import mega.privacy.android.feature.chat.giphy.view.GiphyPickerScreen
import mega.privacy.android.feature.chat.giphy.view.GiphyViewerScreen
import mega.privacy.android.feature.chat.location.ChatLocationPickerViewModel
import mega.privacy.android.feature.chat.location.view.ChatLocationPicker
import mega.privacy.android.feature.chat.room.attachment.ChatGalleryViewModel
import mega.privacy.android.feature.chat.room.view.ChatGalleryAccess
import mega.privacy.android.feature.chat.room.view.ChatRoomAttachFileSheet
import mega.privacy.android.feature.chat.room.view.ChatRoomAttachOption
import mega.privacy.android.feature.chat.room.view.ChatRoomAttachSheet
import mega.privacy.android.feature.chat.room.view.ChatRoomAttachTexts
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.bottomsheet.bottomSheetMetadata
import mega.privacy.mobile.analytics.event.ChatConversationContactMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationFileMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationGIFMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationGalleryMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationLocationMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationScanMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationTakePictureMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatImageAttachmentItemSelected
import mega.privacy.mobile.analytics.event.ChatImageAttachmentItemSelectedEvent

/**
 * Sheet that the attach button of a chat room opens.
 *
 * @property chatId Id of the chat room.
 */
@Serializable
data class ChatRoomAttachSheetNavKey(val chatId: Long) : NavKey

/**
 * Sheet that lets the user select where the files to send to a chat room come from.
 *
 * @property chatId Id of the chat room.
 */
@Serializable
data class ChatRoomAttachFileSheetNavKey(val chatId: Long) : NavKey

/**
 * GIF picker that sends the selected GIF to a chat room.
 *
 * @property chatId Id of the chat room.
 */
@Serializable
data class ChatRoomGiphyPickerNavKey(val chatId: Long) : NavKey

/**
 * Location picker that sends a location to a chat room, or changes the location of a location
 * message.
 *
 * @property chatId Id of the chat room.
 * @property editingMessageId Id of the location message to change, or null to send a new
 * location message.
 * @property initialLatitude Latitude of the place that the map shows when it opens, in degrees,
 * or null to show the location of the device.
 * @property initialLongitude Longitude of the place that the map shows when it opens, in degrees,
 * or null to show the location of the device.
 */
@Serializable
data class ChatRoomLocationPickerNavKey(
    val chatId: Long,
    val editingMessageId: Long? = null,
    val initialLatitude: Double? = null,
    val initialLongitude: Double? = null,
) : NavKey

/**
 * The attach action that the user selects in a chat room attach sheet. The sheet returns it under
 * [KEY], and the chat room with the same [chatId] runs it.
 */
sealed interface ChatRoomAttachResult {

    /**
     * Id of the chat room that runs the action.
     */
    val chatId: Long

    /**
     * Send an image or a video of the device gallery.
     *
     * @property uri Uri of the image or the video.
     */
    data class GalleryItem(override val chatId: Long, val uri: String) : ChatRoomAttachResult

    /**
     * Open the in-app camera and send the photo or the video that it captures.
     */
    data class TakePicture(override val chatId: Long) : ChatRoomAttachResult

    /**
     * Run an option of the attach sheet.
     *
     * @property option The option that the user selected.
     */
    data class Option(
        override val chatId: Long,
        val option: ChatRoomAttachOption,
    ) : ChatRoomAttachResult

    /**
     * Open the cloud drive picker and send the files that the user picks.
     */
    data class CloudDriveFiles(override val chatId: Long) : ChatRoomAttachResult

    /**
     * Open the system file picker and send the files that the user picks.
     */
    data class DeviceFiles(override val chatId: Long) : ChatRoomAttachResult

    /**
     * Send a GIF.
     *
     * @property giphy The GIF that the user selected and confirmed.
     */
    data class SendGiphy(override val chatId: Long, val giphy: Giphy) : ChatRoomAttachResult

    /**
     * Send a location message, or change the location of a location message.
     *
     * @property latitude Latitude of the location, in degrees.
     * @property longitude Longitude of the location, in degrees.
     * @property snapshot JPEG image of the map at the location.
     * @property editingMessageId Id of the location message to change, or null to send a new
     * location message.
     */
    class SendLocation(
        override val chatId: Long,
        val latitude: Double,
        val longitude: Double,
        val snapshot: ByteArray,
        val editingMessageId: Long?,
    ) : ChatRoomAttachResult {

        override fun equals(other: Any?): Boolean =
            other is SendLocation &&
                    chatId == other.chatId &&
                    latitude == other.latitude &&
                    longitude == other.longitude &&
                    snapshot.contentEquals(other.snapshot) &&
                    editingMessageId == other.editingMessageId

        override fun hashCode(): Int =
            listOf(chatId, latitude, longitude, snapshot.contentHashCode(), editingMessageId)
                .hashCode()
    }

    companion object {
        /**
         * The key that the chat room attach sheets return their result under.
         */
        const val KEY = "ChatRoomAttachResult"
    }
}

/**
 * Registers the attach sheets, the GIF picker and the location picker of the chat room.
 *
 * The sheets only return the action that the user selects. The chat room runs it, because the
 * pickers return their results to the chat room after the sheet has closed.
 *
 * @param navigationHandler Closes the sheets and returns their results.
 * @param texts Texts of the sheets that the caller supplies.
 */
fun EntryProviderScope<NavKey>.chatRoomAttachDestinations(
    navigationHandler: NavigationHandler,
    texts: @Composable () -> ChatRoomAttachTexts,
) {
    entry<ChatRoomAttachSheetNavKey>(
        metadata = bottomSheetMetadata(skipPartiallyExpanded = true)
    ) { key ->
        ChatRoomAttachSheetEntry(
            texts = texts(),
            onResult = { result ->
                navigationHandler.returnResult(ChatRoomAttachResult.KEY, result)
            },
            chatId = key.chatId,
        )
    }

    entry<ChatRoomAttachFileSheetNavKey>(
        metadata = bottomSheetMetadata(skipPartiallyExpanded = true)
    ) { key ->
        ChatRoomAttachFileSheet(
            texts = texts(),
            onCloudDriveClick = {
                navigationHandler.returnResult(
                    ChatRoomAttachResult.KEY,
                    ChatRoomAttachResult.CloudDriveFiles(key.chatId),
                )
            },
            onDeviceFilesClick = {
                navigationHandler.returnResult(
                    ChatRoomAttachResult.KEY,
                    ChatRoomAttachResult.DeviceFiles(key.chatId),
                )
            },
        )
    }

    entry<ChatRoomGiphyPickerNavKey> { key ->
        ChatRoomGiphyPickerEntry(
            onSend = { giphy ->
                navigationHandler.returnResult(
                    ChatRoomAttachResult.KEY,
                    ChatRoomAttachResult.SendGiphy(chatId = key.chatId, giphy = giphy),
                )
            },
            onBack = navigationHandler::back,
        )
    }

    entry<ChatRoomLocationPickerNavKey> { key ->
        val viewModel =
            hiltViewModel<ChatLocationPickerViewModel, ChatLocationPickerViewModel.Factory> {
                it.create(
                    ChatLocationPickerViewModel.Args(
                        initialLatitude = key.initialLatitude,
                        initialLongitude = key.initialLongitude,
                    )
                )
            }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        ChatLocationPicker(
            uiState = uiState,
            texts = texts().locationPicker,
            isEditing = key.editingMessageId != null,
            initialLatitude = key.initialLatitude,
            initialLongitude = key.initialLongitude,
            onBack = navigationHandler::back,
            onEnableGeolocation = viewModel::onEnableGeolocation,
            onCanFollowDeviceChanged = viewModel::onCanFollowDeviceChanged,
            onMapMoved = viewModel::onMapMoved,
            onSend = { latitude, longitude, snapshot ->
                navigationHandler.returnResult(
                    ChatRoomAttachResult.KEY,
                    ChatRoomAttachResult.SendLocation(
                        chatId = key.chatId,
                        latitude = latitude,
                        longitude = longitude,
                        snapshot = snapshot,
                        editingMessageId = key.editingMessageId,
                    ),
                )
            },
        )
    }
}

/**
 * The GIF picker, and the selected GIF full screen with the send button, the same as the legacy
 * picker. Both steps are one entry, so that the result closes the whole picker.
 */
@Composable
private fun ChatRoomGiphyPickerEntry(
    onSend: (Giphy) -> Unit,
    onBack: () -> Unit,
) {
    var selected by rememberSaveable(stateSaver = GiphySaver) { mutableStateOf<Giphy?>(null) }
    val giphy = selected
    if (giphy == null) {
        GiphyPickerScreen(
            onGifSelected = { selected = it },
            onBack = onBack,
        )
    } else {
        BackHandler { selected = null }
        val imageUrl = remember(giphy) { giphyUrl(giphy.webpSrc) }
        AndroidTheme(isDark = true, useLegacyStatusBarColor = false) {
            GiphyViewerScreen(
                imageUrl = imageUrl,
                title = giphy.title,
                showSendButton = true,
                onSend = { onSend(giphy) },
            )
        }
    }
}

private val GiphySaver = Saver<Giphy?, String>(
    save = { giphy -> giphy?.let { Json.encodeToString(it) } },
    restore = { json -> Json.decodeFromString<Giphy>(json) },
)

@Composable
private fun ChatRoomAttachSheetEntry(
    chatId: Long,
    texts: ChatRoomAttachTexts,
    onResult: (ChatRoomAttachResult) -> Unit,
) {
    val context = LocalContext.current
    val galleryViewModel = hiltViewModel<ChatGalleryViewModel>()
    val galleryUiState by galleryViewModel.uiState.collectAsStateWithLifecycle()
    var galleryAccess by remember { mutableStateOf(galleryAccess(context)) }
    // The user can change the access in the system settings while the sheet is open.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        galleryAccess = galleryAccess(context)
    }
    val galleryAccessLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        galleryAccess = galleryAccess(context)
        // A partial access can select other items, so the gallery is read again.
        if (galleryAccess != ChatGalleryAccess.Denied) galleryViewModel.loadGallery()
    }
    LaunchedEffect(galleryAccess) {
        if (galleryAccess != ChatGalleryAccess.Denied) galleryViewModel.loadGallery()
    }

    ChatRoomAttachSheet(
        galleryItems = galleryUiState.items,
        isGalleryLoading = galleryUiState.isLoading,
        galleryAccess = galleryAccess,
        texts = texts,
        onTakePicture = {
            Analytics.tracker.trackEvent(ChatConversationTakePictureMenuItemEvent)
            onResult(ChatRoomAttachResult.TakePicture(chatId))
        },
        onGalleryItemClick = { item ->
            val uri = item.fileUri ?: return@ChatRoomAttachSheet
            Analytics.tracker.trackEvent(
                ChatImageAttachmentItemSelectedEvent(
                    ChatImageAttachmentItemSelected.SelectionType.SingleMode, 1
                )
            )
            onResult(ChatRoomAttachResult.GalleryItem(chatId = chatId, uri = uri))
        },
        onRequestGalleryAccess = { galleryAccessLauncher.launch(galleryPermissions()) },
        onOptionClick = { option ->
            Analytics.tracker.trackEvent(option.analyticsEvent())
            onResult(ChatRoomAttachResult.Option(chatId = chatId, option = option))
        },
    )
}

private fun ChatRoomAttachOption.analyticsEvent() = when (this) {
    ChatRoomAttachOption.Gallery -> ChatConversationGalleryMenuItemEvent
    ChatRoomAttachOption.File -> ChatConversationFileMenuItemEvent
    ChatRoomAttachOption.Gif -> ChatConversationGIFMenuItemEvent
    ChatRoomAttachOption.Scan -> ChatConversationScanMenuItemEvent
    ChatRoomAttachOption.Location -> ChatConversationLocationMenuItemEvent
    ChatRoomAttachOption.Contact -> ChatConversationContactMenuItemEvent
}

private fun galleryPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )

    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
    )

    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun galleryAccess(context: Context): ChatGalleryAccess {
    fun isGranted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                (isGranted(Manifest.permission.READ_MEDIA_IMAGES) ||
                        isGranted(Manifest.permission.READ_MEDIA_VIDEO)) -> ChatGalleryAccess.Full

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ->
            ChatGalleryAccess.Partial

        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
                isGranted(Manifest.permission.READ_EXTERNAL_STORAGE) -> ChatGalleryAccess.Full

        else -> ChatGalleryAccess.Denied
    }
}
