package mega.privacy.android.feature.chat.components.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.icon.pack.R as IconPackR

/**
 * Header of the chat composer that shows which message the user edits.
 *
 * @param title Title of the header, for example "Edit message"
 * @param content Text of the message that the user edits. Long text shows on one line with an
 * ellipsis.
 * @param onCloseEditing Called when the user taps the close button to stop editing
 * @param modifier [Modifier]
 * @param closeContentDescription Accessibility label of the close button
 */
@Composable
fun ChatEditMessageView(
    title: String,
    content: String,
    onCloseEditing: () -> Unit,
    modifier: Modifier = Modifier,
    closeContentDescription: String? = null,
) {
    Row(modifier = modifier.height(IntrinsicSize.Max)) {
        Spacer(
            modifier = Modifier
                .fillMaxHeight()
                .width(2.dp)
                .background(DSTokens.colors.components.selectionControl),
        )

        Column(
            modifier = Modifier
                .padding(start = 4.dp)
                .weight(1f),
        ) {
            MegaText(
                text = title,
                textColor = TextColor.Accent,
                style = AppTheme.typography.labelLarge,
            )
            MegaText(
                text = content,
                textColor = TextColor.Secondary,
                style = AppTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        MegaIcon(
            painter = painterResource(IconPackR.drawable.ic_x_medium_thin_outline),
            tint = IconColor.Secondary,
            contentDescription = closeContentDescription,
            modifier = Modifier
                .padding(start = 8.dp)
                .size(16.dp)
                .clickable(role = Role.Button, onClick = onCloseEditing)
                .testTag(CHAT_EDIT_MESSAGE_CLOSE_TAG),
        )
    }
}

/**
 * Test tag for the close button of the chat edit message view.
 */
const val CHAT_EDIT_MESSAGE_CLOSE_TAG = "chat_edit_message_view:close"

@CombinedThemePreviews
@Composable
private fun ChatEditMessageViewPreview() {
    AndroidThemeForPreviews {
        ChatEditMessageView(
            title = "Edit message",
            content = "This is a message",
            onCloseEditing = {},
        )
    }
}
