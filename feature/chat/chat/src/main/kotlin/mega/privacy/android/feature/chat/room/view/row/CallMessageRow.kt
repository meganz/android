package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.ChatMessageTermCode
import mega.privacy.android.domain.entity.chat.messages.management.CallEndedMessage
import mega.privacy.android.domain.entity.chat.messages.management.CallStartedMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Shows a message that the chat creates for a call: the call started, or the call ended with
 * its duration or the reason why it ended.
 *
 * The row has no avatar and cannot be selected. The row shows nothing for a message that is not
 * a call message.
 *
 * @param item The message of the row.
 * @param isOneToOneChat True if the chat is a one-to-one chat. A group chat or a meeting shows
 * the group call texts.
 * @param texts The texts of the call messages.
 * @param isSelectMode True if the chat room is in select mode.
 * @param callbacks The actions of the row.
 * @param modifier [Modifier]
 */
@Composable
fun CallMessageRow(
    item: ChatMessageItem.ManagementMessageItem,
    isOneToOneChat: Boolean,
    texts: CallMessageTexts,
    isSelectMode: Boolean,
    callbacks: ChatMessageRowCallbacks,
    modifier: Modifier = Modifier,
) {
    val (template, arguments) = when (val message = item.message) {
        is CallStartedMessage -> texts.callStarted to emptyList()
        is CallEndedMessage -> callEndedText(message, isOneToOneChat, texts)
        else -> return
    }
    ManagementMessageRowFrame(
        item = item,
        template = template,
        arguments = arguments,
        isSelectMode = isSelectMode,
        callbacks = callbacks,
        modifier = modifier,
    )
}

/**
 * The texts of [CallMessageRow].
 *
 * A template has a `%1$s` placeholder for the duration of the call.
 *
 * @property callStarted Text for a call that started.
 * @property callEndedTemplate Text for a one-to-one call that ended.
 * @property groupCallEndedTemplate Text for a group call that ended after a duration.
 * @property groupCallEnded Text for a group call that ended without a duration.
 * @property callRejected Text for a call that the other user rejected.
 * @property callNotAnswered Text for a call of the current user that nobody answered.
 * @property callMissed Text for a call of another user that the current user did not answer.
 * @property callFailed Text for a call that failed.
 * @property callCancelled Text for a call that the current user cancelled.
 * @property hours Text for a number of hours of the duration.
 * @property minutes Text for a number of minutes of the duration.
 * @property seconds Text for a number of seconds of the duration.
 */
@Immutable
data class CallMessageTexts(
    val callStarted: String,
    val callEndedTemplate: String,
    val groupCallEndedTemplate: String,
    val groupCallEnded: String,
    val callRejected: String,
    val callNotAnswered: String,
    val callMissed: String,
    val callFailed: String,
    val callCancelled: String,
    val hours: (Int) -> String,
    val minutes: (Int) -> String,
    val seconds: (Int) -> String,
)

private fun callEndedText(
    message: CallEndedMessage,
    isOneToOneChat: Boolean,
    texts: CallMessageTexts,
): Pair<String, List<String>> = when (message.termCode) {
    ChatMessageTermCode.ENDED, ChatMessageTermCode.BY_MODERATOR -> when {
        isOneToOneChat -> texts.callEndedTemplate to
                listOf(durationText(message.duration, texts))

        message.duration.isPositive() -> texts.groupCallEndedTemplate to
                listOf(durationText(message.duration, texts))

        else -> texts.groupCallEnded to emptyList()
    }

    ChatMessageTermCode.REJECTED -> texts.callRejected to emptyList()
    ChatMessageTermCode.NO_ANSWER ->
        (if (message.isMine) texts.callNotAnswered else texts.callMissed) to emptyList()

    ChatMessageTermCode.FAILED -> texts.callFailed to emptyList()
    ChatMessageTermCode.CANCELLED ->
        (if (message.isMine) texts.callCancelled else texts.callMissed) to emptyList()
}

/**
 * Shows each part of [duration] that is not zero, for example "1 hour, 5 seconds". A duration
 * shorter than one second shows "0 seconds", so that a one-to-one call always shows a duration.
 */
private fun durationText(duration: Duration, texts: CallMessageTexts): String =
    duration.toComponents { hours, minutes, seconds, _ ->
        listOfNotNull(
            hours.takeIf { it > 0 }?.let { texts.hours(it.toInt()) },
            minutes.takeIf { it > 0 }?.let { texts.minutes(it) },
            seconds.takeIf { it > 0 || (hours <= 0 && minutes <= 0) }?.let { texts.seconds(it) },
        ).joinToString(separator = ", ")
    }

@CombinedThemePreviews
@Composable
private fun CallMessageRowPreview() {
    AndroidThemeForPreviews {
        CallMessageRow(
            item = ChatMessageItem.ManagementMessageItem(
                message = CallEndedMessage(
                    chatId = 1L,
                    msgId = 2L,
                    time = 0L,
                    isDeletable = false,
                    isEditable = false,
                    isMine = false,
                    userHandle = 3L,
                    reactions = emptyList(),
                    status = ChatMessageStatus.SEEN,
                    content = null,
                    termCode = ChatMessageTermCode.ENDED,
                    duration = 3725.seconds,
                ),
                reactions = persistentListOf(),
            ),
            isOneToOneChat = true,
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
                hours = { "$it hours" },
                minutes = { "$it minutes" },
                seconds = { "$it seconds" },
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
