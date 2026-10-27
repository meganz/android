package mega.privacy.android.feature.chat.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens

/**
 * Outlined bubble that replaces a chat message that the app cannot show.
 *
 * @param errorText Text that tells why the message cannot be shown.
 * @param modifier [Modifier]
 */
@Composable
fun ChatErrorBubble(
    errorText: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .border(1.dp, DSTokens.colors.text.error, RoundedCornerShape(12.dp))
            .testTag(CHAT_ERROR_BUBBLE_TAG),
    ) {
        MegaText(
            text = errorText,
            textColor = TextColor.Error,
            style = AppTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ChatErrorBubblePreview() {
    AndroidThemeForPreviews {
        ChatErrorBubble(errorText = "Message unrecognisable")
    }
}

/**
 * Test tag for the bubble of a chat message that the app cannot show.
 */
const val CHAT_ERROR_BUBBLE_TAG = "chat_error_bubble"
