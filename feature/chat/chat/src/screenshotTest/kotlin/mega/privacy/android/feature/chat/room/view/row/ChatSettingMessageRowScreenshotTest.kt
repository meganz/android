package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.management.ManagementMessage
import mega.privacy.android.domain.entity.chat.messages.management.PrivateModeSetMessage
import mega.privacy.android.domain.entity.chat.messages.management.RetentionTimeUpdatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ScheduledMeetingUpdatedMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem

/**
 * Screenshot tests for the rows of the chat room messages that the chat creates when a user
 * changes a setting of the chat room.
 */
class ChatSettingMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatSettingMessageRowPrivateModeSet() {
        Row(
            message = PrivateModeSetMessage(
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
    fun ChatSettingMessageRowRetentionTimeSeveralYears() {
        Row(message = retentionTimeUpdated(3 * SECONDS_IN_YEAR))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatSettingMessageRowRetentionTimeDisabled() {
        Row(message = retentionTimeUpdated(0L))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatSettingMessageRowScheduledMeetingUpdated() {
        Row(
            message = ScheduledMeetingUpdatedMessage(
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

    @Composable
    private fun Row(message: ManagementMessage) {
        AndroidThemeForPreviews {
            ChatSettingMessageRow(
                item = ChatMessageItem.ManagementMessageItem(
                    message = message,
                    reactions = persistentListOf(),
                ),
                ownerName = "Ann Smith",
                privateModeDescription = "Encryption key rotation is slightly more secure, " +
                        "but does not allow you to create a chat link and new participants " +
                        "will not see past messages.",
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

    private fun retentionTimeUpdated(retentionTime: Long) = RetentionTimeUpdatedMessage(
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
        retentionTime = retentionTime,
    )

    private companion object {
        const val SECONDS_IN_YEAR = 365L * 24L * 60L * 60L
    }
}
