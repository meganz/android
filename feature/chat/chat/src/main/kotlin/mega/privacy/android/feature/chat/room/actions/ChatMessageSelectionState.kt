package mega.privacy.android.feature.chat.room.actions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * Select mode of the chat room message list and the ids of the messages that the user selected.
 *
 * The screen keeps the selection, not a view model, so that it survives a configuration change
 * and process death with [rememberChatMessageSelectionState]. The screen resolves the ids to the
 * messages of the list to get the actions that apply to them.
 *
 * Select mode can be on with no selected message, because the user can start it from the menu
 * of the chat room before selecting a message.
 */
@Stable
class ChatMessageSelectionState(
    initialIsSelectMode: Boolean = false,
    initialSelectedIds: Set<Long> = emptySet(),
) {

    /**
     * True if the message list is in select mode.
     */
    var isSelectMode: Boolean by mutableStateOf(initialIsSelectMode)
        private set

    /**
     * Ids of the messages that the user selected.
     */
    var selectedIds: Set<Long> by mutableStateOf(initialSelectedIds)
        private set

    /**
     * Starts select mode.
     *
     * @param messageId Id of a message to select, or null to start with no selected message.
     */
    fun enableSelectMode(messageId: Long? = null) {
        isSelectMode = true
        if (messageId != null) selectedIds = selectedIds + messageId
    }

    /**
     * Selects the message, or clears its selection if it is selected.
     */
    fun toggleSelection(messageId: Long) {
        selectedIds = if (messageId in selectedIds) {
            selectedIds - messageId
        } else {
            selectedIds + messageId
        }
    }

    /**
     * Stops select mode and clears the selection.
     */
    fun exitSelectMode() {
        isSelectMode = false
        selectedIds = emptySet()
    }

    companion object {

        /**
         * Saves the select mode and the selected ids.
         */
        val Saver: Saver<ChatMessageSelectionState, Any> = listSaver(
            save = { state -> listOf(state.isSelectMode, state.selectedIds.toLongArray()) },
            restore = { saved ->
                ChatMessageSelectionState(
                    initialIsSelectMode = saved[0] as Boolean,
                    initialSelectedIds = (saved[1] as LongArray).toSet(),
                )
            },
        )
    }
}

/**
 * Remembers a [ChatMessageSelectionState] that survives a configuration change and process death.
 */
@Composable
fun rememberChatMessageSelectionState(): ChatMessageSelectionState =
    rememberSaveable(saver = ChatMessageSelectionState.Saver) { ChatMessageSelectionState() }
