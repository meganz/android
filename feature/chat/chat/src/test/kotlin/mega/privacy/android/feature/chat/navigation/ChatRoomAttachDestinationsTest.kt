package mega.privacy.android.feature.chat.navigation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import kotlin.reflect.KClass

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

    private fun setContent(key: NavKey) {
        val entry = underTest(key)
        composeTestRule.setContent {
            CompositionLocalProvider(LocalViewModelStoreOwner provides viewModelStoreOwner()) {
                entry.Content()
            }
        }
    }

    /**
     * The sheet gets its view model with Hilt. The test activity is not a Hilt entry point, so
     * the owner already holds the mock view model and Hilt returns it.
     */
    private fun viewModelStoreOwner() = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore().also { store ->
            ViewModelProvider.create(
                store = store,
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(
                        modelClass: KClass<T>,
                        extras: CreationExtras,
                    ): T = galleryViewModel as T
                },
            )[ChatGalleryViewModel::class]
        }
    }

    private companion object {
        const val CHAT_ID = 123L
    }
}
