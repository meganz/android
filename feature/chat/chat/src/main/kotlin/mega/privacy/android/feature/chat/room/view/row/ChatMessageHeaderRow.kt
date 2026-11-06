package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.components.ChatUnreadMessageView
import mega.privacy.android.feature.chat.components.DateHeader
import mega.privacy.android.feature.chat.components.TimeHeader
import mega.privacy.android.feature.chat.room.model.ChatListItem
import mega.privacy.android.shared.resources.R as sharedR
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * Shows the headers above the first message of a block: from top to bottom the unread messages
 * header, the date separator and the time separator.
 *
 * @param item The headers to show.
 * @param unreadCount Number of unread messages to show in the unread messages header. The row
 * shows the header only when [ChatListItem.MessageHeaderItem.showsUnreadHeader] is true.
 * @param senderName Name of the user who sent the message, or null to show only the time. The
 * time separator does not show the name of the current user, so the row ignores it when
 * [ChatListItem.MessageHeaderItem.isShownAsMine] is true. The caller must give null in a chat
 * with one other participant, because the name of that participant is the chat title.
 * @param modifier [Modifier]
 * @param zoneId Time zone of the date and the time.
 * @param today The current date in [zoneId].
 */
@Composable
fun ChatMessageHeaderRow(
    item: ChatListItem.MessageHeaderItem,
    unreadCount: Int,
    senderName: String?,
    modifier: Modifier = Modifier,
    zoneId: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zoneId),
) {
    val todayText = stringResource(sharedR.string.label_today)
    val yesterdayText = stringResource(sharedR.string.label_yesterday)
    val locale = Locale.getDefault()
    val dateText = remember(item.timeSent, todayText, yesterdayText, zoneId, today, locale) {
        formatChatDate(
            timeInSeconds = item.timeSent,
            todayText = todayText,
            yesterdayText = yesterdayText,
            today = today,
            zoneId = zoneId,
            locale = locale,
        )
    }
    val timeText = remember(item.timeSent, zoneId, locale) {
        formatChatTime(timeInSeconds = item.timeSent, zoneId = zoneId, locale = locale)
    }
    Column(modifier = modifier.fillMaxWidth()) {
        if (item.showsUnreadHeader) {
            ChatUnreadMessageView(
                content = pluralStringResource(
                    sharedR.plurals.number_unread_messages,
                    unreadCount,
                    unreadCount,
                ),
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        if (item.showsDate) {
            DateHeader(dateString = dateText)
        }
        TimeHeader(
            timeString = timeText,
            displayAsMine = item.isShownAsMine,
            userName = senderName.takeUnless { item.isShownAsMine || item.senderHandle == null },
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ChatMessageHeaderRowPreview() {
    AndroidThemeForPreviews {
        ChatMessageHeaderRow(
            item = ChatListItem.MessageHeaderItem(
                messageId = 1L,
                timeSent = 1_700_000_000L,
                senderHandle = 2L,
                isShownAsMine = false,
                showsDate = true,
                showsUnreadHeader = true,
            ),
            unreadCount = 5,
            senderName = "Ann",
        )
    }
}
