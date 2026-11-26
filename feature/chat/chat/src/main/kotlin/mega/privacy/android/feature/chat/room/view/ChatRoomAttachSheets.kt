package mega.privacy.android.feature.chat.room.view

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.TextOnlyButton
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.indicators.InfiniteProgressBarIndicator
import mega.android.core.ui.components.sheets.BottomSheetAction
import mega.android.core.ui.components.sheets.SheetActionHeader
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.domain.entity.chat.FileGalleryItem
import mega.privacy.android.feature.chat.components.attach.ChatAttachCell
import mega.privacy.android.feature.chat.components.attach.ChatAttachLocationButtonCell
import mega.privacy.android.feature.chat.components.attach.ChatAttachCellPlaceholder
import mega.privacy.android.feature.chat.components.attach.ChatGalleryTile
import mega.privacy.android.feature.chat.location.view.ChatLocationPickerTexts
import mega.privacy.android.feature.chat.location.view.previewChatLocationPickerTexts
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The texts of the chat room attach sheets and of the attach actions that the caller supplies.
 *
 * @property gallery Label of the option that opens the system photo picker.
 * @property file Label of the option that opens the sheet to send files.
 * @property gif Label of the option that opens the GIF picker.
 * @property scan Label of the option that opens the document scanner.
 * @property location Label of the option that sends a location.
 * @property contact Label of the option that sends contacts.
 * @property allowGalleryAccessTitle Title of the view that asks for access to the device gallery.
 * @property allowGalleryAccessAction Label of the button that asks for access to the device
 * gallery.
 * @property send Title of the attach file sheet and label of the send button of the in-app
 * camera.
 * @property fromCloudDrive Label of the option that sends files from the cloud drive.
 * @property noContacts Message that shows when the user sends a contact but has no contacts.
 * @property filesNotSent Message that shows when one or more cloud drive files could not be sent.
 * @property allow Label of the snackbar action that opens the app settings after the user denies
 * a permission.
 * @property cameraTitle Title of the in-app camera. It receives the title of the chat room.
 * @property locationPermissionDenied Message that shows when the user sends a location but the
 * app cannot read the precise location of the device.
 * @property locationPicker Texts of the location picker.
 */
@Immutable
data class ChatRoomAttachTexts(
    val gallery: String,
    val file: String,
    val gif: String,
    val scan: String,
    val location: String,
    val contact: String,
    val allowGalleryAccessTitle: String,
    val allowGalleryAccessAction: String,
    val send: String,
    val fromCloudDrive: String,
    val noContacts: String,
    val filesNotSent: String,
    val allow: String,
    val cameraTitle: (chatTitle: String) -> String,
    val locationPermissionDenied: String,
    val locationPicker: ChatLocationPickerTexts,
)

/**
 * An option of the chat room attach sheet.
 */
enum class ChatRoomAttachOption {
    /**
     * Opens the system photo picker.
     */
    Gallery,

    /**
     * Opens the sheet to send files from the cloud drive or the device.
     */
    File,

    /**
     * Opens the GIF picker.
     */
    Gif,

    /**
     * Opens the document scanner.
     */
    Scan,

    /**
     * Sends a location.
     */
    Location,

    /**
     * Sends contacts.
     */
    Contact,
}

/**
 * The access of the app to the images and videos of the device.
 */
enum class ChatGalleryAccess {
    /**
     * The app cannot read the images and videos of the device.
     */
    Denied,

    /**
     * The app can read only the images and videos that the user selected.
     */
    Partial,

    /**
     * The app can read all the images and videos of the device.
     */
    Full,
}

/**
 * The sheet that the attach button of the chat room opens: the device gallery with the camera,
 * and the options to send files, a GIF, a scan, a location or contacts.
 *
 * @param galleryItems Images and videos of the device, newest first.
 * @param isGalleryLoading Whether the device gallery is still being read.
 * @param galleryAccess Access of the app to the device gallery.
 * @param texts Texts that the caller supplies.
 * @param onTakePicture Opens the in-app camera.
 * @param onGalleryItemClick Sends an image or a video of the device gallery.
 * @param onRequestGalleryAccess Asks the user for access to the device gallery.
 * @param onOptionClick Runs an option of the sheet.
 * @param useLocationButton True when the location option is the system location button, which
 * is the only way to grant the precise location from API 37. The option runs after the user
 * answers the location dialog of the button, or when the user taps the label of the option and
 * the precise location is already granted. Only the button can ask for the permission, so the
 * label does nothing before that.
 */
