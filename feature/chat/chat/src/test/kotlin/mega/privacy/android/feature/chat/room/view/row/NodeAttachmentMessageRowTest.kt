package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.feature.chat.components.message.file.FILE_MESSAGE_VIEW_FILE_NAME_TAG
import mega.privacy.android.feature.chat.components.message.file.FILE_MESSAGE_VIEW_FILE_SIZE_TAG
import mega.privacy.android.feature.chat.components.message.file.FILE_MESSAGE_VIEW_FILE_TYPE_ICON_TAG
import mega.privacy.android.feature.chat.components.message.file.FILE_MESSAGE_VIEW_PAUSED_TRANSFERS_WARNING_TAG
import mega.privacy.android.feature.chat.components.message.file.FILE_MESSAGE_VIEW_PROGRESS_TAG
import mega.privacy.android.feature.chat.components.message.file.FILE_MESSAGE_VIEW_ROOT_TAG
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class NodeAttachmentMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onFileClick = mock<(NodeAttachmentMessage) -> Unit>()
    private val onNotSentClick = mock<(ChatMessageItem) -> Unit>()

    private fun setRow(item: ChatMessageItem.UserMessageItem, message: NodeAttachmentMessage) {
        composeRule.setContent {
            NodeAttachmentMessageRow(
                item = item,
                message = message,
                previewPath = null,
                isSelectMode = false,
                isSelected = false,
                senderAvatar = null,
                callbacks = ChatMessageRowCallbacks(
                    onLongClick = {},
                    onSelectionChanged = { _, _ -> },
                    onForwardClick = {},
                    onNotSentClick = onNotSentClick,
                    onReactionClick = { _, _ -> },
                    onReactionLongClick = { _, _ -> },
                    onMoreReactionsClick = {},
                ),
                onFileClick = onFileClick,
            )
        }
    }

    @Test
    fun `test that a tap on the file invokes onFileClick with the message`() {
        val message = nodeMessage()
        val item = item(message)
        setRow(item, message)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_ROOT_TAG, useUnmergedTree = true)
            .performClick()

        verify(onFileClick).invoke(message)
    }

    @Test
    fun `test that a tap on the file invokes onNotSentClick when the message has a send error`() {
        val message = nodeMessage(isMine = true, status = ChatMessageStatus.SERVER_REJECTED)
        val item = item(message)
        setRow(item, message)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_ROOT_TAG, useUnmergedTree = true)
            .performClick()

        verify(onNotSentClick).invoke(item)
        verifyNoInteractions(onFileClick)
    }

    @Test
    fun `test that the row shows the name, the formatted size and the type icon of the file`() {
        val message = nodeMessage(name = "Report.pdf", size = 2048L)
        setRow(item(message), message)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_FILE_NAME_TAG, useUnmergedTree = true)
            .assertTextEquals("Report.pdf")
        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_FILE_SIZE_TAG, useUnmergedTree = true)
            .assertTextEquals("2\u00A0KB")
        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_FILE_TYPE_ICON_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the row shows no load progress and no paused transfers warning`() {
        val message = nodeMessage(
            type = VideoFileTypeInfo(
                mimeType = "video/mp4",
                extension = "mp4",
                duration = 94.seconds,
            ),
        )
        setRow(item(message), message)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_PROGRESS_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithTag(
            FILE_MESSAGE_VIEW_PAUSED_TRANSFERS_WARNING_TAG,
            useUnmergedTree = true,
        ).assertDoesNotExist()
    }

    private fun item(message: NodeAttachmentMessage) = ChatMessageItem.UserMessageItem(
        message = message,
        reactions = persistentListOf(),
        showsForwardIcon = true,
    )

    private fun nodeMessage(
        name: String = "file.pdf",
        size: Long = 30L,
        type: FileTypeInfo = PdfFileTypeInfo,
        isMine: Boolean = false,
        status: ChatMessageStatus = ChatMessageStatus.SEEN,
    ): NodeAttachmentMessage {
        val file = mock<ChatDefaultFile> {
            on { id } doReturn NodeId(1L)
            on { this.name } doReturn name
            on { this.size } doReturn size
            on { this.type } doReturn type
        }
        return NodeAttachmentMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = true,
            isEditable = false,
            isMine = isMine,
            userHandle = 3L,
            reactions = emptyList(),
            status = status,
            content = null,
            exists = true,
            rowId = 4L,
            fileNode = file,
        )
    }
}
