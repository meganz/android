package mega.privacy.android.app.presentation.meeting.chat.view.message.link

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import mega.privacy.android.app.presentation.meeting.chat.view.message.normal.ChatMessageTextViewModel
import mega.privacy.android.domain.entity.chat.messages.normal.TextLinkMessage
import mega.privacy.android.shared.original.core.ui.controls.chat.messages.ChatBubble
import mega.privacy.android.shared.original.core.ui.controls.chat.messages.MessageText

/**
 * Chat links message view
 *
 * @param message
 * @param modifier
 * @param linkViews
 * @param onLinkClicked Invoked with the clicked link. Returns the link if `MessageText` must
 * open it as a URI, or null if the callback already opened the link in the app.
 */
@Composable
fun ChatLinksMessageView(
    message: TextLinkMessage,
    linkViews: @Composable () -> Unit,
    interactionEnabled: Boolean,
    onLinkClicked: (String) -> String?,
    modifier: Modifier = Modifier,
    onLongClick: () -> Unit = {},
    viewModel: ChatMessageTextViewModel = hiltViewModel(),
) {
    with(message) {
        var links by rememberSaveable { mutableStateOf(emptyList<String>()) }
        LaunchedEffect(Unit) {
            links = viewModel.getLinks(content)
        }

        ChatBubble(
            isMe = isMine,
            modifier = modifier,
            subContent = linkViews,
            content = {
                MessageText(
                    message = content,
                    isEdited = isEdited,
                    links = links,
                    interactionEnabled = interactionEnabled,
                    onLinkClicked = onLinkClicked,
                    onLongClick = onLongClick,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            },
        )
    }
}
