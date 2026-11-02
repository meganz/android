package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.annotation.PluralsRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.management.ManagementMessage
import mega.privacy.android.domain.entity.chat.messages.management.PrivateModeSetMessage
import mega.privacy.android.domain.entity.chat.messages.management.RetentionTimeUpdatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ScheduledMeetingUpdatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.TruncateHistoryMessage
import mega.privacy.android.feature.chat.components.message.management.CHAT_MANAGEMENT_MESSAGE_TAG
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class ChatSettingMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun setRow(message: ManagementMessage, ownerName: String? = OWNER) {
        composeRule.setContent {
            ChatSettingMessageRow(
                item = ChatMessageItem.ManagementMessageItem(
                    message = message,
                    reactions = persistentListOf(),
                ),
                ownerName = ownerName,
                privateModeDescription = PRIVATE_MODE_DESCRIPTION,
                scheduledMeetingUpdatedTemplate = SCHEDULED_MEETING_UPDATED_TEMPLATE,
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
    fun `test that the row shows the owner and the private mode description when private mode is set`() {
        setRow(
            PrivateModeSetMessage(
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
        val privateModeText = composeRule.activity.getString(
            sharedR.string.message_set_chat_private,
            OWNER,
        )

        composeRule.onNodeWithText("$privateModeText\n\n$PRIVATE_MODE_DESCRIPTION")
            .assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the number of years when the retention time is several years`() {
        assertRetentionTime(
            retentionTime = 3 * SECONDS_IN_YEAR,
            pluralRes = sharedR.plurals.contact_info_retention_time_years,
            count = 3,
        )
    }

    @Test
    fun `test that the row shows one year when the retention time is one year`() {
        assertRetentionTime(
            retentionTime = SECONDS_IN_YEAR,
            pluralRes = sharedR.plurals.contact_info_retention_time_years,
            count = 1,
        )
    }

    @Test
    fun `test that the row shows the number of months when the retention time is whole months`() {
        assertRetentionTime(
            retentionTime = 2 * SECONDS_IN_MONTH,
            pluralRes = sharedR.plurals.subtitle_properties_manage_chat_label_months,
            count = 2,
        )
    }

    @Test
    fun `test that the row shows the number of weeks when the retention time is whole weeks`() {
        assertRetentionTime(
            retentionTime = 3 * SECONDS_IN_WEEK,
            pluralRes = sharedR.plurals.subtitle_properties_manage_chat_label_weeks,
            count = 3,
        )
    }

    @Test
    fun `test that the row shows the number of days when the retention time is whole days`() {
        assertRetentionTime(
            retentionTime = 2 * SECONDS_IN_DAY,
            pluralRes = sharedR.plurals.label_time_in_days_full,
            count = 2,
        )
    }

    @Test
    fun `test that the row shows the number of hours when the retention time is whole hours`() {
        assertRetentionTime(
            retentionTime = 5 * SECONDS_IN_HOUR,
            pluralRes = sharedR.plurals.subtitle_properties_manage_chat_label_hours,
            count = 5,
        )
    }

    @Test
    fun `test that the row shows the disabled text when the retention time is zero`() {
        setRow(retentionTimeUpdated(0L))

        composeRule.onNodeWithText(sharedR.string.retention_history_disabled, OWNER)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the owner when the scheduled meeting is updated`() {
        setRow(
            ScheduledMeetingUpdatedMessage(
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

        composeRule.onNodeWithText("$OWNER updated the meeting").assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the unknown name when the owner name is not known`() {
        setRow(retentionTimeUpdated(0L), ownerName = null)
        val unknownName = composeRule.activity.getString(
            sharedR.string.chat_last_message_sender_unknown
        )

        composeRule.onNodeWithText(sharedR.string.retention_history_disabled, unknownName)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the row shows nothing when the message type is not supported`() {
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

    private fun assertRetentionTime(retentionTime: Long, @PluralsRes pluralRes: Int, count: Int) {
        setRow(retentionTimeUpdated(retentionTime))
        val duration = composeRule.activity.resources.getQuantityString(pluralRes, count, count)

        composeRule.onNodeWithText(sharedR.string.retention_history_changed_by, OWNER, duration)
            .assertIsDisplayed()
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
        const val OWNER = "Ann"
        const val PRIVATE_MODE_DESCRIPTION = "New participants will not see past messages."
        const val SCHEDULED_MEETING_UPDATED_TEMPLATE = "%1\$s updated the meeting"
        const val SECONDS_IN_HOUR = 60L * 60L
        const val SECONDS_IN_DAY = SECONDS_IN_HOUR * 24L
        const val SECONDS_IN_WEEK = SECONDS_IN_DAY * 7L
        const val SECONDS_IN_MONTH = SECONDS_IN_DAY * 30L
        const val SECONDS_IN_YEAR = SECONDS_IN_DAY * 365L
    }
}
