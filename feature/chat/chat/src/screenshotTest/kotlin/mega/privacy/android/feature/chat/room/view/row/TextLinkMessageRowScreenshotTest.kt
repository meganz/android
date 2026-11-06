package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.content.ContextCompat
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.RegexPatternType
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.LinkDetail
import mega.privacy.android.domain.entity.chat.messages.normal.TextLinkMessage
import mega.privacy.android.feature.chat.room.model.ChatLinkPreview
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.icon.pack.R as iconPackR

/**
 * Screenshot tests for the row of a chat room text message with MEGA links.
 *
 * Coil does not load images in preview rendering, so a preview handler loads the drawable
 * resource of each image request.
 */
@OptIn(ExperimentalCoilApi::class)
class TextLinkMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TextLinkMessageRowMineFolderAndFile() {
        Row(
            isMine = true,
            links = listOf(FOLDER_LINK, FILE_LINK),
            previews = listOf(
                ChatLinkPreview.Folder(
                    link = FOLDER_LINK,
                    folderName = "Holiday photos",
                    numberOfFolders = 2,
                    numberOfFiles = 34,
                    size = 125_829_120L,
                ),
                ChatLinkPreview.File(
                    link = FILE_LINK,
                    fileName = "Report.pdf",
                    size = 2_097_152L,
                    iconRes = iconPackR.drawable.ic_pdf_medium_solid,
                ),
            ),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TextLinkMessageRowOtherChat() {
        Row(
            isMine = false,
            links = listOf(CHAT_LINK),
            previews = listOf(
                ChatLinkPreview.Chat(
                    link = CHAT_LINK,
                    chatId = 1L,
                    title = "Project team",
                    numberOfParticipants = 12L,
                ),
            ),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TextLinkMessageRowMineUnavailableChat() {
        Row(
            isMine = true,
            links = listOf(CHAT_LINK),
            previews = listOf(
                ChatLinkPreview.Chat(
                    link = CHAT_LINK,
                    chatId = -1L,
                    title = "",
                    numberOfParticipants = -1L,
                ),
            ),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TextLinkMessageRowOtherContact() {
        Row(
            isMine = false,
            links = listOf(CONTACT_LINK),
            previews = listOf(
                ChatLinkPreview.Contact(
                    link = CONTACT_LINK,
                    userHandle = 1L,
                    email = "ann@mega.co.nz",
                    fullName = "Ann Smith",
                    isContact = true,
                    status = ContactItemStatus.Online,
                    avatar = ChatSenderAvatar(
                        name = "Ann Smith",
                        imageFilePath = null,
                        color = 0xFF00ACC1.toInt(),
                    ),
                ),
            ),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TextLinkMessageRowOtherNotLoaded() {
        Row(
            isMine = false,
            links = listOf(FOLDER_LINK),
            previews = emptyList(),
        )
    }

    @Composable
    private fun Row(
        isMine: Boolean,
        links: List<String>,
        previews: List<ChatLinkPreview>,
    ) {
        val context = LocalContext.current
        val previewHandler = AsyncImagePreviewHandler { request ->
            ContextCompat.getDrawable(context, request.data as Int)!!.asImage()
        }
        CompositionLocalProvider(
            LocalInspectionMode provides true,
            LocalAsyncImagePreviewHandler provides previewHandler,
        ) {
            AndroidThemeForPreviews {
                val message = TextLinkMessage(
                    chatId = 1L,
                    msgId = 2L,
                    time = 0L,
                    isDeletable = true,
                    isEditable = true,
                    isMine = isMine,
                    userHandle = 3L,
                    reactions = emptyList(),
                    status = ChatMessageStatus.SEEN,
                    content = "Have a look: " + links.joinToString(" "),
                    rowId = 4L,
                    isEdited = false,
                    links = links.map { LinkDetail(it, RegexPatternType.WHITELISTED_URL) },
                )
                TextLinkMessageRow(
                    item = ChatMessageItem.UserMessageItem(
                        message = message,
                        reactions = persistentListOf(),
                        showsForwardIcon = true,
                    ),
                    message = message,
                    links = links.toImmutableList(),
                    previews = previews.toImmutableList(),
                    isSelectMode = false,
                    isSelected = false,
                    senderAvatar = ChatSenderAvatar(
                        name = "Ann",
                        imageFilePath = null,
                        color = 0xFF00ACC1.toInt(),
                    ),
                    callbacks = ChatMessageRowCallbacks(
                        onLongClick = {},
                        onSelectionChanged = { _, _ -> },
                        onForwardClick = {},
                        onNotSentClick = {},
                        onReactionClick = { _, _ -> },
                        onReactionLongClick = { _, _ -> },
                        onMoreReactionsClick = {},
                    ),
                    onNavigate = {},
                    onContactLinkClick = {},
                )
            }
        }
    }

    private companion object {
        const val FOLDER_LINK = "https://mega.nz/folder/abc#key"
        const val FILE_LINK = "https://mega.nz/file/abc#key"
        const val CHAT_LINK = "https://mega.nz/chat/abc#key"
        const val CONTACT_LINK = "https://mega.nz/C!abc"
    }
}
