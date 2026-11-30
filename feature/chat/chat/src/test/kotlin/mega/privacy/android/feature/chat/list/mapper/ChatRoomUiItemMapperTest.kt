package mega.privacy.android.feature.chat.list.mapper

import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.privacy.android.domain.entity.chat.ChatAvatarItem
import mega.privacy.android.domain.entity.chat.ChatRoomItem
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.entity.meeting.ChatRoomItemStatus
import mega.privacy.android.feature.chat.list.model.ChatRoomUiItem
import mega.privacy.android.feature.chat.list.model.ChatRoomUiItem.ChatRoomUiAvatar
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatRoomUiItemMapperTest {

    private lateinit var underTest: ChatRoomUiItemMapper

    private val chatRoomTimestampMapper = mock<ChatRoomTimestampMapper> {
        on { getLastTimeFormatted(LAST_TIMESTAMP) } doReturn "Yesterday 09:30"
    }

    @BeforeEach
    fun setUp() {
        underTest = ChatRoomUiItemMapper(chatRoomTimestampMapper)
    }

    @Test
    fun `test that invoke formats the last timestamp when the item has no formatted timestamp yet`() {
        val item = ChatRoomItem.IndividualChatRoomItem(
            chatId = 1L,
            title = "Mieko Kawakami",
            lastTimestamp = LAST_TIMESTAMP,
            lastTimestampFormatted = null,
        )

        val actual = underTest(item)

        assertThat(actual.lastTimestampFormatted).isEqualTo("Yesterday 09:30")
    }

    @Test
    fun `test that invoke marks the last message as loading when the item has no formatted timestamp yet`() {
        val item = ChatRoomItem.GroupChatRoomItem(
            chatId = 2L,
            title = "Recipe test #14",
            lastMessage = "101v6XiljCfTogxGIWcTmUSiQ",
            lastTimestamp = LAST_TIMESTAMP,
            lastTimestampFormatted = null,
        )

        val actual = underTest(item)

        assertThat(actual.isLastMessageLoading).isTrue()
    }

    @Test
    fun `test that invoke does not mark the last message as loading when the item has a formatted timestamp`() {
        val item = ChatRoomItem.GroupChatRoomItem(
            chatId = 2L,
            title = "Recipe test #14",
            lastMessage = "Anna: Seeya all soon!",
            lastTimestamp = LAST_TIMESTAMP,
            lastTimestampFormatted = "Today 14:25",
        )

        val actual = underTest(item)

        assertThat(actual.isLastMessageLoading).isFalse()
        assertThat(actual.lastTimestampFormatted).isEqualTo("Today 14:25")
    }

    @Test
    fun `test that invoke maps an individual chat room item`() {
        val item = ChatRoomItem.IndividualChatRoomItem(
            chatId = 1L,
            title = "Mieko Kawakami",
            lastMessage = "See you tomorrow!",
            lastTimestampFormatted = "Today 14:25",
            unreadCount = 5,
            isMuted = true,
            highlight = true,
            avatar = ChatAvatarItem(
                placeholderText = "M",
                uri = "/avatars/mieko.jpg",
                color = 0xFFFEBC00.toInt(),
            ),
        )

        val actual = underTest(item)

        assertThat(actual.chatId).isEqualTo(1L)
        assertThat(actual.title).isEqualTo("Mieko Kawakami")
        assertThat(actual.lastMessage).isEqualTo("See you tomorrow!")
        assertThat(actual.lastTimestampFormatted).isEqualTo("Today 14:25")
        assertThat(actual.header).isNull()
        assertThat(actual.pendingMeeting).isNull()
        assertThat(actual.showRecurringIcon).isFalse()
        assertThat(actual.unreadCount).isEqualTo(5)
        assertThat(actual.isMuted).isTrue()
        assertThat(actual.highlight).isTrue()
        assertThat(actual.isNoteToSelf).isFalse()
        assertThat(actual.avatar).isEqualTo(
            ChatRoomUiAvatar.Peer(
                placeholderText = "M",
                filePath = "/avatars/mieko.jpg",
                color = 0xFFFEBC00.toInt(),
            )
        )
    }

    @Test
    fun `test that invoke maps a group chat room item to a group avatar`() {
        val item = ChatRoomItem.GroupChatRoomItem(
            chatId = 2L,
            title = "Recipe test #14",
        )

        val actual = underTest(item)

        assertThat(actual.avatar).isEqualTo(ChatRoomUiAvatar.Group)
    }

    @Test
    fun `test that invoke maps a note to self chat room item`() {
        val item = ChatRoomItem.NoteToSelfChatRoomItem(
            chatId = 3L,
            title = "Note to self",
            isMuted = true,
        )

        val actual = underTest(item)

        assertThat(actual.isNoteToSelf).isTrue()
        assertThat(actual.avatar).isEqualTo(ChatRoomUiAvatar.NoteToSelf)
        assertThat(actual.isMuted).isFalse()
    }

    @Test
    fun `test that invoke maps a one-off pending meeting to a one-off pending meeting decoration`() {
        val item = ChatRoomItem.MeetingChatRoomItem(
            chatId = 4L,
            title = "Weekly sync",
            isPending = true,
            scheduledTimestampFormatted = "10:00am - 11:00am",
        )

        val actual = underTest(item)

        assertThat(actual.avatar).isEqualTo(ChatRoomUiAvatar.Meeting)
        assertThat(actual.pendingMeeting)
            .isEqualTo(ChatRoomUiItem.PendingMeeting.OneOff("10:00am - 11:00am"))
    }

    @ParameterizedTest
    @MethodSource("provideRecurrences")
    fun `test that invoke maps a recurring pending meeting to a recurring pending meeting decoration`(
        item: ChatRoomItem.MeetingChatRoomItem,
        expected: ChatRoomUiItem.PendingMeeting.Recurrence,
    ) {
        val actual = underTest(item)

        assertThat(actual.pendingMeeting).isEqualTo(
            ChatRoomUiItem.PendingMeeting.Recurring("10:00am - 11:00am", expected)
        )
        assertThat(actual.showRecurringIcon).isTrue()
    }

    @Test
    fun `test that invoke maps a null pending meeting when the meeting is cancelled`() {
        val item = ChatRoomItem.MeetingChatRoomItem(
            chatId = 4L,
            title = "Weekly sync",
            isPending = true,
            isCancelled = true,
            isRecurringWeekly = true,
            scheduledTimestampFormatted = "10:00am - 11:00am",
        )

        val actual = underTest(item)

        assertThat(actual.pendingMeeting).isNull()
        assertThat(actual.showRecurringIcon).isFalse()
    }

    @Test
    fun `test that invoke maps the recurring icon for a non-pending recurring meeting`() {
        val item = ChatRoomItem.MeetingChatRoomItem(
            chatId = 4L,
            title = "Weekly sync",
            isPending = false,
            isRecurringWeekly = true,
        )

        val actual = underTest(item)

        assertThat(actual.showRecurringIcon).isTrue()
        assertThat(actual.pendingMeeting).isNull()
    }

    @Test
    fun `test that invoke maps the section header of a meeting`() {
        val item = ChatRoomItem.MeetingChatRoomItem(
            chatId = 4L,
            title = "Weekly sync",
            header = "Today",
        )

        val actual = underTest(item)

        assertThat(actual.header).isEqualTo("Today")
    }

    @Test
    fun `test that invoke maps a blank section header to null`() {
        val item = ChatRoomItem.MeetingChatRoomItem(
            chatId = 4L,
            title = "Weekly sync",
            header = " ",
        )

        val actual = underTest(item)

        assertThat(actual.header).isNull()
    }

    @Test
    fun `test that invoke maps a blank last message to null`() {
        val item = ChatRoomItem.IndividualChatRoomItem(
            chatId = 5L,
            title = "Chat",
            lastMessage = " ",
        )

        val actual = underTest(item)

        assertThat(actual.lastMessage).isNull()
    }

    @ParameterizedTest
    @MethodSource("provideUserChatStatuses")
    fun `test that invoke maps the user chat status of an individual chat room item`(
        userChatStatus: UserChatStatus,
        expected: ContactItemStatus,
    ) {
        val item = ChatRoomItem.IndividualChatRoomItem(
            chatId = 1L,
            title = "Mieko Kawakami",
            userChatStatus = userChatStatus,
        )

        val actual = underTest(item)

        assertThat(actual.status).isEqualTo(expected)
    }

    @Test
    fun `test that invoke maps a null user chat status to unknown`() {
        val item = ChatRoomItem.IndividualChatRoomItem(
            chatId = 1L,
            title = "Mieko Kawakami",
            userChatStatus = null,
        )

        val actual = underTest(item)

        assertThat(actual.status).isEqualTo(ContactItemStatus.Unknown)
    }

    @Test
    fun `test that invoke maps a group chat room item to an unknown status`() {
        val item = ChatRoomItem.GroupChatRoomItem(
            chatId = 2L,
            title = "Recipe test #14",
        )

        val actual = underTest(item)

        assertThat(actual.status).isEqualTo(ContactItemStatus.Unknown)
    }

    @Test
    fun `test that invoke maps a meeting chat room item to an unknown status`() {
        val item = ChatRoomItem.MeetingChatRoomItem(
            chatId = 4L,
            title = "Weekly sync",
        )

        val actual = underTest(item)

        assertThat(actual.status).isEqualTo(ContactItemStatus.Unknown)
    }

    @Test
    fun `test that invoke maps a note to self chat room item to an unknown status`() {
        val item = ChatRoomItem.NoteToSelfChatRoomItem(
            chatId = 3L,
            title = "Note to self",
            userChatStatus = UserChatStatus.Online,
        )

        val actual = underTest(item)

        assertThat(actual.status).isEqualTo(ContactItemStatus.Unknown)
    }

    @ParameterizedTest
    @MethodSource("provideCallStatuses")
    fun `test that invoke maps hasOngoingCall from the current call status`(
        callStatus: ChatRoomItemStatus,
        expected: Boolean,
    ) {
        val item = ChatRoomItem.IndividualChatRoomItem(
            chatId = 1L,
            title = "Mieko Kawakami",
            currentCallStatus = callStatus,
        )

        val actual = underTest(item)

        assertThat(actual.hasOngoingCall).isEqualTo(expected)
    }

    @Test
    fun `test that invoke never marks a note to self chat room item as having an ongoing call`() {
        val item = ChatRoomItem.NoteToSelfChatRoomItem(
            chatId = 3L,
            title = "Note to self",
            currentCallStatus = ChatRoomItemStatus.Joined,
        )

        val actual = underTest(item)

        assertThat(actual.hasOngoingCall).isFalse()
    }

    @ParameterizedTest(name = "{0} maps isPrivate to {2}")
    @MethodSource("providePrivateChatRooms")
    fun `test that invoke maps isPrivate from the chat room type and its public state`(
        description: String,
        item: ChatRoomItem,
        expected: Boolean,
    ) {
        val actual = underTest(item)

        assertThat(actual.isPrivate).isEqualTo(expected)
    }

    private fun provideUserChatStatuses(): Stream<Arguments> = Stream.of(
        Arguments.of(UserChatStatus.Online, ContactItemStatus.Online),
        Arguments.of(UserChatStatus.Away, ContactItemStatus.Away),
        Arguments.of(UserChatStatus.Busy, ContactItemStatus.Busy),
        Arguments.of(UserChatStatus.Offline, ContactItemStatus.Offline),
        Arguments.of(UserChatStatus.Invalid, ContactItemStatus.Unknown),
    )

    private fun provideRecurrences(): Stream<Arguments> = Stream.of(
        Arguments.of(
            ChatRoomItem.MeetingChatRoomItem(
                chatId = 4L,
                title = "Weekly sync",
                isPending = true,
                isRecurringDaily = true,
                scheduledTimestampFormatted = "10:00am - 11:00am",
            ),
            ChatRoomUiItem.PendingMeeting.Recurrence.Daily,
        ),
        Arguments.of(
            ChatRoomItem.MeetingChatRoomItem(
                chatId = 4L,
                title = "Weekly sync",
                isPending = true,
                isRecurringWeekly = true,
                scheduledTimestampFormatted = "10:00am - 11:00am",
            ),
            ChatRoomUiItem.PendingMeeting.Recurrence.Weekly,
        ),
        Arguments.of(
            ChatRoomItem.MeetingChatRoomItem(
                chatId = 4L,
                title = "Weekly sync",
                isPending = true,
                isRecurringMonthly = true,
                scheduledTimestampFormatted = "10:00am - 11:00am",
            ),
            ChatRoomUiItem.PendingMeeting.Recurrence.Monthly,
        ),
    )

    private fun providePrivateChatRooms(): Stream<Arguments> = Stream.of(
        Arguments.of(
            "individual chat",
            ChatRoomItem.IndividualChatRoomItem(chatId = 1L, title = "Mieko Kawakami"),
            true,
        ),
        Arguments.of(
            "private group chat",
            ChatRoomItem.GroupChatRoomItem(chatId = 2L, title = "BBC", isPublic = false),
            true,
        ),
        Arguments.of(
            "public group chat",
            ChatRoomItem.GroupChatRoomItem(chatId = 2L, title = "BBC", isPublic = true),
            false,
        ),
        Arguments.of(
            "private meeting",
            ChatRoomItem.MeetingChatRoomItem(chatId = 4L, title = "Weekly sync", isPublic = false),
            true,
        ),
        Arguments.of(
            "public meeting",
            ChatRoomItem.MeetingChatRoomItem(chatId = 4L, title = "Weekly sync", isPublic = true),
            false,
        ),
        Arguments.of(
            "note to self chat",
            ChatRoomItem.NoteToSelfChatRoomItem(chatId = 3L, title = "Note to self"),
            false,
        ),
    )

    private fun provideCallStatuses(): Stream<Arguments> = Stream.of(
        Arguments.of(ChatRoomItemStatus.NotStarted, false),
        Arguments.of(ChatRoomItemStatus.NotJoined, true),
        Arguments.of(ChatRoomItemStatus.Joined, true),
    )

    private companion object {
        const val LAST_TIMESTAMP = 1_700_000_000L
    }
}
