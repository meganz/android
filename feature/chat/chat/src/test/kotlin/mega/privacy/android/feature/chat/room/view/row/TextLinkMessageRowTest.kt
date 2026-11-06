package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.domain.entity.RegexPatternType
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.LinkDetail
import mega.privacy.android.domain.entity.chat.messages.normal.TextLinkMessage
import mega.privacy.android.feature.chat.components.message.text.MESSAGE_TEXT_TAG
import mega.privacy.android.feature.chat.navigation.ACTION_OPEN_CHAT_LINK
import mega.privacy.android.feature.chat.room.model.ChatLinkPreview
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.navigation.destination.ChatNavKey
import mega.privacy.android.navigation.destination.FileLinkNavKey
import mega.privacy.android.navigation.destination.FolderLinkNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TextLinkMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onNavigate = mock<(NavKey) -> Unit>()
    private val onContactLinkClick = mock<(ChatLinkPreview.Contact) -> Unit>()
    private val onSelectionChanged = mock<(ChatMessageItem, Boolean) -> Unit>()
    private val uriHandler = mock<UriHandler>()

    private fun setRow(
        link: LinkDetail,
        previews: List<ChatLinkPreview> = emptyList(),
        isSelectMode: Boolean = false,
    ): ChatMessageItem.UserMessageItem {
        val message = TextLinkMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = true,
            isEditable = true,
            isMine = true,
            userHandle = 3L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = link.link,
            rowId = 4L,
            isEdited = false,
            links = listOf(link),
        )
        val item = ChatMessageItem.UserMessageItem(
            message = message,
            reactions = persistentListOf(),
            showsForwardIcon = true,
        )
        composeRule.setContent {
            AndroidTheme(isDark = false) {
                CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                    TextLinkMessageRow(
                        item = item,
                        message = message,
                        links = persistentListOf(link.link),
                        previews = previews.toImmutableList(),
                        isSelectMode = isSelectMode,
                        isSelected = false,
                        senderAvatar = null,
                        callbacks = ChatMessageRowCallbacks(
                            onLongClick = {},
                            onSelectionChanged = onSelectionChanged,
                            onForwardClick = {},
                            onNotSentClick = {},
                            onReactionClick = { _, _ -> },
                            onReactionLongClick = { _, _ -> },
                            onMoreReactionsClick = {},
                        ),
                        onNavigate = onNavigate,
                        onContactLinkClick = onContactLinkClick,
                    )
                }
            }
        }
        return item
    }

    private fun tapLinkInText() {
        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
    }

    private fun tapCard() {
        composeRule.onNodeWithTag(CHAT_LINK_PREVIEW_CARD_TAG, useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `test that a link tap navigates with the loaded content when the content has loaded`() {
        setRow(link = FOLDER, previews = listOf(folderPreview))

        tapLinkInText()

        verify(onNavigate).invoke(FolderLinkNavKey(FOLDER_LINK))
        verifyNoInteractions(uriHandler)
    }

    @Test
    fun `test that a link tap invokes onContactLinkClick when the contact content has loaded`() {
        setRow(link = CONTACT, previews = listOf(contactPreview))

        tapLinkInText()

        verify(onContactLinkClick).invoke(contactPreview)
        verifyNoInteractions(uriHandler, onNavigate)
    }

    @Test
    fun `test that a link tap navigates to the file link when the content has not loaded`() {
        setRow(link = FILE)

        tapLinkInText()

        verify(onNavigate).invoke(FileLinkNavKey(FILE_LINK))
        verifyNoInteractions(uriHandler)
    }

    @Test
    fun `test that a link tap navigates to the folder link when the content has not loaded`() {
        setRow(link = FOLDER)

        tapLinkInText()

        verify(onNavigate).invoke(FolderLinkNavKey(FOLDER_LINK))
        verifyNoInteractions(uriHandler)
    }

    @Test
    fun `test that a link tap opens the link as a URI when the link has no destination`() {
        setRow(link = CONTACT)

        tapLinkInText()

        verify(uriHandler).openUri(CONTACT_LINK)
        verifyNoInteractions(onNavigate, onContactLinkClick)
    }

    @Test
    fun `test that a card tap navigates to the folder link`() {
        setRow(link = FOLDER, previews = listOf(folderPreview))

        tapCard()

        verify(onNavigate).invoke(FolderLinkNavKey(FOLDER_LINK))
    }

    @Test
    fun `test that a card tap navigates to the chat when the chat is available`() {
        setRow(link = CHAT, previews = listOf(chatPreview(numberOfParticipants = 3L)))

        tapCard()

        verify(onNavigate).invoke(
            ChatNavKey(chatId = CHAT_ID, action = ACTION_OPEN_CHAT_LINK, link = CHAT_LINK)
        )
    }

    @Test
    fun `test that a card tap does nothing when the chat is not available`() {
        setRow(link = CHAT, previews = listOf(chatPreview(numberOfParticipants = -1L)))

        tapCard()

        verifyNoInteractions(onNavigate, uriHandler)
    }

    @Test
    fun `test that a card tap selects the row when the chat room is in select mode`() {
        val item = setRow(link = FOLDER, previews = listOf(folderPreview), isSelectMode = true)

        tapCard()

        verify(onSelectionChanged).invoke(item, true)
        verify(onNavigate, never()).invoke(any())
    }

    private val folderPreview = ChatLinkPreview.Folder(
        link = FOLDER_LINK,
        folderName = "Folder",
        numberOfFolders = 1,
        numberOfFiles = 2,
        size = 3L,
    )

    private val contactPreview = ChatLinkPreview.Contact(
        link = CONTACT_LINK,
        userHandle = 5L,
        email = "ann@mega.co.nz",
        fullName = "Ann",
        isContact = false,
        status = ContactItemStatus.Unknown,
        avatar = ChatSenderAvatar(name = "Ann", imageFilePath = null, color = null),
    )

    private fun chatPreview(numberOfParticipants: Long) = ChatLinkPreview.Chat(
        link = CHAT_LINK,
        chatId = CHAT_ID,
        title = "Group",
        numberOfParticipants = numberOfParticipants,
    )

    private companion object {
        const val FOLDER_LINK = "https://mega.nz/folder/abc#key"
        const val FILE_LINK = "https://mega.nz/file/abc#key"
        const val CONTACT_LINK = "https://mega.nz/C!abc"
        const val CHAT_LINK = "https://mega.nz/chat/abc#key"
        const val CHAT_ID = 7L
        val FOLDER = LinkDetail(FOLDER_LINK, RegexPatternType.FOLDER_LINK)
        val FILE = LinkDetail(FILE_LINK, RegexPatternType.FILE_LINK)
        val CONTACT = LinkDetail(CONTACT_LINK, RegexPatternType.CONTACT_LINK)
        val CHAT = LinkDetail(CHAT_LINK, RegexPatternType.CHAT_LINK)
    }
}
