package mega.privacy.android.feature.chat.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.privacy.android.domain.entity.chat.Giphy
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.chat.room.attachment.ChatRoomAttachmentViewModel
import mega.privacy.android.feature.chat.room.attachment.model.ChatRoomAttachmentUiState
import mega.privacy.android.feature.chat.room.view.ChatRoomAttachOption
import mega.privacy.android.feature.chat.room.view.previewChatRoomAttachTexts
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.AddContactsNavKey
import mega.privacy.android.navigation.destination.ShareFilesToChatNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class ChatRoomAttachEffectsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val texts = previewChatRoomAttachTexts()
    private val transferHandler = mock<TransferHandler>()
    private val viewModel = mock<ChatRoomAttachmentViewModel>()
    private val navigationHandler = mock<NavigationHandler> {
        on { monitorResult<Any>(any()) } doReturn emptyFlow()
    }
    private val snackbarHostState = SnackbarHostState()

    @Test
    fun `test that a gallery item result sends the item as a picked file`() {
        setResult(ChatRoomAttachResult.GalleryItem(chatId = CHAT_ID, uri = URI))

        setContent()

        verify(viewModel).onAttachFiles(listOf(UriPath(URI)), PitagTrigger.Picker)
    }

    @Test
    fun `test that a result of another chat room is ignored`() {
        setResult(ChatRoomAttachResult.GalleryItem(chatId = OTHER_CHAT_ID, uri = URI))

        setContent()

        verify(viewModel, never()).onAttachFiles(any(), any())
    }

    @Test
    fun `test that the file option opens the attach file sheet`() {
        setResult(ChatRoomAttachResult.Option(CHAT_ID, ChatRoomAttachOption.File))

        setContent()

        verify(navigationHandler).navigate(ChatRoomAttachFileSheetNavKey(CHAT_ID))
    }

    @Test
    fun `test that the gif option opens the giphy picker of the chat room`() {
        setResult(ChatRoomAttachResult.Option(CHAT_ID, ChatRoomAttachOption.Gif))

        setContent()

        verify(navigationHandler).navigate(ChatRoomGiphyPickerNavKey(CHAT_ID))
    }

    @Test
    fun `test that the send giphy result sends the GIF`() {
        val giphy = Giphy(
            mp4Src = null,
            webpSrc = "https://giphy.mega.nz/a.webp",
            title = null,
            mp4Size = 1,
            webpSize = 2,
            width = 3,
            height = 4,
        )
        setResult(ChatRoomAttachResult.SendGiphy(chatId = CHAT_ID, giphy = giphy))

        setContent()

        verify(viewModel).onSendGiphy(giphy)
    }

    @Test
    fun `test that the cloud drive files result opens the cloud drive picker of the chat room`() {
        setResult(ChatRoomAttachResult.CloudDriveFiles(CHAT_ID))

        setContent()

        verify(navigationHandler).navigate(ShareFilesToChatNavKey(chatId = CHAT_ID))
    }

    @Test
    fun `test that the contact option opens the contact picker when the user has contacts`() {
        setResult(ChatRoomAttachResult.Option(CHAT_ID, ChatRoomAttachOption.Contact))

        setContent(hasAnyContact = true)

        verify(navigationHandler).navigate(AddContactsNavKey(preselectedHandles = emptyList()))
    }

    @Test
    fun `test that the contact option shows the no contacts message when the user has no contacts`() {
        setResult(ChatRoomAttachResult.Option(CHAT_ID, ChatRoomAttachOption.Contact))

        setContent(hasAnyContact = false)

        composeTestRule.waitUntil { snackbarHostState.currentSnackbarData != null }
        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message)
            .isEqualTo(texts.noContacts)
        verify(navigationHandler, never()).navigate(any<AddContactsNavKey>(), any())
    }

    @Test
    fun `test that the cloud drive picker result sends the picked nodes`() {
        val nodes = listOf(NodeId(1L), NodeId(2L))
        whenever(navigationHandler.monitorResult<List<NodeId>>(ShareFilesToChatNavKey.RESULT))
            .thenReturn(flowOf(nodes))
        whenever(navigationHandler.takeResult<List<NodeId>>(ShareFilesToChatNavKey.RESULT))
            .thenReturn(nodes)

        setContent()

        verify(viewModel).onAttachNodes(nodes)
    }

    @Test
    fun `test that the contact picker result sends the picked contacts`() {
        val emails = listOf("a@mega.nz")
        whenever(navigationHandler.monitorResult<List<String>>(AddContactsNavKey.KEY))
            .thenReturn(flowOf(emails))
        whenever(navigationHandler.takeResult<List<String>>(AddContactsNavKey.KEY))
            .thenReturn(emails)

        setContent()

        verify(viewModel).onAttachContacts(emails)
    }

    @Test
    fun `test that the transfer event is handed over to the transfer handler`() {
        val event = TransferTriggerEvent.StartChatUpload.Files(
            chatIds = listOf(CHAT_ID),
            uris = listOf(UriPath(URI)),
            pitagTrigger = PitagTrigger.Picker,
        )

        setContent(transferEvent = triggered(event))

        verify(transferHandler).setTransferEvent(event)
        verify(viewModel).onTransferEventConsumed()
    }

    @Test
    fun `test that the attach nodes failed event shows the files not sent message`() {
        setContent(attachNodesFailedEvent = triggered)

        composeTestRule.waitUntil { snackbarHostState.currentSnackbarData != null }
        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message)
            .isEqualTo(texts.filesNotSent)
    }

    private fun setResult(result: ChatRoomAttachResult) {
        whenever(navigationHandler.monitorResult<ChatRoomAttachResult>(ChatRoomAttachResult.KEY))
            .thenReturn(flowOf(result))
        whenever(navigationHandler.takeResult<ChatRoomAttachResult>(ChatRoomAttachResult.KEY))
            .thenReturn(result)
    }

    private fun setContent(
        hasAnyContact: Boolean = true,
        transferEvent: StateEventWithContent<TransferTriggerEvent> = consumed(),
        attachNodesFailedEvent: StateEvent = consumed,
    ) {
        whenever(viewModel.uiState).thenReturn(
            MutableStateFlow(
                ChatRoomAttachmentUiState(
                    transferEvent = transferEvent,
                    attachNodesFailedEvent = attachNodesFailedEvent,
                )
            )
        )
        composeTestRule.setContent {
            CompositionLocalProvider(LocalSnackBarHostState provides snackbarHostState) {
                ChatRoomAttachEffects(
                    navigationHandler = navigationHandler,
                    transferHandler = transferHandler,
                    chatId = CHAT_ID,
                    chatTitle = "Chat",
                    hasAnyContact = hasAnyContact,
                    texts = texts,
                    viewModel = viewModel,
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private companion object {
        const val CHAT_ID = 123L
        const val OTHER_CHAT_ID = 456L
        const val URI = "content://media/1"
    }
}
