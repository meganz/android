package mega.privacy.android.feature.chat.room.actions.model

import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.TypedMessage
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.NodeShareContentUri
import java.io.File

/**
 * Something that the screen must do once for a message action, because it needs the screen: a
 * dialog, a picker, the clipboard, another destination or the composer.
 */
sealed interface ChatRoomActionEvent {

    /**
     * The composer must start to edit the message.
     *
     * @property messageId Id of the message.
     * @property content Text of the message. The composer tells the user that a message without
     * text cannot be edited.
     */
    data class EditMessage(val messageId: Long, val content: String?) : ChatRoomActionEvent

    /**
     * The location picker must open to change the location of the message.
     *
     * @property messageId Id of the location message.
     */
    data class EditLocation(val messageId: Long) : ChatRoomActionEvent

    /**
     * The user must confirm that the messages are deleted.
     *
     * @property messages The messages to delete.
     */
    data class ConfirmDelete(val messages: ImmutableList<TypedMessage>) : ChatRoomActionEvent

    /**
     * The chat picker must open, so that the user selects the chats and contacts that receive
     * the messages.
     *
     * @property messages The messages to forward.
     */
    data class PickForwardDestinations(
        val messages: ImmutableList<TypedMessage>,
    ) : ChatRoomActionEvent

    /**
     * The text must go to the clipboard.
     *
     * @property text The text of the messages, one message on each line.
     */
    data class CopyText(val text: String) : ChatRoomActionEvent

    /**
     * The contact information of the contact must open.
     *
     * @property email Email of the contact.
     */
    data class OpenContactInfo(val email: String) : ChatRoomActionEvent

    /**
     * The chat must open.
     *
     * @property chatId Id of the chat.
     */
    data class OpenChat(val chatId: Long) : ChatRoomActionEvent

    /**
     * The files must be shared with other apps.
     *
     * @property content The files or the links to share.
     * @property title Title of the share.
     * @property mimeType MIME type of all the files, or a wildcard type when the files have
     * different types.
     */
    data class ShareFiles(
        val content: NodeShareContentUri,
        val title: String,
        val mimeType: String,
    ) : ChatRoomActionEvent

    /**
     * The file must open in another app. The screen must start the chooser from
     * `createOpenWithChooser`, so that MEGA is not offered.
     *
     * @property content The local file or the streaming link of the file.
     * @property mimeType MIME type of the file.
     */
    data class OpenWith(val content: NodeContentUri, val mimeType: String) : ChatRoomActionEvent

    /**
     * The PDF viewer must open the file of the message.
     *
     * @property message The message with the PDF file.
     * @property content The local file or the streaming link of the PDF file.
     */
    data class OpenPdf(
        val message: NodeAttachmentMessage,
        val content: NodeContentUri,
    ) : ChatRoomActionEvent

    /**
     * The image viewer must open the image of the message. The user can go through the images of
     * all the file messages of the chat.
     *
     * @property message The message with the image.
     * @property messageIds Ids of the file messages of the chat.
     */
    data class OpenImageViewer(
        val message: NodeAttachmentMessage,
        val messageIds: ImmutableList<Long>,
    ) : ChatRoomActionEvent

    /**
     * The text editor must open the text file of the message. The text editor gets the file from
     * the chat message, so that it can open a file that is not in the cloud drive of the user.
     *
     * @property chatId Id of the chat.
     * @property messageId Id of the message with the text file.
     */
    data class OpenTextEditor(val chatId: Long, val messageId: Long) : ChatRoomActionEvent

    /**
     * The media player must play the audio or video file of the message.
     *
     * @property message The message with the audio or video file.
     * @property content The local file or the streaming link of the file.
     */
    data class OpenMediaPlayer(
        val message: NodeAttachmentMessage,
        val content: NodeContentUri,
    ) : ChatRoomActionEvent

    /**
     * The local copy of the file of the message must open: a ZIP file in the ZIP browser, another
     * file in an app that can show it.
     *
     * @property message The message with the file.
     * @property file The local copy of the file.
     */
    data class OpenLocalFile(
        val message: NodeAttachmentMessage,
        val file: File,
    ) : ChatRoomActionEvent

    /**
     * The folder picker must open, so that the user selects where the files go in the cloud
     * drive.
     *
     * @property messages The messages with the files to import.
     */
    data class PickImportFolder(
        val messages: ImmutableList<NodeAttachmentMessage>,
    ) : ChatRoomActionEvent

    /**
     * The name collision screen must open for the files that have the same name as a node in
     * the destination folder.
     *
     * @property collisions The files with a name collision.
     */
    data class ResolveNameCollisions(
        val collisions: ImmutableList<NodeNameCollision.Chat>,
    ) : ChatRoomActionEvent

    /**
     * The storage upsell must open, because the cloud drive has not enough space for the files.
     */
    data object OpenStorageUpsell : ChatRoomActionEvent

    /**
     * The warning must show that the storage of the owner of the shared folder is full.
     */
    data object ShowForeignStorageOverQuota : ChatRoomActionEvent

    /**
     * The sheet with the reactions and the actions of the message must open.
     *
     * @property messageId Id of the message.
     * @property actions The actions that apply to the message.
     * @property isAvailableOffline True if the file of the message is available offline.
     */
    data class ShowMessageOptions(
        val messageId: Long,
        val actions: ImmutableList<MessageAction>,
        val isAvailableOffline: Boolean,
    ) : ChatRoomActionEvent

    /**
     * The sheet with the actions of a message that was not sent must open.
     *
     * @property messageId Id of the message.
     * @property actions The actions that apply to the message.
     */
    data class ShowNotSentOptions(
        val messageId: Long,
        val actions: ImmutableList<MessageAction>,
    ) : ChatRoomActionEvent
}
