package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.ChatMessageTermCode
import mega.privacy.android.domain.entity.chat.messages.management.CallEndedMessage
import mega.privacy.android.domain.entity.chat.messages.management.CallStartedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ManagementMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Screenshot tests for the rows of the chat room messages that the chat creates for a call.
 */
class CallMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CallMessageRowCallStarted() {
        Row(
            message = CallStartedMessage(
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
            ),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CallMessageRowCallEndedWithDuration() {
        Row(message = callEnded(ChatMessageTermCode.ENDED, duration = 3725.seconds))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CallMessageRowGroupCallEndedWithoutDuration() {
        Row(message = callEnded(ChatMessageTermCode.ENDED), isOneToOneChat = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CallMessageRowMissedCall() {
        Row(message = callEnded(ChatMessageTermCode.NO_ANSWER))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CallMessageRowRejectedCall() {
        Row(message = callEnded(ChatMessageTermCode.REJECTED))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CallMessageRowFailedCall() {
        Row(message = callEnded(ChatMessageTermCode.FAILED))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CallMessageRowCancelledCall() {
        Row(message = callEnded(ChatMessageTermCode.CANCELLED, isMine = true))
    }

    @Composable
    private fun Row(message: ManagementMessage, isOneToOneChat: Boolean = true) {
        AndroidThemeForPreviews {
            CallMessageRow(
                item = ChatMessageItem.ManagementMessageItem(
                    message = message,
                    reactions = persistentListOf(),
                ),
                isOneToOneChat = isOneToOneChat,
                texts = CallMessageTexts(
                    callStarted = "Call started",
                    callEndedTemplate = "Call ended. Duration: %1\$s",
                    groupCallEndedTemplate = "Group call ended. Duration: %1\$s",
                    groupCallEnded = "Group call ended",
                    callRejected = "Call was rejected",
                    callNotAnswered = "Call was not answered",
                    callMissed = "Missed call",
                    callFailed = "Call failed",
                    callCancelled = "Call was cancelled",
                    hours = { if (it == 1) "1 hour" else "$it hours" },
                    minutes = { if (it == 1) "1 minute" else "$it minutes" },
                    seconds = { if (it == 1) "1 second" else "$it seconds" },
                ),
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
}
