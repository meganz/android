package mega.privacy.android.feature.chat.room.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.surface.BoxSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.room.composer.model.ChatComposerUiState
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState

/**
 * Screenshot tests for [ChatRoomBottomBar]: the composer with the participants that type, and
 * the Join button of a chat room that the user previews.
 *
 * The expanded composer and the progress of the Join button are not covered: the expanded state
 * is private to the composer, and the progress indicator animates. The bottom bar shows on the
 * page background, because the scaffold of the chat room paints it behind the bottom bar.
 */
class ChatRoomBottomBarScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRoomBottomBarComposerWithUsersTyping() {
        BottomBar(
            infoUiState = previewChatRoomInfoUiState(isGroup = true),
            composerUiState = previewChatComposerUiState(
                usersTyping = persistentListOf("Bob", "Carol"),
            ),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRoomBottomBarJoin() {
        val state = previewChatRoomInfoUiState(isGroup = true)
        BottomBar(
            infoUiState = state.copy(
                chatRoom = state.chatRoom.copy(isPublic = true, isPreview = true),
            ),
            composerUiState = previewChatComposerUiState(canWrite = false),
        )
    }

    @Composable
    private fun BottomBar(
        infoUiState: ChatRoomInfoUiState,
        composerUiState: ChatComposerUiState,
    ) {
        AndroidThemeForPreviews {
            BoxSurface(surfaceColor = SurfaceColor.PageBackground) {
                ChatRoomBottomBar(
                    infoUiState = infoUiState,
                    composerUiState = composerUiState,
                    texts = previewChatRoomBottomBarTexts(),
                    onSendText = {},
                    onUserTyping = {},
                    onCloseEditing = {},
                    onSaveDraft = {},
                    onTextToApplyEventConsumed = {},
                    onVoiceClipEvent = {},
                    onAttachmentClick = {},
                    onJoin = {},
                    onTransferEvent = {},
                    onTransferEventConsumed = {},
                    onMessageCannotBeEditedEventConsumed = {},
                )
            }
        }
    }
}
