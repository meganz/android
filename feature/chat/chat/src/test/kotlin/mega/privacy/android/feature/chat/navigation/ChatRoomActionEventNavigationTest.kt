package mega.privacy.android.feature.chat.navigation

import android.content.ClipboardManager
import android.content.Intent
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.domain.entity.chat.messages.TypedMessage
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeShareContentUri
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionEvent
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import mega.privacy.android.navigation.destination.ContactInfoNavKey
import mega.privacy.android.navigation.destination.QuotaWarningUpgradeNavKey
import mega.privacy.android.navigation.destination.ShowChatMessagesNavKey
import mega.privacy.android.navigation.payment.QuotaWarningTrigger
import mega.privacy.android.navigation.payment.QuotaWarningType
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.doReturn

@RunWith(AndroidJUnit4::class)
class ChatRoomActionEventNavigationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun `test that actionNavKey returns the delete messages dialog with the message ids when the event is ConfirmDelete`() {
        val messages = persistentListOf(message(1L), message(2L))

        assertThat(ChatRoomActionEvent.ConfirmDelete(messages).actionNavKey(CHAT_ID))
            .isEqualTo(
                ChatRoomDeleteMessagesDialogNavKey(chatId = CHAT_ID, messageIds = listOf(1L, 2L))
            )
    }

    @Test
    fun `test that actionNavKey returns the foreign storage dialog when the event is ShowForeignStorageOverQuota`() {
        assertThat(ChatRoomActionEvent.ShowForeignStorageOverQuota.actionNavKey(CHAT_ID))
            .isEqualTo(ChatRoomForeignStorageOverQuotaDialogNavKey)
    }

    @Test
    fun `test that actionNavKey returns the storage upsell for an upload when the event is OpenStorageUpsell`() {
        assertThat(ChatRoomActionEvent.OpenStorageUpsell.actionNavKey(CHAT_ID)).isEqualTo(
            QuotaWarningUpgradeNavKey(
                type = QuotaWarningType.Storage,
                trigger = QuotaWarningTrigger.Upload,
            )
        )
    }

    @Test
    fun `test that actionNavKey returns the contact info when the event is OpenContactInfo`() {
        assertThat(ChatRoomActionEvent.OpenContactInfo(EMAIL).actionNavKey(CHAT_ID))
            .isEqualTo(ContactInfoNavKey(email = EMAIL))
    }

    @Test
    fun `test that actionNavKey returns the other chat when the event is OpenChat`() {
        assertThat(ChatRoomActionEvent.OpenChat(OTHER_CHAT_ID).actionNavKey(CHAT_ID))
            .isEqualTo(ShowChatMessagesNavKey(chatId = OTHER_CHAT_ID))
    }

    @Test
    fun `test that actionNavKey returns the message options sheet when the event is ShowMessageOptions`() {
        val event = ChatRoomActionEvent.ShowMessageOptions(
            messageId = MESSAGE_ID,
            actions = persistentListOf(MessageAction.Copy, MessageAction.AvailableOffline),
            isAvailableOffline = true,
        )

        assertThat(event.actionNavKey(CHAT_ID)).isEqualTo(
            ChatRoomMessageOptionsSheetNavKey(
                chatId = CHAT_ID,
                messageId = MESSAGE_ID,
                actions = listOf(MessageAction.Copy, MessageAction.AvailableOffline),
                isAvailableOffline = true,
            )
        )
    }

    @Test
    fun `test that actionNavKey returns the not sent sheet when the event is ShowNotSentOptions`() {
        val event = ChatRoomActionEvent.ShowNotSentOptions(
            messageId = MESSAGE_ID,
            actions = persistentListOf(MessageAction.Retry, MessageAction.Delete),
        )

        assertThat(event.actionNavKey(CHAT_ID)).isEqualTo(
            ChatRoomMessageNotSentSheetNavKey(
                chatId = CHAT_ID,
                messageId = MESSAGE_ID,
                actions = listOf(MessageAction.Retry, MessageAction.Delete),
            )
        )
    }

    @Test
    fun `test that actionNavKey returns null when the event needs the screen`() {
        assertThat(ChatRoomActionEvent.CopyText("text").actionNavKey(CHAT_ID)).isNull()
    }

    @Test
    fun `test that toShareChooser shares the links as text when the files are not on the device`() {
        val event = ChatRoomActionEvent.ShareFiles(
            content = NodeShareContentUri.RemoteContentUris(listOf(LINK, OTHER_LINK)),
            title = TITLE,
            mimeType = "*/*",
        )

        val target = event.toShareChooser(context).chooserTarget()

        assertThat(target.action).isEqualTo(Intent.ACTION_SEND)
        assertThat(target.type).isEqualTo("text/plain")
        assertThat(target.getStringExtra(Intent.EXTRA_TEXT)).isEqualTo("$LINK\n\n$OTHER_LINK")
        assertThat(target.getStringExtra(Intent.EXTRA_SUBJECT)).isEqualTo(TITLE)
    }

    @Test
    fun `test that toOpenWithChooser opens the streaming link with the mime type when the file is not on the device`() {
        val event = ChatRoomActionEvent.OpenWith(
            content = NodeContentUri.RemoteContentUri(url = LINK, shouldStopHttpSever = false),
            mimeType = MIME_TYPE,
        )

        val chooser = event.toOpenWithChooser(context)
        val target = chooser.chooserTarget()

        assertThat(target.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(target.data).isEqualTo(LINK.toUri())
        assertThat(target.type).isEqualTo(MIME_TYPE)
        assertThat(chooser.hasExtra(Intent.EXTRA_EXCLUDE_COMPONENTS)).isTrue()
    }

    @Test
    fun `test that copyToClipboard puts the text on the clipboard`() {
        ChatRoomActionEvent.CopyText("first\nsecond").copyToClipboard(context)

        val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
        assertThat(clip?.getItemAt(0)?.text.toString()).isEqualTo("first\nsecond")
    }

    @Suppress("DEPRECATION")
    private fun Intent.chooserTarget(): Intent {
        assertThat(action).isEqualTo(Intent.ACTION_CHOOSER)
        return requireNotNull(getParcelableExtra(Intent.EXTRA_INTENT))
    }

    private fun message(id: Long) = mock<TypedMessage> {
        on { msgId } doReturn id
    }

    private companion object {
        const val CHAT_ID = 1L
        const val OTHER_CHAT_ID = 2L
        const val MESSAGE_ID = 3L
        const val EMAIL = "contact@example.com"
        const val TITLE = "file.pdf"
        const val MIME_TYPE = "application/pdf"
        const val LINK = "https://mega.nz/file/abc"
        const val OTHER_LINK = "https://mega.nz/file/def"
    }
}
