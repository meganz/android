package mega.privacy.android.feature.chat.room.model

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import mega.android.core.ui.components.contact.state.ContactItemStatus

/**
 * The loaded content of a MEGA link in a text message, which the message row shows as a card
 * below the text.
 *
 * The [toString] of each type leaves out the link and the personal data, because they must not
 * reach the logs.
 */
@Immutable
sealed interface ChatLinkPreview {

    /**
     * The link, as the message has it.
     */
    val link: String

    /**
     * A contact link.
     *
     * @property link The link.
     * @property userHandle Handle of the user of the link.
     * @property email Email of the user.
     * @property fullName Name of the user.
     * @property isContact True if the user is a contact of the current user.
     * @property status Chat status of the user. [ContactItemStatus.Unknown] shows no status.
     * @property avatar The avatar of the user.
     */
    data class Contact(
        override val link: String,
        val userHandle: Long,
        val email: String,
        val fullName: String,
        val isContact: Boolean,
        val status: ContactItemStatus,
        val avatar: ChatSenderAvatar,
    ) : ChatLinkPreview {
        override fun toString() =
            "Contact(userHandle=$userHandle, isContact=$isContact, status=$status)"
    }

    /**
     * A chat link.
     *
     * @property link The link.
     * @property chatId Id of the chat of the link.
     * @property title Title of the chat.
     * @property numberOfParticipants Number of participants of the chat. Zero or less if the
     * chat is not available.
     */
    data class Chat(
        override val link: String,
        val chatId: Long,
        val title: String,
        val numberOfParticipants: Long,
    ) : ChatLinkPreview {

        /**
         * True if the chat of the link is available, so that the user can open it.
         */
        val isAvailable: Boolean
            get() = numberOfParticipants > 0

        override fun toString() =
            "Chat(chatId=$chatId, numberOfParticipants=$numberOfParticipants)"
    }

    /**
     * A folder link.
     *
     * @property link The link.
     * @property folderName Name of the folder.
     * @property numberOfFolders Number of folders in the folder.
     * @property numberOfFiles Number of files in the folder.
     * @property size Size of the folder in bytes.
     */
    data class Folder(
        override val link: String,
        val folderName: String,
        val numberOfFolders: Int,
        val numberOfFiles: Int,
        val size: Long,
    ) : ChatLinkPreview {
        override fun toString() =
            "Folder(numberOfFolders=$numberOfFolders, numberOfFiles=$numberOfFiles, size=$size)"
    }

    /**
     * A file link.
     *
     * @property link The link.
     * @property fileName Name of the file.
     * @property size Size of the file in bytes.
     * @property iconRes Drawable of the type of the file.
     */
    data class File(
        override val link: String,
        val fileName: String,
        val size: Long,
        @DrawableRes val iconRes: Int,
    ) : ChatLinkPreview {
        override fun toString() = "File(size=$size)"
    }
}
