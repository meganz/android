package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.room.model.ChatListItem
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Screenshot tests for the header rows of the chat room message list.
 *
 * The loading placeholder is captured at the first frame of its shimmer animation.
 */
class ChatListHeadersScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageHeaderRowTimeOnlyOther() {
        HeaderRow(item = headerItem(isShownAsMine = false))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageHeaderRowTimeOnlyMine() {
        HeaderRow(item = headerItem(isShownAsMine = true))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageHeaderRowManagementMessage() {
        HeaderRow(item = headerItem(isShownAsMine = false, senderHandle = null))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageHeaderRowDateToday() {
        HeaderRow(item = headerItem(isShownAsMine = false, showsDate = true))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageHeaderRowDateOlder() {
        HeaderRow(
            item = headerItem(isShownAsMine = true, showsDate = true, date = olderDate),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageHeaderRowUnreadAndDate() {
        HeaderRow(
            item = headerItem(isShownAsMine = false, showsDate = true, showsUnreadHeader = true),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FirstMessageHeaderRowChat() {
        FirstHeader(isNoteToSelf = false, subtitle = null)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FirstMessageHeaderRowScheduledMeeting() {
        FirstHeader(isNoteToSelf = false, subtitle = "Every Monday, 10:00 - 11:00")
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FirstMessageHeaderRowNoteToSelf() {
        FirstHeader(isNoteToSelf = true, subtitle = null)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LoadingMessagesHeaderRowPlaceholder() {
        AndroidThemeForPreviews {
            LoadingMessagesHeaderRow()
        }
    }

    @Composable
    private fun HeaderRow(item: ChatListItem.MessageHeaderItem) {
        AndroidThemeForPreviews {
            ChatMessageHeaderRow(
                item = item,
                unreadCount = 5,
                senderName = "Ann Smith",
                zoneId = ZoneOffset.UTC,
                today = today,
            )
        }
    }

    @Composable
    private fun FirstHeader(isNoteToSelf: Boolean, subtitle: String?) {
        AndroidThemeForPreviews {
            FirstMessageHeaderRow(
                isNoteToSelf = isNoteToSelf,
                title = "Book club",
                subtitle = subtitle,
            )
        }
    }

    private fun headerItem(
        isShownAsMine: Boolean,
        senderHandle: Long? = 2L,
        showsDate: Boolean = false,
        showsUnreadHeader: Boolean = false,
        date: LocalDate = today,
    ) = ChatListItem.MessageHeaderItem(
        messageId = 1L,
        timeSent = date.atTime(10, 15).toEpochSecond(ZoneOffset.UTC),
        senderHandle = senderHandle,
        isShownAsMine = isShownAsMine,
        showsDate = showsDate,
        showsUnreadHeader = showsUnreadHeader,
    )

    private val today = LocalDate.of(2026, 10, 27)
    private val olderDate = LocalDate.of(2026, 9, 14)
}
