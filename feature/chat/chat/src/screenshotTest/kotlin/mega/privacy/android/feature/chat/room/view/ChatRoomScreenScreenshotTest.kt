package mega.privacy.android.feature.chat.room.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot tests for [ChatRoomScreen]: the app bar of a 1:1 chat room with the presence, the
 * private and muted icons, and the call actions.
 */
class ChatRoomScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRoomScreenOneToOneChat() {
        AndroidThemeForPreviews {
            ChatRoomScreen(
                uiState = previewChatRoomInfoUiState(),
                appBarTexts = previewChatRoomAppBarTexts(),
                onBack = {},
                onMenuOptionClick = {},
            )
        }
    }
}
