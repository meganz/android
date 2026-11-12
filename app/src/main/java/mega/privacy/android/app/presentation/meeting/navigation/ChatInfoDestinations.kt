package mega.privacy.android.app.presentation.meeting.navigation

import android.content.Intent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.app.main.megachat.GroupChatInfoActivity
import mega.privacy.android.app.presentation.meeting.ChatInfoActivity
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.navigation.contract.transparent.transparentMetadata
import mega.privacy.android.navigation.destination.ChatInfoNavKey
import mega.privacy.android.navigation.destination.ChatNavKey
import mega.privacy.android.navigation.destination.GroupChatInfoNavKey

/**
 * Launches the legacy [GroupChatInfoActivity] for [GroupChatInfoNavKey] and pops the entry.
 *
 * @param removeDestination Removes this destination after the activity starts.
 */
fun EntryProviderScope<NavKey>.groupChatInfoDestination(removeDestination: () -> Unit) {
    entry<GroupChatInfoNavKey>(
        metadata = transparentMetadata()
    ) { key ->
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            context.startActivity(
                Intent(context, GroupChatInfoActivity::class.java).apply {
                    putExtra(Constants.HANDLE, key.chatId)
                }
            )
            removeDestination()
        }
    }
}

/**
 * Launches the legacy [ChatInfoActivity] for [ChatInfoNavKey] and pops the entry.
 *
 * @param removeDestination Removes this destination after the activity starts.
 */
fun EntryProviderScope<NavKey>.chatInfoDestination(removeDestination: () -> Unit) {
    entry<ChatInfoNavKey>(
        metadata = transparentMetadata()
    ) { key ->
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            context.startActivity(
                Intent(context, ChatInfoActivity::class.java).apply {
                    putExtra(ChatNavKey.LEGACY_CHAT_ID, key.chatId)
                    key.scheduledMeetingId?.let { putExtra(Constants.SCHEDULED_MEETING_ID, it) }
                }
            )
            removeDestination()
        }
    }
}
