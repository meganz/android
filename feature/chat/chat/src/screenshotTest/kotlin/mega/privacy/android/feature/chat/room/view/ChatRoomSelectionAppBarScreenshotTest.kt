package mega.privacy.android.feature.chat.room.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.room.actions.model.MessageAction

/**
 * Screenshot tests for [ChatRoomSelectionAppBar]: the selected count with more actions than the
 * app bar shows as icons, so that the overflow button shows.
 */
class ChatRoomSelectionAppBarScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRoomSelectionAppBarWithOverflow() {
        AndroidThemeForPreviews {
            ChatRoomSelectionAppBar(
                selectedCount = 2,
                actions = persistentListOf(
                    MessageAction.Copy,
                    MessageAction.Forward,
                    MessageAction.Share,
                    MessageAction.Import,
                    MessageAction.SaveToDevice,
                    MessageAction.Delete,
                ),
                texts = previewChatMessageActionTexts(),
                onActionClick = {},
                onClose = {},
            )
        }
    }
}
