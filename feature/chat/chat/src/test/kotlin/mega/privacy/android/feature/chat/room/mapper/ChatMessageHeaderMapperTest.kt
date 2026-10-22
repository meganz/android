package mega.privacy.android.feature.chat.room.mapper

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.management.CallStartedMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.feature.chat.room.model.ChatListItem
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.time.LocalDateTime
import java.time.ZoneId

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatMessageHeaderMapperTest {

    private lateinit var underTest: ChatMessageHeaderMapper

    private val zoneId = ZoneId.of("Pacific/Auckland")
    private val noon = timeAt(LocalDateTime.of(2026, 10, 20, 12, 0))

    @BeforeEach
    fun setUp() {
        underTest = ChatMessageHeaderMapper()
    }

    @Test
    fun `test that invoke returns null when the list is empty`() {
        assertThat(invoke(message = null, olderMessage = null)).isNull()
    }

    @Test
    fun `test that invoke returns null when there is no newer message`() {
        assertThat(invoke(message = null, olderMessage = userMessage(id = 1L))).isNull()
    }

    @Test
    fun `test that invoke returns a header with date and time when the message is the first message`() {
        val message = userMessage(id = 2L, senderHandle = SENDER, time = noon)

        assertThat(invoke(message = message, olderMessage = null)).isEqualTo(
            ChatListItem.MessageHeaderItem(
                messageId = 2L,
                timeSent = noon,
                senderHandle = SENDER,
                isShownAsMine = false,
                showsDate = true,
                showsUnreadHeader = false,
            )
        )
    }

    @ParameterizedTest(name = "{0} seconds later")
    @ValueSource(longs = [0L, 60L, 180L])
    fun `test that invoke returns null when the same sender sends again within 3 minutes`(
        secondsLater: Long,
    ) {
        val older = userMessage(id = 1L, time = noon)
        val message = userMessage(id = 2L, time = noon + secondsLater)

        assertThat(invoke(message = message, olderMessage = older)).isNull()
    }

    @Test
    fun `test that invoke returns a time header without date when the same sender sends again after more than 3 minutes`() {
        val older = userMessage(id = 1L, time = noon)
        val message = userMessage(id = 2L, time = noon + 181L)

        val actual = invoke(message = message, olderMessage = older)

        assertThat(actual?.timeSent).isEqualTo(noon + 181L)
        assertThat(actual?.showsDate).isFalse()
        assertThat(actual?.showsUnreadHeader).isFalse()
    }

    @Test
    fun `test that invoke returns a time header with the new sender when the sender changes`() {
        val older = userMessage(id = 1L, senderHandle = SENDER, time = noon)
        val message = userMessage(id = 2L, senderHandle = OTHER_SENDER, time = noon + 10L)

        val actual = invoke(message = message, olderMessage = older)

        assertThat(actual?.senderHandle).isEqualTo(OTHER_SENDER)
        assertThat(actual?.showsDate).isFalse()
    }

    @Test
    fun `test that invoke returns a header that is shown as mine when the current user sent the message`() {
        val older = userMessage(id = 1L, senderHandle = SENDER, time = noon)
        val message = userMessage(id = 2L, senderHandle = MY_HANDLE, time = noon, isMine = true)

        assertThat(invoke(message = message, olderMessage = older)?.isShownAsMine).isTrue()
    }

    @Test
    fun `test that invoke returns a header with date when the message is sent on a different day in the time zone within 3 minutes`() {
        // The two times are on the same day in UTC, so only the Auckland time zone separates them.
        val older = userMessage(id = 1L, time = timeAt(LocalDateTime.of(2026, 10, 20, 23, 59)))
        val message = userMessage(id = 2L, time = timeAt(LocalDateTime.of(2026, 10, 21, 0, 1)))

        assertThat(
            underTest(
                message = message,
                olderMessage = older,
                unreadHeaderMessageId = null,
                zoneId = ZoneId.of("UTC"),
            )
        ).isNull()
        assertThat(invoke(message = message, olderMessage = older)?.showsDate).isTrue()
    }

    @Test
    fun `test that invoke returns a header without sender when the message is a management message`() {
        val older = userMessage(id = 1L, senderHandle = SENDER, time = noon)
        val message = managementMessage(id = 2L, senderHandle = SENDER, time = noon)

        assertThat(invoke(message = message, olderMessage = older)).isEqualTo(
            ChatListItem.MessageHeaderItem(
                messageId = 2L,
                timeSent = noon,
                senderHandle = null,
                isShownAsMine = false,
                showsDate = false,
                showsUnreadHeader = false,
            )
        )
    }

    @Test
    fun `test that invoke returns a header when the older message is a management message from the same sender`() {
        val older = managementMessage(id = 1L, senderHandle = SENDER, time = noon)
        val message = userMessage(id = 2L, senderHandle = SENDER, time = noon)

        assertThat(invoke(message = message, olderMessage = older)?.senderHandle).isEqualTo(SENDER)
    }

    @Test
    fun `test that invoke returns an unread header when the message is the unread header message`() {
        val older = userMessage(id = 1L, time = noon, status = ChatMessageStatus.SEEN)
        val message = userMessage(id = 2L, time = noon, status = ChatMessageStatus.NOT_SEEN)

        val actual = invoke(message = message, olderMessage = older, unreadHeaderMessageId = 2L)

        assertThat(actual?.showsUnreadHeader).isTrue()
        assertThat(actual?.timeSent).isEqualTo(noon)
    }

    @Test
    fun `test that invoke returns an unread header when the oldest message of the chat is the unread header message`() {
        val message = userMessage(id = 2L, time = noon, status = ChatMessageStatus.NOT_SEEN)

        assertThat(
            invoke(message = message, olderMessage = null, unreadHeaderMessageId = 2L)
                ?.showsUnreadHeader
        ).isTrue()
    }

    @Test
    fun `test that invoke returns null when the older message is the unread header message`() {
        val older = userMessage(id = 1L, time = noon, status = ChatMessageStatus.NOT_SEEN)
        val message = userMessage(id = 2L, time = noon, status = ChatMessageStatus.NOT_SEEN)

        assertThat(
            invoke(message = message, olderMessage = older, unreadHeaderMessageId = 1L)
        ).isNull()
    }

    @Test
    fun `test that invoke returns no unread header when the older message is the unread header message and the sender changes`() {
        val older = userMessage(
            id = 1L,
            senderHandle = SENDER,
            time = noon,
            status = ChatMessageStatus.NOT_SEEN,
        )
        val message = userMessage(
            id = 2L,
            senderHandle = OTHER_SENDER,
            time = noon,
            status = ChatMessageStatus.NOT_SEEN,
        )

        assertThat(
            invoke(message = message, olderMessage = older, unreadHeaderMessageId = 1L)
                ?.showsUnreadHeader
        ).isFalse()
    }

    @Test
    fun `test that invoke returns one unread header when my message is between unread messages`() {
        val oldestUnread = userMessage(id = 1L, time = noon, status = ChatMessageStatus.NOT_SEEN)
        val mine = userMessage(
            id = 2L,
            senderHandle = MY_HANDLE,
            time = noon + 10L,
            isMine = true,
            status = ChatMessageStatus.DELIVERED,
        )
        val newerUnread = userMessage(
            id = 3L,
            time = noon + 20L,
            status = ChatMessageStatus.NOT_SEEN,
        )
        val seen = userMessage(id = 0L, senderHandle = OTHER_SENDER, time = noon - 10L)

        val headers = listOf(
            invoke(message = newerUnread, olderMessage = mine, unreadHeaderMessageId = 1L),
            invoke(message = mine, olderMessage = oldestUnread, unreadHeaderMessageId = 1L),
            invoke(message = oldestUnread, olderMessage = seen, unreadHeaderMessageId = 1L),
        )

        assertThat(headers.filter { it?.showsUnreadHeader == true }.map { it?.messageId })
            .containsExactly(1L)
    }

    @Test
    fun `test that invoke returns null when the unread header is disabled`() {
        val older = userMessage(id = 1L, time = noon, status = ChatMessageStatus.SEEN)
        val message = userMessage(id = 2L, time = noon, status = ChatMessageStatus.NOT_SEEN)

        assertThat(
            invoke(message = message, olderMessage = older, unreadHeaderMessageId = null)
        ).isNull()
    }

    @Test
    fun `test that invoke returns no unread header when the message is not the unread header message`() {
        val older = userMessage(id = 1L, time = noon, status = ChatMessageStatus.SEEN)
        val message = userMessage(id = 2L, time = noon + 600L, status = ChatMessageStatus.SEEN)

        assertThat(
            invoke(message = message, olderMessage = older, unreadHeaderMessageId = 5L)
                ?.showsUnreadHeader
        ).isFalse()
    }

    private fun invoke(
        message: ChatMessageItem?,
        olderMessage: ChatMessageItem?,
        unreadHeaderMessageId: Long? = null,
    ) = underTest(
        message = message,
        olderMessage = olderMessage,
        unreadHeaderMessageId = unreadHeaderMessageId,
        zoneId = zoneId,
    )

    private fun timeAt(dateTime: LocalDateTime) = dateTime.atZone(zoneId).toEpochSecond()

    private fun userMessage(
        id: Long,
        senderHandle: Long = SENDER,
        time: Long = noon,
        isMine: Boolean = false,
        status: ChatMessageStatus = ChatMessageStatus.SEEN,
    ) = ChatMessageItem.UserMessageItem(
        message = mock<TextMessage> {
            on { msgId } doReturn id
            on { userHandle } doReturn senderHandle
            on { this.time } doReturn time
            on { this.isMine } doReturn isMine
            on { this.status } doReturn status
        },
        reactions = persistentListOf(),
        showsForwardIcon = false,
    )

    private fun managementMessage(
        id: Long,
        senderHandle: Long,
        time: Long,
    ) = ChatMessageItem.ManagementMessageItem(
        message = mock<CallStartedMessage> {
            on { msgId } doReturn id
            on { userHandle } doReturn senderHandle
            on { this.time } doReturn time
            on { status } doReturn ChatMessageStatus.SEEN
        },
        reactions = persistentListOf(),
    )

    private companion object {
        const val SENDER = 10L
        const val OTHER_SENDER = 20L
        const val MY_HANDLE = 30L
    }
}
