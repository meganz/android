package mega.privacy.android.feature.chat.navigation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeShareContentUri
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionEvent
import mega.privacy.android.navigation.destination.ContactInfoNavKey
import mega.privacy.android.navigation.destination.QuotaWarningUpgradeNavKey
import mega.privacy.android.navigation.destination.ShowChatMessagesNavKey
import mega.privacy.android.navigation.payment.QuotaWarningTrigger
import mega.privacy.android.navigation.payment.QuotaWarningType
import mega.privacy.android.shared.nodes.openwith.createOpenWithChooser
import java.io.File
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The destination that a message action opens, or null if the action does not open a
 * destination of the chat room.
 *
 * @param chatId Id of the chat room of the messages.
 */
internal fun ChatRoomActionEvent.actionNavKey(chatId: Long): NavKey? = when (this) {
    is ChatRoomActionEvent.ConfirmDelete -> ChatRoomDeleteMessagesDialogNavKey(
        chatId = chatId,
        messageIds = messages.map { it.msgId },
    )

    ChatRoomActionEvent.ShowForeignStorageOverQuota -> ChatRoomForeignStorageOverQuotaDialogNavKey
    ChatRoomActionEvent.OpenStorageUpsell -> QuotaWarningUpgradeNavKey(
        type = QuotaWarningType.Storage,
        trigger = QuotaWarningTrigger.Upload,
    )

    is ChatRoomActionEvent.OpenContactInfo -> ContactInfoNavKey(email = email)
    is ChatRoomActionEvent.OpenChat -> ShowChatMessagesNavKey(chatId = this.chatId)
    is ChatRoomActionEvent.ShowMessageOptions -> ChatRoomMessageOptionsSheetNavKey(
        chatId = chatId,
        messageId = messageId,
        actions = actions,
        isAvailableOffline = isAvailableOffline,
    )

    is ChatRoomActionEvent.ShowNotSentOptions -> ChatRoomMessageNotSentSheetNavKey(
        chatId = chatId,
        messageId = messageId,
        actions = actions,
    )

    else -> null
}

/**
 * The chooser that shares the files of [ChatRoomActionEvent.ShareFiles] with other apps. A file
 * that is on the device is shared as a file, and a file that is not is shared as a link.
 */
internal fun ChatRoomActionEvent.ShareFiles.toShareChooser(context: Context): Intent {
    val intent = when (content) {
        is NodeShareContentUri.LocalContentUris -> Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mimeType
            putParcelableArrayListExtra(
                Intent.EXTRA_STREAM,
                ArrayList(content.files.map { context.fileProviderUri(it) }),
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        is NodeShareContentUri.RemoteContentUris -> Intent(Intent.ACTION_SEND).apply {
            type = PLAIN_TEXT_MIME_TYPE
            putExtra(Intent.EXTRA_TEXT, content.links.joinToString(separator = "\n\n"))
        }
    }.putExtra(Intent.EXTRA_SUBJECT, title)
    return Intent.createChooser(intent, context.getString(sharedR.string.general_share))
}

/**
 * The chooser that opens the file of [ChatRoomActionEvent.OpenWith] in another app. MEGA is not
 * offered, because MEGA rejects a uri of its own private storage.
 */
internal fun ChatRoomActionEvent.OpenWith.toOpenWithChooser(context: Context): Intent {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        when (val content = content) {
            is NodeContentUri.LocalContentUri -> {
                setDataAndType(context.fileProviderUri(content.file), mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            is NodeContentUri.RemoteContentUri -> setDataAndType(content.url.toUri(), mimeType)
        }
    }
    return createOpenWithChooser(context, intent)
}

/**
 * Puts the text of [ChatRoomActionEvent.CopyText] on the clipboard.
 */
internal fun ChatRoomActionEvent.CopyText.copyToClipboard(context: Context) {
    context.getSystemService(ClipboardManager::class.java)
        ?.setPrimaryClip(ClipData.newPlainText(COPIED_TEXT_LABEL, text))
}

// Another app gets the file through the file provider, because it cannot read the private
// storage of MEGA.
private fun Context.fileProviderUri(file: File): Uri =
    FileProvider.getUriForFile(this, "$packageName.providers.fileprovider", file)

private const val PLAIN_TEXT_MIME_TYPE = "text/plain"
private const val COPIED_TEXT_LABEL = "Copied Text"
