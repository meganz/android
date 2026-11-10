package mega.privacy.android.app.presentation.imagepreview

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.app.presentation.imagepreview.fetcher.ChatImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewMenuSource
import mega.privacy.android.navigation.contract.transparent.transparentMetadata
import mega.privacy.android.navigation.destination.LegacyChatImageViewerNavKey

/**
 * Opens the image viewer on the images of a chat, with the same source and options as the legacy
 * chat screens.
 *
 * @param removeDestination Removes this destination after the viewer starts.
 */
fun EntryProviderScope<NavKey>.legacyChatImageViewerScreen(
    removeDestination: () -> Unit,
) {
    entry<LegacyChatImageViewerNavKey>(
        metadata = transparentMetadata()
    ) { key ->
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            context.startActivity(
                ImagePreviewActivity.createSecondaryIntent(
                    context = context,
                    imageSource = ImagePreviewFetcherSource.CHAT,
                    menuOptionsSource = ImagePreviewMenuSource.CHAT,
                    anchorImageNodeId = key.nodeHandle,
                    params = mapOf(
                        ChatImageNodeFetcher.CHAT_ROOM_ID to key.chatId,
                        ChatImageNodeFetcher.MESSAGE_IDS to key.messageIds.toLongArray(),
                    ),
                )
            )
            removeDestination()
        }
    }
}
