package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.management.PrivateModeSetMessage
import mega.privacy.android.domain.entity.chat.messages.management.RetentionTimeUpdatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ScheduledMeetingUpdatedMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Shows a message that the chat creates when a user changes a setting of the chat room: the
 * user turned on private mode, changed the message clearing time, or updated the scheduled
 * meeting.
 *
 * The row has no avatar and cannot be selected. The row shows nothing for a message type that
 * it does not support.
 *
 * @param item The message of the row.
 * @param ownerName The full name of the user who changed the setting, that is the sender of the
 * message. Null if the name is not known.
 * @param privateModeDescription Text that tells what private mode changes. The row shows it
 * below the private mode message.
 * @param scheduledMeetingUpdatedTemplate Text for an update of the scheduled meeting, with a
 * `%1$s` placeholder for the name of the user who updated it.
 * @param isSelectMode True if the chat room is in select mode.
 * @param callbacks The actions of the row.
 * @param modifier [Modifier]
 */
@Composable
fun ChatSettingMessageRow(
    item: ChatMessageItem.ManagementMessageItem,
    ownerName: String?,
    privateModeDescription: String,
    scheduledMeetingUpdatedTemplate: String,
    isSelectMode: Boolean,
    callbacks: ChatMessageRowCallbacks,
    modifier: Modifier = Modifier,
) {
    val owner = ownerName ?: stringResource(sharedR.string.chat_last_message_sender_unknown)
    val (template, arguments) = when (val message = item.message) {
        is PrivateModeSetMessage ->
            "${stringResource(sharedR.string.message_set_chat_private)}\n\n%2\$s" to
                    listOf(owner, privateModeDescription)

        is RetentionTimeUpdatedMessage -> retentionTimeText(message.retentionTime)?.let {
            stringResource(sharedR.string.retention_history_changed_by) to listOf(owner, it)
        } ?: (stringResource(sharedR.string.retention_history_disabled) to listOf(owner))

        is ScheduledMeetingUpdatedMessage -> scheduledMeetingUpdatedTemplate to listOf(owner)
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
 * The retention time in the largest unit that divides it exactly, for example "2 years" or
 * "3 weeks". A month has 30 days and a year has 365 days, the same as in the retention time
 * picker. Null if the retention time is off (zero) or no unit divides it.
 */
@Composable
private fun retentionTimeText(retentionTimeInSeconds: Long): String? {
    val (pluralRes, count) = when {
        retentionTimeInSeconds <= 0L -> return null
        retentionTimeInSeconds % SECONDS_IN_YEAR == 0L ->
            sharedR.plurals.contact_info_retention_time_years to
                    retentionTimeInSeconds / SECONDS_IN_YEAR

        retentionTimeInSeconds % SECONDS_IN_MONTH == 0L ->
            sharedR.plurals.subtitle_properties_manage_chat_label_months to
                    retentionTimeInSeconds / SECONDS_IN_MONTH

        retentionTimeInSeconds % SECONDS_IN_WEEK == 0L ->
            sharedR.plurals.subtitle_properties_manage_chat_label_weeks to
                    retentionTimeInSeconds / SECONDS_IN_WEEK

        retentionTimeInSeconds % SECONDS_IN_DAY == 0L ->
            sharedR.plurals.label_time_in_days_full to retentionTimeInSeconds / SECONDS_IN_DAY

        retentionTimeInSeconds % SECONDS_IN_HOUR == 0L ->
            sharedR.plurals.subtitle_properties_manage_chat_label_hours to
                    retentionTimeInSeconds / SECONDS_IN_HOUR

        else -> return null
    }
    return pluralStringResource(pluralRes, count.toInt(), count.toInt())
}

@CombinedThemePreviews
@Composable
private fun ChatSettingMessageRowPreview() {
    AndroidThemeForPreviews {
        ChatSettingMessageRow(
            item = ChatMessageItem.ManagementMessageItem(
                message = RetentionTimeUpdatedMessage(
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
                    retentionTime = 2 * SECONDS_IN_YEAR,
                ),
                reactions = persistentListOf(),
            ),
            ownerName = "Ann",
            privateModeDescription = "New participants will not see past messages.",
            scheduledMeetingUpdatedTemplate = "%1\$s updated the meeting",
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

private const val SECONDS_IN_HOUR = 60L * 60L
private const val SECONDS_IN_DAY = SECONDS_IN_HOUR * 24L
private const val SECONDS_IN_WEEK = SECONDS_IN_DAY * 7L
private const val SECONDS_IN_MONTH = SECONDS_IN_DAY * 30L
private const val SECONDS_IN_YEAR = SECONDS_IN_DAY * 365L
