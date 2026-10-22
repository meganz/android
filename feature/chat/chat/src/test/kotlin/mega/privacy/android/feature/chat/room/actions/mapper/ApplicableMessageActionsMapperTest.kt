package mega.privacy.android.feature.chat.room.actions.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.ContactAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingFileAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.TypedMessage
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.chat.messages.invalid.FormatInvalidMessage
import mega.privacy.android.domain.entity.chat.messages.management.TitleChangeMessage
import mega.privacy.android.domain.entity.chat.messages.meta.InvalidMetaMessage
import mega.privacy.android.domain.entity.chat.messages.meta.LocationMessage
import mega.privacy.android.domain.entity.chat.messages.meta.RichPreviewMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ApplicableMessageActionsMapperTest {

    private val underTest = ApplicableMessageActionsMapper()

    @Test
    fun `test that invoke returns no actions when no message is selected`() {
        assertThat(underTest(emptyList(), areTransfersPaused = true)).isEmpty()
    }

    @Test
    fun `test that invoke returns the actions of a text message that the user sent`() {
        val message = text(isMine = true, isEditable = true, isDeletable = true)

        assertThat(underTest(listOf(message), areTransfersPaused = false)).containsExactly(
            MessageAction.Edit,
            MessageAction.Copy,
            MessageAction.Forward,
            MessageAction.Select,
            MessageAction.Delete,
        ).inOrder()
    }

    @Test
    fun `test that invoke returns the actions of a text message that another user sent`() {
        val message = text(isMine = false, isEditable = true, isDeletable = true)

        assertThat(underTest(listOf(message), areTransfersPaused = false)).containsExactly(
            MessageAction.Copy,
            MessageAction.Forward,
            MessageAction.Select,
        ).inOrder()
    }

    @Test
    fun `test that invoke returns the actions of an existing file`() {
        val message = file(exists = true)

        assertThat(underTest(listOf(message), areTransfersPaused = false)).containsExactly(
            MessageAction.OpenWith,
            MessageAction.Forward,
            MessageAction.Share,
            MessageAction.Select,
            MessageAction.Import,
            MessageAction.SaveToDevice,
            MessageAction.AvailableOffline,
        ).inOrder()
    }

    @Test
    fun `test that invoke returns only the actions for several files when several files are selected`() {
        val messages = listOf(file(exists = true), file(exists = true))

        assertThat(underTest(messages, areTransfersPaused = false)).containsExactly(
            MessageAction.Forward,
            MessageAction.Share,
            MessageAction.Import,
            MessageAction.SaveToDevice,
        ).inOrder()
    }

    @Test
    fun `test that invoke returns only select when the file does not exist`() {
        assertThat(underTest(listOf(file(exists = false)), areTransfersPaused = false))
            .containsExactly(MessageAction.Select)
    }

    @Test
    fun `test that invoke does not return forward when the voice clip does not exist`() {
        val message = mock<VoiceClipMessage> { on { exists } doReturn false }

        assertThat(underTest(listOf(message), areTransfersPaused = false))
            .doesNotContain(MessageAction.Forward)
    }

    @Test
    fun `test that invoke returns the actions of a contact that is a contact of the user`() {
        val message = contact(isContact = true)

        assertThat(underTest(listOf(message), areTransfersPaused = false)).containsExactly(
            MessageAction.ContactInfo,
            MessageAction.SendMessage,
            MessageAction.Forward,
            MessageAction.Select,
        ).inOrder()
    }

    @Test
    fun `test that invoke returns invite when the contact is not a contact of the user`() {
        val messages = listOf(contact(isContact = false), contact(isContact = false))

        assertThat(underTest(messages, areTransfersPaused = false)).containsExactly(
            MessageAction.Invite,
            MessageAction.Forward,
        ).inOrder()
    }

    @Test
    fun `test that invoke does not return invite when the contact is the user`() {
        val message = contact(isContact = false, isMe = true)

        assertThat(underTest(listOf(message), areTransfersPaused = false))
            .doesNotContain(MessageAction.Invite)
    }

    @Test
    fun `test that invoke returns edit location and not edit when the location can be edited`() {
        val message = mock<LocationMessage> {
            on { isMine } doReturn true
            on { isEditable } doReturn true
        }

        val actual = underTest(listOf(message), areTransfersPaused = false)

        assertThat(actual).contains(MessageAction.EditLocation)
        assertThat(actual).doesNotContain(MessageAction.Edit)
        assertThat(actual).contains(MessageAction.Copy)
    }

    @Test
    fun `test that invoke returns copy for a rich preview message`() {
        val message = mock<RichPreviewMessage>()

        assertThat(underTest(listOf(message), areTransfersPaused = false))
            .contains(MessageAction.Copy)
    }

    @Test
    fun `test that invoke does not return edit when several messages are selected`() {
        val messages = listOf(
            text(isMine = true, isEditable = true, isDeletable = true),
            text(isMine = true, isEditable = true, isDeletable = true),
        )

        assertThat(underTest(messages, areTransfersPaused = false)).containsExactly(
            MessageAction.Copy,
            MessageAction.Forward,
            MessageAction.Delete,
        ).inOrder()
    }

    @Test
    fun `test that invoke does not return delete when one message cannot be deleted`() {
        val messages = listOf(
            text(isMine = true, isEditable = false, isDeletable = true),
            text(isMine = true, isEditable = false, isDeletable = false),
        )

        assertThat(underTest(messages, areTransfersPaused = false))
            .doesNotContain(MessageAction.Delete)
    }

    @Test
    fun `test that invoke does not return copy when one message is not a text`() {
        val messages = listOf(
            text(isMine = false, isEditable = false, isDeletable = false),
            file(exists = true),
        )

        assertThat(underTest(messages, areTransfersPaused = false)).containsExactly(
            MessageAction.Forward,
        )
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(
        value = ChatMessageStatus::class,
        names = ["SENDING_MANUAL", "SERVER_REJECTED"],
    )
    fun `test that invoke returns only retry and delete when the message could not be sent`(
        status: ChatMessageStatus,
    ) {
        val message = mock<TextMessage> {
            on { isMine } doReturn true
            on { isEditable } doReturn true
            on { isDeletable } doReturn true
            on { this.status } doReturn status
            on { isSendError() } doReturn true
        }

        assertThat(underTest(listOf(message), areTransfersPaused = false)).containsExactly(
            MessageAction.Retry,
            MessageAction.Delete,
        ).inOrder()
    }

    @ParameterizedTest(name = "transfers paused {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke returns resume transfers only when the transfers are paused`(
        areTransfersPaused: Boolean,
    ) {
        val message = mock<PendingFileAttachmentMessage> {
            on { isMine } doReturn true
            on { isDeletable } doReturn true
            on { isNotSent() } doReturn true
        }

        val actual = underTest(listOf(message), areTransfersPaused = areTransfersPaused)

        assertThat(actual.contains(MessageAction.ResumeTransfers)).isEqualTo(areTransfersPaused)
    }

    @Test
    fun `test that invoke does not return forward for a pending attachment`() {
        val message = mock<PendingFileAttachmentMessage> { on { isNotSent() } doReturn true }

        assertThat(underTest(listOf(message), areTransfersPaused = false))
            .doesNotContain(MessageAction.Forward)
    }

    @Test
    fun `test that invoke returns no actions for a management message`() {
        val message = mock<TitleChangeMessage>()

        assertThat(underTest(listOf(message), areTransfersPaused = false)).isEmpty()
    }

    @Test
    fun `test that invoke returns no actions for an invalid message`() {
        val messages = listOf(mock<FormatInvalidMessage>(), mock<InvalidMetaMessage>())

        messages.forEach { message ->
            assertThat(underTest(listOf(message), areTransfersPaused = false)).isEmpty()
        }
    }

    private fun text(isMine: Boolean, isEditable: Boolean, isDeletable: Boolean): TypedMessage =
        mock<TextMessage> {
            on { this.isMine } doReturn isMine
            on { this.isEditable } doReturn isEditable
            on { this.isDeletable } doReturn isDeletable
        }

    private fun file(exists: Boolean): TypedMessage =
        mock<NodeAttachmentMessage> { on { this.exists } doReturn exists }

    private fun contact(isContact: Boolean, isMe: Boolean = false): TypedMessage =
        mock<ContactAttachmentMessage> {
            on { this.isContact } doReturn isContact
            on { this.isMe } doReturn isMe
        }
}