@Composable
internal fun ChatRoomAttachSheet(
    galleryItems: ImmutableList<FileGalleryItem>,
    isGalleryLoading: Boolean,
    galleryAccess: ChatGalleryAccess,
    texts: ChatRoomAttachTexts,
    onTakePicture: () -> Unit,
    onGalleryItemClick: (FileGalleryItem) -> Unit,
    onRequestGalleryAccess: () -> Unit,
    onOptionClick: (ChatRoomAttachOption) -> Unit,
    modifier: Modifier = Modifier,
    useLocationButton: Boolean = Build.VERSION.SDK_INT >= LOCATION_BUTTON_MIN_SDK,
) {
    Column(modifier = modifier.fillMaxWidth().testTag(CHAT_ROOM_ATTACH_SHEET_TAG)) {
        ChatGalleryRow(
            items = galleryItems,
            access = galleryAccess,
            texts = texts,
            onTakePicture = onTakePicture,
            onItemClick = onGalleryItemClick,
            onRequestAccess = onRequestGalleryAccess,
            modifier = Modifier.padding(4.dp),
        )
        if (isGalleryLoading) {
            InfiniteProgressBarIndicator(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .testTag(CHAT_ROOM_ATTACH_GALLERY_LOADING_TAG)
            )
        } else {
            Spacer(modifier = Modifier.height(4.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AttachCell(
                option = ChatRoomAttachOption.Gallery,
                icon = IconPack.Medium.Thin.Outline.Images,
                name = texts.gallery,
                onClick = onOptionClick,
            )
            AttachCell(
                option = ChatRoomAttachOption.File,
                icon = IconPack.Medium.Thin.Outline.File02,
                name = texts.file,
                onClick = onOptionClick,
            )
            AttachCell(
                option = ChatRoomAttachOption.Gif,
                icon = IconPack.Medium.Thin.Outline.Gif,
                name = texts.gif,
                onClick = onOptionClick,
            )
            AttachCell(
                option = ChatRoomAttachOption.Scan,
                icon = IconPack.Medium.Thin.Outline.FileScan,
                name = texts.scan,
                onClick = onOptionClick,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 40.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (useLocationButton) {
                val context = LocalContext.current
                // The chat room shows why the location cannot be sent when the user denies it.
                ChatAttachLocationButtonCell(
                    name = texts.location,
                    onPermissionResult = { onOptionClick(ChatRoomAttachOption.Location) },
                    onClick = {
                        if (ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            onOptionClick(ChatRoomAttachOption.Location)
                        }
                    },
                    modifier = Modifier.testTag(CHAT_ROOM_ATTACH_LOCATION_BUTTON_TAG),
                )
            } else {
                AttachCell(
                    option = ChatRoomAttachOption.Location,
                    icon = IconPack.Medium.Thin.Outline.MapPin,
                    name = texts.location,
                    onClick = onOptionClick,
                )
            }
            AttachCell(
                option = ChatRoomAttachOption.Contact,
                icon = IconPack.Medium.Thin.Outline.User,
                name = texts.contact,
                onClick = onOptionClick,
            )
            ChatAttachCellPlaceholder()
            ChatAttachCellPlaceholder()
        }
    }
}

/**
 * The sheet that lets the user select where the files to send come from.
 *
 * @param texts Texts that the caller supplies.
 * @param onCloudDriveClick Opens the cloud drive picker.
 * @param onDeviceFilesClick Opens the system file picker.
 */
@Composable
internal fun ChatRoomAttachFileSheet(
    texts: ChatRoomAttachTexts,
    onCloudDriveClick: () -> Unit,
    onDeviceFilesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().testTag(CHAT_ROOM_ATTACH_FILE_SHEET_TAG)) {
        SheetActionHeader(title = texts.send)
        BottomSheetAction(
            iconPainter = rememberVectorPainter(IconPack.Medium.Thin.Outline.Cloud),
            name = texts.fromCloudDrive,
            onClick = onCloudDriveClick,
            modifier = Modifier.testTag(CHAT_ROOM_ATTACH_FROM_CLOUD_DRIVE_TAG),
        )
        BottomSheetAction(
            iconPainter = rememberVectorPainter(IconPack.Medium.Thin.Outline.FileUpload),
            name = stringResource(sharedR.string.upload_bottom_sheet_action_upload_files),
            onClick = onDeviceFilesClick,
            modifier = Modifier.testTag(CHAT_ROOM_ATTACH_FROM_DEVICE_TAG),
        )
    }
}

@Composable
private fun ChatGalleryRow(
    items: ImmutableList<FileGalleryItem>,
    access: ChatGalleryAccess,
    texts: ChatRoomAttachTexts,
    onTakePicture: () -> Unit,
    onItemClick: (FileGalleryItem) -> Unit,
    onRequestAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (access == ChatGalleryAccess.Denied) {
        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CameraTile(onTakePicture)
            ChatGalleryTile(
                modifier = Modifier
                    .weight(1f)
                    .height(TILE_SIZE)
                    .testTag(CHAT_ROOM_ATTACH_GALLERY_ACCESS_TAG),
            ) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MegaIcon(
                            imageVector = IconPack.Medium.Thin.Outline.Image01,
                            tint = IconColor.Secondary,
                            modifier = Modifier.size(24.dp),
                        )
                        MegaText(
                            text = texts.allowGalleryAccessTitle,
                            textColor = TextColor.Primary,
                            style = AppTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    TextOnlyButton(
                        text = texts.allowGalleryAccessAction,
                        onClick = onRequestAccess,
                    )
                }
            }
        }
    } else {
        LazyRow(
            modifier = modifier.testTag(CHAT_ROOM_ATTACH_GALLERY_TAG),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "camera") { CameraTile(onTakePicture) }
            if (access == ChatGalleryAccess.Partial) {
                item(key = "partial_access") {
                    ChatGalleryTile(
                        modifier = Modifier
                            .size(TILE_SIZE)
                            .clickable(onClick = onRequestAccess)
                            .testTag(CHAT_ROOM_ATTACH_GALLERY_PARTIAL_ACCESS_TAG),
                    ) {
                        MegaIcon(
                            imageVector = IconPack.Medium.Thin.Outline.Plus,
                            tint = IconColor.Accent,
                            modifier = Modifier
                                .size(24.dp)
                                .align(Alignment.Center),
                        )
                    }
                }
            }
            items(items = items, key = { it.id }) { item ->
                ChatGalleryTile(
                    modifier = Modifier
                        .size(TILE_SIZE)
                        .clickable { onItemClick(item) }
                        .testTag("$CHAT_ROOM_ATTACH_GALLERY_ITEM_TAG:${item.id}"),
                ) {
                    // The image loader of the app decodes the first frame of a video.
                    AsyncImage(
                        model = item.fileUri,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (!item.isImage) {
                        MegaText(
                            text = item.duration.orEmpty(),
                            textColor = TextColor.OnColor,
                            style = AppTheme.typography.labelSmall,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                                .background(
                                    color = Color.Black.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .padding(4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraTile(onTakePicture: () -> Unit) {
    ChatGalleryTile(
        modifier = Modifier
            .size(TILE_SIZE)
            .clickable(onClick = onTakePicture)
            .testTag(CHAT_ROOM_ATTACH_CAMERA_TAG),
    ) {
        MegaIcon(
            imageVector = IconPack.Medium.Thin.Outline.Camera,
            tint = IconColor.Primary,
            modifier = Modifier
                .size(24.dp)
                .align(Alignment.Center),
        )
    }
}

@Composable
private fun AttachCell(
    option: ChatRoomAttachOption,
    icon: ImageVector,
    name: String,
    onClick: (ChatRoomAttachOption) -> Unit,
) {
    ChatAttachCell(
        icon = icon,
        name = name,
        onClick = { onClick(option) },
        modifier = Modifier.testTag("$CHAT_ROOM_ATTACH_OPTION_TAG:${option.name}"),
    )
}

@CombinedThemePreviews
@Composable
private fun ChatRoomAttachSheetPreview() {
    AndroidThemeForPreviews {
        ChatRoomAttachSheet(
            galleryItems = persistentListOf(),
            isGalleryLoading = false,
            galleryAccess = ChatGalleryAccess.Denied,
            texts = previewChatRoomAttachTexts(),
            onTakePicture = {},
            onGalleryItemClick = {},
            onRequestGalleryAccess = {},
            onOptionClick = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ChatRoomAttachSheetWithLocationButtonPreview() {
    AndroidThemeForPreviews {
        ChatRoomAttachSheet(
            galleryItems = persistentListOf(),
            isGalleryLoading = false,
            galleryAccess = ChatGalleryAccess.Denied,
            texts = previewChatRoomAttachTexts(),
            onTakePicture = {},
            onGalleryItemClick = {},
            onRequestGalleryAccess = {},
            onOptionClick = {},
            useLocationButton = true,
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ChatRoomAttachFileSheetPreview() {
    AndroidThemeForPreviews {
        ChatRoomAttachFileSheet(
            texts = previewChatRoomAttachTexts(),
            onCloudDriveClick = {},
            onDeviceFilesClick = {},
        )
    }
}

internal fun previewChatRoomAttachTexts() = ChatRoomAttachTexts(
    gallery = "Gallery",
    file = "File",
    gif = "GIF",
    scan = "Scan",
    location = "Location",
    contact = "Contact",
    allowGalleryAccessTitle = "Allow access to your Gallery",
    allowGalleryAccessAction = "Allow access",
    send = "Send",
    fromCloudDrive = "From Cloud drive",
    noContacts = "You have no MEGA contacts. Please invite friends from the Contacts section.",
    filesNotSent = "Error. Not correctly sent",
    allow = "Allow",
    cameraTitle = { title -> "Send to $title" },
    locationPermissionDenied = "You denied MEGA access to your location. If you’d like to " +
            "share your location, allow MEGA permission to do so.",
    locationPicker = previewChatLocationPickerTexts(),
)

private val TILE_SIZE = 88.dp

/**
 * The lowest API level where only the system location button can grant the precise location,
 * because the app declares the precise location permission with the onlyForLocationButton flag.
 */
internal const val LOCATION_BUTTON_MIN_SDK = 37

/**
 * Test tag of [ChatRoomAttachSheet].
 */
const val CHAT_ROOM_ATTACH_SHEET_TAG = "chat_room_attach_sheet"

/**
 * Test tag prefix of an option of [ChatRoomAttachSheet], followed by the name of the option.
 */
const val CHAT_ROOM_ATTACH_OPTION_TAG = "$CHAT_ROOM_ATTACH_SHEET_TAG:option"

/**
 * Test tag of the system location button of [ChatRoomAttachSheet].
 */
const val CHAT_ROOM_ATTACH_LOCATION_BUTTON_TAG = "$CHAT_ROOM_ATTACH_SHEET_TAG:location_button"

/**
 * Test tag of the camera tile of [ChatRoomAttachSheet].
 */
const val CHAT_ROOM_ATTACH_CAMERA_TAG = "$CHAT_ROOM_ATTACH_SHEET_TAG:camera"

/**
 * Test tag of the device gallery of [ChatRoomAttachSheet].
 */
const val CHAT_ROOM_ATTACH_GALLERY_TAG = "$CHAT_ROOM_ATTACH_SHEET_TAG:gallery"

/**
 * Test tag prefix of an item of the device gallery, followed by the id of the item.
 */
const val CHAT_ROOM_ATTACH_GALLERY_ITEM_TAG = "$CHAT_ROOM_ATTACH_GALLERY_TAG:item"

/**
 * Test tag of the view that asks for access to the device gallery.
 */
const val CHAT_ROOM_ATTACH_GALLERY_ACCESS_TAG = "$CHAT_ROOM_ATTACH_GALLERY_TAG:access"

/**
 * Test tag of the tile that asks for access to more images and videos of the device gallery.
 */
const val CHAT_ROOM_ATTACH_GALLERY_PARTIAL_ACCESS_TAG =
    "$CHAT_ROOM_ATTACH_GALLERY_TAG:partial_access"

/**
 * Test tag of the progress bar that shows while the device gallery is read.
 */
const val CHAT_ROOM_ATTACH_GALLERY_LOADING_TAG = "$CHAT_ROOM_ATTACH_GALLERY_TAG:loading"

/**
 * Test tag of [ChatRoomAttachFileSheet].
 */
const val CHAT_ROOM_ATTACH_FILE_SHEET_TAG = "chat_room_attach_file_sheet"

/**
 * Test tag of the cloud drive option of [ChatRoomAttachFileSheet].
 */
const val CHAT_ROOM_ATTACH_FROM_CLOUD_DRIVE_TAG = "$CHAT_ROOM_ATTACH_FILE_SHEET_TAG:cloud_drive"

/**
 * Test tag of the device files option of [ChatRoomAttachFileSheet].
 */
const val CHAT_ROOM_ATTACH_FROM_DEVICE_TAG = "$CHAT_ROOM_ATTACH_FILE_SHEET_TAG:device"
