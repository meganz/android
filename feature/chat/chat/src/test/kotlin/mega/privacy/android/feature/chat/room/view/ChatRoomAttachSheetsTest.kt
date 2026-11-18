package mega.privacy.android.feature.chat.room.view

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.domain.entity.chat.FileGalleryItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class ChatRoomAttachSheetsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val texts = previewChatRoomAttachTexts()
    private val onTakePicture = mock<() -> Unit>()
    private val onGalleryItemClick = mock<(FileGalleryItem) -> Unit>()
    private val onRequestGalleryAccess = mock<() -> Unit>()
    private val onOptionClick = mock<(ChatRoomAttachOption) -> Unit>()
    private val onCloudDriveClick = mock<() -> Unit>()
    private val onDeviceFilesClick = mock<() -> Unit>()

    @Test
    fun `test that the attach sheet runs the option that the user clicks`() {
        setAttachSheet()

        ChatRoomAttachOption.entries.forEach { option ->
            composeTestRule.onNodeWithTag("$CHAT_ROOM_ATTACH_OPTION_TAG:${option.name}")
                .performClick()
            verify(onOptionClick).invoke(option)
        }
    }

    @Test
    fun `test that the attach sheet shows the label of each option`() {
        setAttachSheet()

        listOf(texts.gallery, texts.file, texts.gif, texts.scan, texts.location, texts.contact)
            .forEach { composeTestRule.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun `test that the attach sheet opens the camera when the user clicks the camera tile`() {
        setAttachSheet(access = ChatGalleryAccess.Full)

        composeTestRule.onNodeWithTag(CHAT_ROOM_ATTACH_CAMERA_TAG).performClick()

        verify(onTakePicture).invoke()
    }

    @Test
    fun `test that the attach sheet asks for the gallery access when the access is denied`() {
        setAttachSheet(access = ChatGalleryAccess.Denied)

        composeTestRule.onNodeWithTag(CHAT_ROOM_ATTACH_GALLERY_ACCESS_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(texts.allowGalleryAccessAction).performClick()

        verify(onRequestGalleryAccess).invoke()
    }

    @Test
    fun `test that the attach sheet asks for more gallery access when the access is partial`() {
        setAttachSheet(access = ChatGalleryAccess.Partial)

        composeTestRule.onNodeWithTag(CHAT_ROOM_ATTACH_GALLERY_ACCESS_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CHAT_ROOM_ATTACH_GALLERY_PARTIAL_ACCESS_TAG).performClick()

        verify(onRequestGalleryAccess).invoke()
    }

    @Test
    fun `test that the attach sheet sends the gallery item that the user clicks`() {
        val item = FileGalleryItem(
            id = 7L,
            isImage = true,
            isTakePicture = false,
            fileUri = "content://media/7",
        )
        setAttachSheet(access = ChatGalleryAccess.Full, items = persistentListOf(item))

        composeTestRule.onNodeWithTag("$CHAT_ROOM_ATTACH_GALLERY_ITEM_TAG:7").performClick()

        verify(onGalleryItemClick).invoke(item)
    }

    @Test
    fun `test that the attach sheet shows the progress bar when the gallery is loading`() {
        setAttachSheet(access = ChatGalleryAccess.Full, isLoading = true)

        composeTestRule.onNodeWithTag(CHAT_ROOM_ATTACH_GALLERY_LOADING_TAG).assertExists()
    }

    @Test
    fun `test that the attach sheet hides the progress bar when the gallery is loaded`() {
        setAttachSheet(access = ChatGalleryAccess.Full, isLoading = false)

        composeTestRule.onNodeWithTag(CHAT_ROOM_ATTACH_GALLERY_LOADING_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the attach file sheet shows the send title`() {
        setAttachFileSheet()

        composeTestRule.onNodeWithText(texts.send).assertIsDisplayed()
    }

    @Test
    fun `test that the attach file sheet opens the cloud drive picker when the user clicks it`() {
        setAttachFileSheet()

        composeTestRule.onNodeWithText(texts.fromCloudDrive).performClick()

        verify(onCloudDriveClick).invoke()
    }

    @Test
    fun `test that the attach file sheet opens the device file picker when the user clicks it`() {
        setAttachFileSheet()

        composeTestRule.onNodeWithTag(CHAT_ROOM_ATTACH_FROM_DEVICE_TAG).performClick()

        verify(onDeviceFilesClick).invoke()
    }

    private fun setAttachSheet(
        access: ChatGalleryAccess = ChatGalleryAccess.Full,
        items: ImmutableList<FileGalleryItem> = persistentListOf(),
        isLoading: Boolean = false,
    ) {
        composeTestRule.setContent {
            ChatRoomAttachSheet(
                galleryItems = items,
                isGalleryLoading = isLoading,
                galleryAccess = access,
                texts = texts,
                onTakePicture = onTakePicture,
                onGalleryItemClick = onGalleryItemClick,
                onRequestGalleryAccess = onRequestGalleryAccess,
                onOptionClick = onOptionClick,
            )
        }
    }

    private fun setAttachFileSheet() {
        composeTestRule.setContent {
            ChatRoomAttachFileSheet(
                texts = texts,
                onCloudDriveClick = onCloudDriveClick,
                onDeviceFilesClick = onDeviceFilesClick,
            )
        }
    }
}
