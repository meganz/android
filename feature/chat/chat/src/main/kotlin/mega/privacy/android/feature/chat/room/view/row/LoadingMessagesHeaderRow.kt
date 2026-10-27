package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mega.android.core.ui.modifiers.shimmerEffect
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Shows placeholder message bubbles while the chat room loads the first page of messages.
 *
 * @param modifier [Modifier]
 */
@Composable
fun LoadingMessagesHeaderRow(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag(LOADING_MESSAGES_HEADER_ROW_TAG),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        placeholderBubbles.forEach { bubble ->
            Box(
                modifier = Modifier
                    .align(if (bubble.isMine) Alignment.End else Alignment.Start)
                    .padding(start = if (bubble.isMine) 0.dp else avatarPlace)
                    .size(width = bubble.width, height = bubble.height)
                    .shimmerEffect(shape = RoundedCornerShape(12.dp)),
            )
        }
    }
}

private data class PlaceholderBubble(
    val isMine: Boolean,
    val width: Dp,
    val height: Dp,
)

/**
 * Width of the place of the sender avatar before a placeholder bubble of another user, so that
 * the placeholders align with the message bubbles.
 */
private val avatarPlace = 32.dp

private val placeholderBubbles = listOf(
    PlaceholderBubble(isMine = false, width = 200.dp, height = 40.dp),
    PlaceholderBubble(isMine = false, width = 136.dp, height = 40.dp),
    PlaceholderBubble(isMine = true, width = 232.dp, height = 64.dp),
    PlaceholderBubble(isMine = false, width = 168.dp, height = 40.dp),
    PlaceholderBubble(isMine = true, width = 120.dp, height = 40.dp),
    PlaceholderBubble(isMine = true, width = 200.dp, height = 88.dp),
    PlaceholderBubble(isMine = false, width = 232.dp, height = 64.dp),
    PlaceholderBubble(isMine = true, width = 152.dp, height = 40.dp),
)

@CombinedThemePreviews
@Composable
private fun LoadingMessagesHeaderRowPreview() {
    AndroidThemeForPreviews {
        LoadingMessagesHeaderRow()
    }
}

/**
 * Test tag for the placeholder that shows while the chat room loads the messages.
 */
const val LOADING_MESSAGES_HEADER_ROW_TAG = "loading_messages_header_row"
