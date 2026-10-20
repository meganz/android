package mega.privacy.android.feature.chat.room.mapper

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.domain.entity.chat.messages.ContactAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingFileAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingVoiceClipMessage
import mega.privacy.android.domain.entity.chat.messages.TypedMessage
import mega.privacy.android.domain.entity.chat.messages.UserMessage
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.chat.messages.invalid.FormatInvalidMessage
import mega.privacy.android.domain.entity.chat.messages.invalid.InvalidMessage
import mega.privacy.android.domain.entity.chat.messages.invalid.SignatureInvalidMessage
import mega.privacy.android.domain.entity.chat.messages.invalid.UnrecognizableInvalidMessage
import mega.privacy.android.domain.entity.chat.messages.management.AlterParticipantsMessage
import mega.privacy.android.domain.entity.chat.messages.management.CallEndedMessage
import mega.privacy.android.domain.entity.chat.messages.management.CallStartedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ChatLinkCreatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ChatLinkRemovedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ManagementMessage
import mega.privacy.android.domain.entity.chat.messages.management.PermissionChangeMessage
import mega.privacy.android.domain.entity.chat.messages.management.PrivateModeSetMessage
import mega.privacy.android.domain.entity.chat.messages.management.RetentionTimeUpdatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ScheduledMeetingUpdatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.TitleChangeMessage
import mega.privacy.android.domain.entity.chat.messages.management.TruncateHistoryMessage
import mega.privacy.android.domain.entity.chat.messages.meta.GiphyMessage
import mega.privacy.android.domain.entity.chat.messages.meta.InvalidMetaMessage
import mega.privacy.android.domain.entity.chat.messages.meta.LocationMessage
import mega.privacy.android.domain.entity.chat.messages.meta.RichPreviewMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextLinkMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.domain.entity.chat.messages.reactions.Reaction
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.InvalidMessageReason
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatMessageItemMapperTest {

    private lateinit var underTest: ChatMessageItemMapper

    private val uiReactionMapper = mock<UiReactionMapper>()

    @BeforeEach
    fun setUp() {
        whenever(uiReactionMapper(any<List<Reaction>>())).thenReturn(persistentListOf())
        underTest = ChatMessageItemMapper(uiReactionMapper = uiReactionMapper)
    }

    @AfterEach
    fun tearDown() {
        reset(uiReactionMapper)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("userMessageTypes")
    fun `test that invoke returns a user message item when the message is a user message`(
        type: Class<out UserMessage>,
    ) {
        val message = message(type)

        val actual = underTest(message)

        assertThat(actual).isInstanceOf(ChatMessageItem.UserMessageItem::class.java)
        assertThat(actual.message).isEqualTo(message)
    }

    @ParameterizedTest(name = "{0} exists {1} shows forward icon {2}")
    @MethodSource("forwardIconCases")
    fun `test that invoke sets the forward icon from the user message type`(
        type: Class<out UserMessage>,
        exists: Boolean,
        expected: Boolean,
    ) {
        val actual = underTest(message(type, exists = exists))

        assertThat(actual.showsForwardIcon).isEqualTo(expected)
    }

    @ParameterizedTest(name = "is mine {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke shows a user message as mine when the current user sent it`(
        isMine: Boolean,
    ) {
        val actual = underTest(message(TextMessage::class.java, isMine = isMine))

        assertThat(actual.isShownAsMine).isEqualTo(isMine)
    }

    @ParameterizedTest(name = "is mine {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke shows the sender avatar of a user message when the current user did not send it`(
        isMine: Boolean,
    ) {
        val actual = underTest(message(TextMessage::class.java, isMine = isMine))

        assertThat(actual.showsSenderAvatar).isEqualTo(!isMine)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("userMessageTypes")
    fun `test that invoke makes a user message selectable`(type: Class<out UserMessage>) {
        assertThat(underTest(message(type)).isSelectable).isTrue()
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("managementMessageTypes")
    fun `test that invoke returns a management message item when the message is a management message`(
        type: Class<out ManagementMessage>,
    ) {
        val message = message(type)

        val actual = underTest(message)

        assertThat(actual).isInstanceOf(ChatMessageItem.ManagementMessageItem::class.java)
        assertThat(actual.message).isEqualTo(message)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("managementMessageTypes")
    fun `test that invoke does not show a management message as mine when the current user sent it`(
        type: Class<out ManagementMessage>,
    ) {
        assertThat(underTest(message(type, isMine = true)).isShownAsMine).isFalse()
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("managementMessageTypes")
    fun `test that invoke does not make a management message selectable`(
        type: Class<out ManagementMessage>,
    ) {
        assertThat(underTest(message(type)).isSelectable).isFalse()
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("managementMessageTypes")
    fun `test that invoke does not show the forward icon or the sender avatar for a management message`(
        type: Class<out ManagementMessage>,
    ) {
        val actual = underTest(message(type, isMine = false))

        assertThat(actual.showsForwardIcon).isFalse()
        assertThat(actual.showsSenderAvatar).isFalse()
    }

    @ParameterizedTest(name = "{0} is {1}")
    @MethodSource("invalidMessageCases")
    fun `test that invoke returns an invalid message item with the reason of the invalid message`(
        type: Class<out TypedMessage>,
        expected: InvalidMessageReason,
    ) {
        val message = message(type)

        val actual = underTest(message)

        assertThat(actual).isEqualTo(
            ChatMessageItem.InvalidMessageItem(
                message = message,
                reactions = persistentListOf(),
                reason = expected,
            )
        )
    }

    @ParameterizedTest(name = "is mine {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke shows an invalid message as mine when the current user sent it`(
        isMine: Boolean,
    ) {
        val actual = underTest(message(SignatureInvalidMessage::class.java, isMine = isMine))

        assertThat(actual.isShownAsMine).isEqualTo(isMine)
        assertThat(actual.showsSenderAvatar).isEqualTo(!isMine)
    }

    @Test
    fun `test that invoke makes an invalid message selectable without the forward icon`() {
        val actual = underTest(message(FormatInvalidMessage::class.java))

        assertThat(actual.isSelectable).isTrue()
        assertThat(actual.showsForwardIcon).isFalse()
    }

    @Test
    fun `test that invoke sets the reactions from the reaction mapper`() {
        val reactions = listOf(Reaction(reaction = "emoji", count = 1, userHandles = listOf(1L), hasMe = true))
        val expected = persistentListOf(UIReaction(reaction = "emoji", count = 1, hasMe = true))
        whenever(uiReactionMapper(reactions)).thenReturn(expected)

        val actual = underTest(message(TextMessage::class.java, reactions = reactions))

        assertThat(actual.reactions).isEqualTo(expected)
    }

    private fun userMessageTypes(): Stream<Class<out UserMessage>> = Stream.of(
        TextMessage::class.java,
        TextLinkMessage::class.java,
        RichPreviewMessage::class.java,
        GiphyMessage::class.java,
        LocationMessage::class.java,
        ContactAttachmentMessage::class.java,
        NodeAttachmentMessage::class.java,
        VoiceClipMessage::class.java,
        PendingFileAttachmentMessage::class.java,
        PendingVoiceClipMessage::class.java,
    )

    private fun forwardIconCases(): Stream<Arguments> = Stream.of(
        Arguments.of(TextMessage::class.java, true, false),
        Arguments.of(TextLinkMessage::class.java, true, true),
        Arguments.of(RichPreviewMessage::class.java, true, true),
        Arguments.of(GiphyMessage::class.java, true, true),
        Arguments.of(LocationMessage::class.java, true, true),
        Arguments.of(ContactAttachmentMessage::class.java, true, true),
        Arguments.of(NodeAttachmentMessage::class.java, true, true),
        Arguments.of(NodeAttachmentMessage::class.java, false, false),
        Arguments.of(VoiceClipMessage::class.java, true, true),
        Arguments.of(VoiceClipMessage::class.java, false, false),
        Arguments.of(PendingFileAttachmentMessage::class.java, true, false),
        Arguments.of(PendingVoiceClipMessage::class.java, true, false),
    )

    private fun managementMessageTypes(): Stream<Class<out ManagementMessage>> = Stream.of(
        AlterParticipantsMessage::class.java,
        PermissionChangeMessage::class.java,
        TitleChangeMessage::class.java,
        TruncateHistoryMessage::class.java,
        ChatLinkCreatedMessage::class.java,
        ChatLinkRemovedMessage::class.java,
        ScheduledMeetingUpdatedMessage::class.java,
        PrivateModeSetMessage::class.java,
        RetentionTimeUpdatedMessage::class.java,
        CallStartedMessage::class.java,
        CallEndedMessage::class.java,
    )

    private fun invalidMessageCases(): Stream<Arguments> = Stream.of(
        Arguments.of(SignatureInvalidMessage::class.java, InvalidMessageReason.SignatureInvalid),
        Arguments.of(FormatInvalidMessage::class.java, InvalidMessageReason.FormatInvalid),
        Arguments.of(InvalidMetaMessage::class.java, InvalidMessageReason.MetaInvalid),
        Arguments.of(UnrecognizableInvalidMessage::class.java, InvalidMessageReason.Unrecognised),
        Arguments.of(InvalidMessage::class.java, InvalidMessageReason.Unrecognised),
        Arguments.of(ManagementMessage::class.java, InvalidMessageReason.Unrecognised),
        Arguments.of(UserMessage::class.java, InvalidMessageReason.Unrecognised),
        Arguments.of(TypedMessage::class.java, InvalidMessageReason.Unrecognised),
    )

    private fun <T : TypedMessage> message(
        type: Class<T>,
        isMine: Boolean = false,
        exists: Boolean = true,
        reactions: List<Reaction> = emptyList(),
    ): T = Mockito.mock(type).also {
        whenever(it.isMine).thenReturn(isMine)
        whenever(it.exists).thenReturn(exists)
        whenever(it.reactions).thenReturn(reactions)
    }
}
