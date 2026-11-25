package mega.privacy.android.feature.chat.navigation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.domain.entity.chat.Giphy
import mega.privacy.android.feature.chat.giphy.GiphyPickerViewModel
import mega.privacy.android.feature.chat.giphy.model.GiphyPickerUiState
import mega.privacy.android.feature.chat.giphy.view.GIPHY_PICKER_ITEM_TAG
import mega.privacy.android.feature.chat.giphy.view.GIPHY_VIEWER_SEND_TAG
import mega.privacy.android.feature.chat.location.ChatLocationPickerViewModel
import mega.privacy.android.feature.chat.location.model.ChatLocationPickerUiState
import mega.privacy.android.feature.chat.location.view.CHAT_LOCATION_PICKER_GEOLOCATION_DIALOG_TAG
import mega.privacy.android.feature.chat.location.view.CHAT_LOCATION_PICKER_PIN_TAG
import mega.privacy.android.feature.chat.room.attachment.ChatGalleryViewModel
import mega.privacy.android.feature.chat.room.attachment.model.ChatGalleryUiState
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_ATTACH_CAMERA_TAG
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_ATTACH_FROM_CLOUD_DRIVE_TAG
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_ATTACH_FROM_DEVICE_TAG
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_ATTACH_OPTION_TAG
import mega.privacy.android.feature.chat.room.view.ChatRoomAttachOption
import mega.privacy.android.feature.chat.room.view.previewChatRoomAttachTexts
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.bottomsheet.BottomSheetMetadata
import mega.privacy.android.core.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import kotlin.reflect.KClass
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class ChatRoomAttachDestinationsTest {

    private val composeTestRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(AnalyticsTestRule()).around(composeTestRule)

    private val navigationHandler = mock<NavigationHandler>()
    private val galleryViewModel = mock<ChatGalleryViewModel> {
        on { uiState } doReturn MutableStateFlow(
            ChatGalleryUiState(items = persistentListOf(), isLoading = false)
        )
    }

    private val giphy = Giphy(
        mp4Src = "https://giphy.mega.nz/a.mp4",
        webpSrc = "https://giphy.mega.nz/a.webp",
        title = "title",
        mp4Size = 100,
        webpSize = 200,
        width = 300,
        height = 400,
    )
    private val giphyPickerViewModel = mock<GiphyPickerViewModel> {
        on { uiState } doReturn MutableStateFlow(
            GiphyPickerUiState(gifs = persistentListOf(giphy), isLoading = false)
        )
    }

    private val locationPickerViewModel = mock<ChatLocationPickerViewModel> {
        on { uiState } doReturn MutableStateFlow(
            ChatLocationPickerUiState.Data(
                isGeolocationEnabled = false,
                currentLocation = null,
                selectedLocation = null,
            )
        )
    }

    private val locationPickerTexts = previewChatRoomAttachTexts().locationPicker

    private val underTest: (NavKey) -> NavEntry<NavKey> = entryProvider {
        chatRoomAttachDestinations(
            navigationHandler = navigationHandler,
            texts = { previewChatRoomAttachTexts() },
        )
    }

    @Test
    fun `test that the attach sheets are bottom sheets`() {
        listOf(ChatRoomAttachSheetNavKey(CHAT_ID), ChatRoomAttachFileSheetNavKey(CHAT_ID))
            .forEach { key ->
                assertThat(underTest(key).metadata[BottomSheetMetadata.KEY]).isEqualTo(true)
            }
    }

    @Test
    fun `test that the attach sheet returns the option that the user clicks`() {
        setContent(ChatRoomAttachSheetNavKey(CHAT_ID))

        composeTestRule.onNodeWithTag(
            "$CHAT_ROOM_ATTACH_OPTION_TAG:${ChatRoomAttachOption.Contact.name}"
        ).performClick()

        verify(navigationHandler).returnResult(
            ChatRoomAttachResult.KEY,
            ChatRoomAttachResult.Option(chatId = CHAT_ID, option = ChatRoomAttachOption.Contact),
        )
    }

    @Test
    fun `test that the attach sheet returns the take picture result when the user clicks the camera`() {
        setContent(ChatRoomAttachSheetNavKey(CHAT_ID))

        composeTestRule.onNodeWithTag(CHAT_ROOM_ATTACH_CAMERA_TAG).performClick()

        verify(navigationHandler).returnResult(
            ChatRoomAttachResult.KEY,
            ChatRoomAttachResult.TakePicture(CHAT_ID),
        )
    }

    @Test
    fun `test that the attach file sheet returns the cloud drive result when the user clicks it`() {
        setContent(ChatRoomAttachFileSheetNavKey(CHAT_ID))

        composeTestRule.onNodeWithTag(CHAT_ROOM_ATTACH_FROM_CLOUD_DRIVE_TAG).performClick()

        verify(navigationHandler).returnResult(
            ChatRoomAttachResult.KEY,
            ChatRoomAttachResult.CloudDriveFiles(CHAT_ID),
        )
    }

    @Test
    fun `test that the attach file sheet returns the device files result when the user clicks it`() {
        setContent(ChatRoomAttachFileSheetNavKey(CHAT_ID))

        composeTestRule.onNodeWithTag(CHAT_ROOM_ATTACH_FROM_DEVICE_TAG).performClick()

        verify(navigationHandler).returnResult(
            ChatRoomAttachResult.KEY,
            ChatRoomAttachResult.DeviceFiles(CHAT_ID),
        )
    }

    @Test
    fun `test that the giphy picker returns the send giphy result when the user sends the selected GIF`() {
        setContent(ChatRoomGiphyPickerNavKey(CHAT_ID))

        composeTestRule.onNodeWithTag("${GIPHY_PICKER_ITEM_TAG}0").performClick()
        composeTestRule.onNodeWithTag(GIPHY_VIEWER_SEND_TAG).performClick()

        verify(navigationHandler).returnResult(
            ChatRoomAttachResult.KEY,
            ChatRoomAttachResult.SendGiphy(chatId = CHAT_ID, giphy = giphy),
        )
    }

    @Test
    fun `test that the giphy picker does not send before the user confirms the selected GIF`() {
        setContent(ChatRoomGiphyPickerNavKey(CHAT_ID))

        composeTestRule.onNodeWithTag("${GIPHY_PICKER_ITEM_TAG}0").performClick()

        composeTestRule.onNodeWithTag(GIPHY_VIEWER_SEND_TAG).assertExists()
        verify(navigationHandler, never()).returnResult(any(), any<ChatRoomAttachResult>())
    }

    @Test
    fun `test that the location picker asks the user to accept the maps provider before it shows the map`() {
        setContent(ChatRoomLocationPickerNavKey(CHAT_ID))

        composeTestRule.onNodeWithTag(CHAT_LOCATION_PICKER_GEOLOCATION_DIALOG_TAG).assertExists()
        composeTestRule.onNodeWithTag(CHAT_LOCATION_PICKER_PIN_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the location picker shows the send title when it sends a new location`() {
        setContent(ChatRoomLocationPickerNavKey(CHAT_ID))

        composeTestRule.onAllNodesWithText(locationPickerTexts.title).onFirst().assertExists()
        composeTestRule.onAllNodesWithText(locationPickerTexts.editTitle).assertCountEquals(0)
    }

    @Test
    fun `test that the location picker shows the edit title when it changes a location message`() {
        setContent(ChatRoomLocationPickerNavKey(CHAT_ID, editingMessageId = MESSAGE_ID))

        composeTestRule.onAllNodesWithText(locationPickerTexts.editTitle).onFirst().assertExists()
        composeTestRule.onAllNodesWithText(locationPickerTexts.title).assertCountEquals(0)
    }

    @Test
    fun `test that the location picker enables geolocation when the user accepts the maps provider`() {
        setContent(ChatRoomLocationPickerNavKey(CHAT_ID))

        composeTestRule.onNodeWithText(sharedR.string.button_continue).performClick()

        verify(locationPickerViewModel).onEnableGeolocation()
    }

    @Test
    fun `test that the location picker closes when the user declines the maps provider`() {
        setContent(ChatRoomLocationPickerNavKey(CHAT_ID))

        composeTestRule.onNodeWithText(sharedR.string.general_dialog_cancel_button).performClick()

        verify(navigationHandler).back()
        verify(locationPickerViewModel, never()).onEnableGeolocation()
    }

    private fun setContent(key: NavKey) {
        val entry = underTest(key)
        composeTestRule.setContent {
            CompositionLocalProvider(LocalViewModelStoreOwner provides viewModelStoreOwner()) {
                entry.Content()
            }
        }
    }

    /**
     * The entries get their view models with Hilt. The test activity is not a Hilt entry point,
     * so the owner already holds the mock view models and Hilt returns them.
     */
    private fun viewModelStoreOwner() = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore().also { store ->
            val viewModels = listOf(galleryViewModel, giphyPickerViewModel, locationPickerViewModel)
            val provider = ViewModelProvider.create(
                store = store,
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(
                        modelClass: KClass<T>,
                        extras: CreationExtras,
                    ): T = viewModels.first { modelClass.isInstance(it) } as T
                },
            )
            provider[ChatGalleryViewModel::class]
            provider[GiphyPickerViewModel::class]
            provider[ChatLocationPickerViewModel::class]
        }
    }

    private companion object {
        const val CHAT_ID = 123L
        const val MESSAGE_ID = 789L
    }
}
