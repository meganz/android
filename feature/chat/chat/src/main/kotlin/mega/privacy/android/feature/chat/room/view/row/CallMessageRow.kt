package mega.privacy.android.feature.chat.room.view.row

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.ChatMessageTermCode
import mega.privacy.android.domain.entity.chat.messages.management.CallEndedMessage
import mega.privacy.android.domain.entity.chat.messages.management.CallStartedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ManagementMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.icon.pack.IconPack
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Shows a message that the chat creates for a call: the call started, or the call ended with
 * its duration or the reason why it ended. An icon before the text shows the outcome of the call.
 *
 * The row has no avatar and cannot be selected. The row shows nothing for a message that is not
 * a call message.
 *
 * @param item The message of the row.
 * @param isOneToOneChat True if the chat is a one-to-one chat. A group chat or a meeting shows
 * the group call texts.
 * @param isSelectMode True if the chat room is in select mode.
 * @param callbacks The actions of the row.
 * @param modifier [Modifier]
 */
@Composable
fun CallMessageRow(
    item: ChatMessageItem.ManagementMessageItem,
    isOneToOneChat: Boolean,
    isSelectMode: Boolean,
    callbacks: ChatMessageRowCallbacks,
    modifier: Modifier = Modifier,
) {
    val content = callMessageContent(item.message, isOneToOneChat) ?: return
    ManagementMessageRowFrame(
        item = item,
        template = stringResource(content.templateRes),
        arguments = listOfNotNull(content.duration?.let { durationText(it) }),
        isSelectMode = isSelectMode,
        callbacks = callbacks,
        modifier = modifier,
        icon = content.icon,
    )
}

/**
 * The text and the icon of a call message.
 *
 * @property templateRes The text, with a `%1$s` placeholder for the duration when [duration] is
 * not null.
 * @property duration The duration of the call, if the text shows it.
 * @property icon The icon of the outcome of the call.
 */
internal data class CallMessageContent(
    @StringRes val templateRes: Int,
    val duration: Duration?,
    val icon: ImageVector,
)

/**
 * Returns the text and the icon of [message], or null if [message] is not a call message.
 *
 * A call of another user that the current user did not answer or that the other user cancelled
 * shows the missed call text, so it also shows the missed call icon.
 */
internal fun callMessageContent(
    message: ManagementMessage,
    isOneToOneChat: Boolean,
): CallMessageContent? = when (message) {
    is CallStartedMessage -> CallMessageContent(
        templateRes = sharedR.string.call_started_messages,
        duration = null,
        icon = IconPack.Medium.Thin.Outline.Phone01,
    )

    is CallEndedMessage -> callEndedContent(message, isOneToOneChat)
    else -> null
}

private fun callEndedContent(
    message: CallEndedMessage,
    isOneToOneChat: Boolean,
): CallMessageContent {
    val icons = IconPack.Medium.Thin.Outline
    return when (message.termCode) {
        ChatMessageTermCode.ENDED, ChatMessageTermCode.BY_MODERATOR -> when {
            isOneToOneChat -> CallMessageContent(
                templateRes = sharedR.string.non_format_call_ended_message,
                duration = message.duration,
                icon = icons.Phone02,
            )

            message.duration.isPositive() -> CallMessageContent(
                templateRes = sharedR.string.non_format_group_call_ended_message,
                duration = message.duration,
                icon = icons.Phone02,
            )

            else -> CallMessageContent(
                sharedR.string.non_format_group_call_ended_no_duration_message,
                null,
                icons.Phone02,
            )
        }

        ChatMessageTermCode.REJECTED -> CallMessageContent(
            sharedR.string.non_format_call_rejected_messages,
            null,
            icons.PhoneSlashCircle,
        )

        ChatMessageTermCode.NO_ANSWER -> if (message.isMine) {
            CallMessageContent(
                sharedR.string.non_format_call_not_answered_messages,
                null,
                icons.PhoneMissed,
            )
        } else {
            CallMessageContent(
                sharedR.string.non_format_call_missed_messages,
                null,
                icons.PhoneMissed,
            )
        }

        ChatMessageTermCode.FAILED ->
            CallMessageContent(sharedR.string.non_format_call_failed_messages, null, icons.PhoneX)

        ChatMessageTermCode.CANCELLED -> if (message.isMine) {
            CallMessageContent(
                sharedR.string.non_format_call_cancelled_messages,
                null,
                icons.PhoneOff,
            )
        } else {
            CallMessageContent(
                sharedR.string.non_format_call_missed_messages,
                null,
                icons.PhoneMissed,
            )
        }
    }
}

/**
 * Shows each part of [duration] that is not zero, for example "1 hour, 5 seconds". A duration
 * shorter than one second shows "0 seconds", so that a one-to-one call always shows a duration.
 */
@Composable
private fun durationText(duration: Duration): String =
    duration.toComponents { hours, minutes, seconds, _ ->
        listOfNotNull(
            hours.takeIf { it > 0 }?.toInt()?.let {
                pluralStringResource(
                    sharedR.plurals.non_format_plural_call_ended_messages_hours,
                    it,
                    it,
                )
            },
            minutes.takeIf { it > 0 }?.let {
                pluralStringResource(
                    sharedR.plurals.non_format_plural_call_ended_messages_minutes,
                    it,
                    it,
                )
            },
            seconds.takeIf { it > 0 || (hours <= 0 && minutes <= 0) }?.let {
                pluralStringResource(
                    sharedR.plurals.non_format_plural_call_ended_messages_seconds,
                    it,
                    it,
                )
            },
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
