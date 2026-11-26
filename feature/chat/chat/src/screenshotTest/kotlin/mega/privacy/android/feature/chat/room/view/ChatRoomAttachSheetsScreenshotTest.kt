package mega.privacy.android.feature.chat.room.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot tests for the attach sheets of the chat room.
 */
class ChatRoomAttachSheetsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun AttachSheetWithoutGalleryAccess() {
        AttachSheet(access = ChatGalleryAccess.Denied, isLoading = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun AttachSheetWithPartialGalleryAccess() {
        AttachSheet(access = ChatGalleryAccess.Partial, isLoading = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun AttachSheetWithLocationButton() {
        AttachSheet(access = ChatGalleryAccess.Denied, isLoading = false, useLocationButton = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun AttachFileSheet() {
        AndroidThemeForPreviews {
            ChatRoomAttachFileSheet(
                texts = previewChatRoomAttachTexts(),
                onCloudDriveClick = {},
                onDeviceFilesClick = {},
            )
        }
    }

    @Composable
    private fun AttachSheet(
        access: ChatGalleryAccess,
        isLoading: Boolean,
        useLocationButton: Boolean = false,
    ) {
        AndroidThemeForPreviews {
            ChatRoomAttachSheet(
                galleryItems = persistentListOf(),
                isGalleryLoading = isLoading,
                galleryAccess = access,
                texts = previewChatRoomAttachTexts(),
                onTakePicture = {},
                onGalleryItemClick = {},
                onRequestGalleryAccess = {},
                onOptionClick = {},
                useLocationButton = useLocationButton,
            )
        }
    }
}
