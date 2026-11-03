package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.ChatMessageTermCode
import mega.privacy.android.domain.entity.chat.messages.management.CallEndedMessage
import mega.privacy.android.domain.entity.chat.messages.management.CallStartedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ManagementMessage
import mega.privacy.android.domain.entity.chat.messages.management.TruncateHistoryMessage
import mega.privacy.android.feature.chat.components.message.management.CHAT_MANAGEMENT_MESSAGE_ICON_TAG
import mega.privacy.android.feature.chat.components.message.management.CHAT_MANAGEMENT_MESSAGE_TAG
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.icon.pack.IconPack
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class CallMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun setRow(message: ManagementMessage, isOneToOneChat: Boolean = true) {
        composeRule.setContent {
            CallMessageRow(
                item = ChatMessageItem.ManagementMessageItem(
                    message = message,
                    reactions = persistentListOf(),
                ),
                isOneToOneChat = isOneToOneChat,
                texts = texts,
                isSelectMode = false,
                callbacks = ChatMessageRowCallbacks(
                    onLongClick = {},
                    onSelectionChanged = { _, _ -> },
                    onForwardClick = {},
                    onNotSentClick = {},
                    onReactionClick = { _, _ -> },
                    onReactionLongClick = { _, _ -> },
                    onMoreReactionsClick = {},
                ),
            )
        }
    }

    @Test
    fun `test that the row shows the call started text when a call starts`() {
        setRow(
            CallStartedMessage(
                chatId = 1L,
                msgId = 2L,
                time = 0L,
                isDeletable = false,
                isEditable = false,
                isMine = false,
                userHandle = 1L,
                reactions = emptyList(),
                status = ChatMessageStatus.SEEN,
                content = null,
            )
        )

        composeRule.onNodeWithText("Call started").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows every part of the duration when a one-to-one call ends`() {
        setRow(callEnded(ChatMessageTermCode.ENDED, duration = 1.hours + 2.minutes + 3.seconds))

        composeRule.onNodeWithText("Call ended after 1 h, 2 min, 3 s").assertIsDisplayed()
    }

    @Test
    fun `test that the row does not show the parts of the duration that are zero when a call ends`() {
        setRow(callEnded(ChatMessageTermCode.ENDED, duration = 1.hours + 3.seconds))

        composeRule.onNodeWithText("Call ended after 1 h, 3 s").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows zero seconds when a one-to-one call ends without a duration`() {
        setRow(callEnded(ChatMessageTermCode.ENDED, duration = Duration.ZERO))

        composeRule.onNodeWithText("Call ended after 0 s").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the group duration text when a moderator ends a group call`() {
        setRow(
            callEnded(ChatMessageTermCode.BY_MODERATOR, duration = 5.minutes),
            isOneToOneChat = false,
        )

        composeRule.onNodeWithText("Group call ended after 5 min").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the group call ended text when a group call ends without a duration`() {
        setRow(callEnded(ChatMessageTermCode.ENDED, duration = Duration.ZERO), isOneToOneChat = false)

        composeRule.onNodeWithText("Group call ended").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the rejected text when the call is rejected`() {
        setRow(callEnded(ChatMessageTermCode.REJECTED))

        composeRule.onNodeWithText("Call was rejected").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the not answered text when nobody answers a call of the current user`() {
        setRow(callEnded(ChatMessageTermCode.NO_ANSWER, isMine = true))

        composeRule.onNodeWithText("Call was not answered").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the missed text when the current user does not answer a call`() {
        setRow(callEnded(ChatMessageTermCode.NO_ANSWER, isMine = false))

        composeRule.onNodeWithText("Missed call").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the failed text when the call fails`() {
        setRow(callEnded(ChatMessageTermCode.FAILED))

        composeRule.onNodeWithText("Call failed").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the cancelled text when the current user cancels the call`() {
        setRow(callEnded(ChatMessageTermCode.CANCELLED, isMine = true))

        composeRule.onNodeWithText("Call was cancelled").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the missed text when another user cancels the call`() {
        setRow(callEnded(ChatMessageTermCode.CANCELLED, isMine = false))

        composeRule.onNodeWithText("Missed call").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows nothing when the message is not a call message`() {
        setRow(
            TruncateHistoryMessage(
                chatId = 1L,
                msgId = 2L,
                time = 0L,
                isDeletable = false,
                isEditable = false,
                isMine = false,
                userHandle = 1L,
                reactions = emptyList(),
                status = ChatMessageStatus.SEEN,
                content = null,
            )
        )

        composeRule.onNodeWithTag(CHAT_MANAGEMENT_MESSAGE_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the row shows the outcome icon when the message is a call message`() {
        setRow(callEnded(ChatMessageTermCode.ENDED, duration = 5.seconds))

        composeRule.onNodeWithTag(CHAT_MANAGEMENT_MESSAGE_ICON_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that callMessageContent returns the phone icon when a call starts`() {
        val message = CallStartedMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = false,
            isEditable = false,
            isMine = false,
            userHandle = 1L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = null,
        )

        assertThat(iconOf(message)).isEqualTo(IconPack.Medium.Thin.Outline.Phone01)
    }

    @Test
    fun `test that callMessageContent returns the ended icon when a call ends`() {
        assertThat(iconOf(callEnded(ChatMessageTermCode.ENDED, duration = 5.seconds)))
            .isEqualTo(IconPack.Medium.Thin.Outline.Phone02)
    }

    @Test
    fun `test that callMessageContent returns the ended icon when a group call ends without a duration`() {
        assertThat(iconOf(callEnded(ChatMessageTermCode.BY_MODERATOR), isOneToOneChat = false))
            .isEqualTo(IconPack.Medium.Thin.Outline.Phone02)
    }

    @Test
    fun `test that callMessageContent returns the rejected icon when the call is rejected`() {
        assertThat(iconOf(callEnded(ChatMessageTermCode.REJECTED)))
            .isEqualTo(IconPack.Medium.Thin.Outline.PhoneSlashCircle)
    }

    @Test
    fun `test that callMessageContent returns the missed icon when nobody answers a call of the current user`() {
        assertThat(iconOf(callEnded(ChatMessageTermCode.NO_ANSWER, isMine = true)))
            .isEqualTo(IconPack.Medium.Thin.Outline.PhoneMissed)
    }

    @Test
    fun `test that callMessageContent returns the missed icon when the current user does not answer a call`() {
        assertThat(iconOf(callEnded(ChatMessageTermCode.NO_ANSWER, isMine = false)))
            .isEqualTo(IconPack.Medium.Thin.Outline.PhoneMissed)
    }

    @Test
    fun `test that callMessageContent returns the failed icon when the call fails`() {
        assertThat(iconOf(callEnded(ChatMessageTermCode.FAILED)))
            .isEqualTo(IconPack.Medium.Thin.Outline.PhoneX)
    }

    @Test
    fun `test that callMessageContent returns the cancelled icon when the current user cancels the call`() {
        assertThat(iconOf(callEnded(ChatMessageTermCode.CANCELLED, isMine = true)))
            .isEqualTo(IconPack.Medium.Thin.Outline.PhoneOff)
    }

    @Test
    fun `test that callMessageContent returns the missed icon when another user cancels the call`() {
        assertThat(iconOf(callEnded(ChatMessageTermCode.CANCELLED, isMine = false)))
            .isEqualTo(IconPack.Medium.Thin.Outline.PhoneMissed)
    }

    private fun iconOf(message: ManagementMessage, isOneToOneChat: Boolean = true): ImageVector? =
        callMessageContent(message, isOneToOneChat, texts)?.icon

    private fun callEnded(
        termCode: ChatMessageTermCode,
        duration: Duration = Duration.ZERO,
        isMine: Boolean = false,
    ) = CallEndedMessage(
        chatId = 1L,
        msgId = 2L,
        time = 0L,
        isDeletable = false,
        isEditable = false,
        isMine = isMine,
        userHandle = 1L,
        reactions = emptyList(),
        status = ChatMessageStatus.SEEN,
        content = null,
        termCode = termCode,
        duration = duration,
    )

    private val texts = CallMessageTexts(
        callStarted = "Call started",
        callEndedTemplate = "Call ended after %1\$s",
        groupCallEndedTemplate = "Group call ended after %1\$s",
        groupCallEnded = "Group call ended",
        callRejected = "Call was rejected",
        callNotAnswered = "Call was not answered",
        callMissed = "Missed call",
        callFailed = "Call failed",
        callCancelled = "Call was cancelled",
        hours = { "$it h" },
        minutes = { "$it min" },
        seconds = { "$it s" },
    )
}
