package mega.privacy.android.feature.chat.room.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot tests for the dialogs of the chat room.
 */
class ChatRoomDialogsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun EndCallForAll() {
        AndroidThemeForPreviews {
            EndCallForAllDialog(
                texts = previewChatRoomDialogTexts(),
                onConfirm = {},
                onDismiss = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun NoContactsToAdd() {
        AndroidThemeForPreviews {
            InviteContactsDialog(
                allContactsAdded = false,
                texts = previewChatRoomDialogTexts(),
                onInvite = {},
                onDismiss = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun JoinAnswerCallDialogWithHold() {
        AndroidThemeForPreviews {
            JoinAnswerCallDialog(
                isGroup = false,
                canHoldOtherCall = true,
                texts = previewChatRoomDialogTexts(),
                onHoldAndAnswer = {},
                onEndAndAnswer = {},
                onDismiss = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ParticipatingInACall() {
        AndroidThemeForPreviews {
            ParticipatingInACallDialog(
                texts = previewChatRoomDialogTexts(),
                onConfirm = {},
                onDismiss = {},
            )
        }
    }
}
