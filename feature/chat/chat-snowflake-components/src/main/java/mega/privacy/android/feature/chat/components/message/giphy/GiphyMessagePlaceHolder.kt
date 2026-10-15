package mega.privacy.android.feature.chat.components.message.giphy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.indicators.LargeInfiniteSpinnerIndicator
import mega.android.core.ui.preview.BooleanProvider
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.icon.pack.IconPack

/**
 * Placeholder that shows in place of a Giphy message while the GIF is not shown.
 *
 * When [isLoading] is true, the placeholder shows a spinner. When it is false, for example when
 * the GIF does not play automatically, the placeholder shows a GIF icon.
 *
 * @param width Width of the placeholder. It must be the display width of the GIF, so that the
 * message keeps the same size when the GIF shows.
 * @param height Height of the placeholder. It must be the display height of the GIF.
 * @param isLoading True when the GIF loads.
 * @param modifier [Modifier]
 */
@Composable
fun GiphyMessagePlaceHolder(
    width: Dp,
    height: Dp,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = 1.dp,
                color = DSTokens.colors.border.subtle,
                shape = RoundedCornerShape(12.dp),
            )
            .background(color = DSTokens.colors.background.surface2)
            .testTag(GIPHY_MESSAGE_PLACEHOLDER_TAG),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            LargeInfiniteSpinnerIndicator(
                modifier = Modifier.testTag(GIPHY_MESSAGE_PLACEHOLDER_LOADING_TAG),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(color = DSTokens.colors.background.pageBackground, shape = CircleShape)
                    .testTag(GIPHY_MESSAGE_PLACEHOLDER_GIF_ICON_TAG),
                contentAlignment = Alignment.Center,
            ) {
                MegaIcon(
                    imageVector = IconPack.Medium.Thin.Outline.Gif,
                    tint = IconColor.Primary,
                )
            }
        }
    }
}

@CombinedThemePreviews
@Composable
private fun GiphyMessagePlaceHolderPreview(
    @PreviewParameter(BooleanProvider::class) isLoading: Boolean,
) {
    AndroidThemeForPreviews {
        GiphyMessagePlaceHolder(width = 256.dp, height = 200.dp, isLoading = isLoading)
    }
}

/**
 * Test tag for the Giphy message placeholder.
 */
const val GIPHY_MESSAGE_PLACEHOLDER_TAG = "chat_giphy_message_placeholder:placeholder"

/**
 * Test tag for the spinner that shows while the GIF loads.
 */
const val GIPHY_MESSAGE_PLACEHOLDER_LOADING_TAG = "chat_giphy_message_placeholder:loading"

/**
 * Test tag for the GIF icon that shows when the GIF does not load automatically.
 */
const val GIPHY_MESSAGE_PLACEHOLDER_GIF_ICON_TAG = "chat_giphy_message_placeholder:gif_icon"
