package mega.privacy.android.feature.chat.room.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState

/**
 * Screenshot tests for [ChatRoomScreen]: the app bar of a 1:1 chat room with the presence, the
 * private and muted icons, and the call actions, and the call buttons and the return-to-call
 * banner.
 */
class ChatRoomScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRoomScreenOneToOneChat() {
        ChatRoomScreenForTest(previewChatRoomInfoUiState())
    }

    /**
     * The call of the chat room is on hold while the user is in the call of another chat room.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRoomScreenCallOnHold() {
        ChatRoomScreenForTest(
            previewChatRoomInfoUiState(isGroup = true).copy(
                callInThisChat = ChatCall(
                    chatId = 1L,
                    callId = 11L,
                    status = ChatCallStatus.InProgress,
                    isOnHold = true,
                ),
                callsInOtherChats = persistentListOf(
                    ChatCall(chatId = 2L, callId = 12L, status = ChatCallStatus.InProgress)
                ),
            )
        )
    }

    /**
     * A meeting previewed from a chat link, with a call that the user can join.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRoomScreenPreviewedMeetingWithCall() {
        val state = previewChatRoomInfoUiState(isGroup = true, isNotificationMuted = false)
        ChatRoomScreenForTest(
            state.copy(
                chatRoom = state.chatRoom.copy(
                    isPreview = true,
                    isMeeting = true,
                    isPublic = true,
                    ownPrivilege = ChatRoomPermission.ReadOnly,
                ),
                menuOptions = persistentListOf(),
                isScheduledMeetingPending = true,
                callInThisChat = ChatCall(
                    chatId = 1L,
                    callId = 11L,
                    status = ChatCallStatus.UserNoPresent,
                ),
            )
        )
    }

    /**
     * A meeting while offline with Offline Mode on: the no connection prompt above the app bar,
     * the participants subtitle instead of the reconnecting subtitle, and no start meeting button.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRoomScreenOfflineMeeting() {
        val state = previewChatRoomInfoUiState(isGroup = true, isOfflineMode = true)
        ChatRoomScreenForTest(
            state.copy(
                chatRoom = state.chatRoom.copy(isMeeting = true),
                isScheduledMeetingPending = true,
            )
        )
    }

    @Composable
    private fun ChatRoomScreenForTest(uiState: ChatRoomInfoUiState) {
        AndroidThemeForPreviews {
            ChatRoomScreen(
                uiState = uiState,
                appBarTexts = previewChatRoomAppBarTexts(),
                callTexts = previewChatRoomCallTexts(),
                onBack = {},
                onMenuOptionClick = {},
                onCallAction = {},
            )
        }
    }
}
