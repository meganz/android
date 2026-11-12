package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.TextOnlyButtonM3
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.feature.chat.components.ChatBubble
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Asks the user to enable link previews for the links that the user sends. It shows below the
 * text of the last message that the user sent with a link.
 *
 * The never button asks for a confirmation first. A "no" in the confirmation has the same result
 * as [onNotNowClick].
 *
 * @param showsNeverButton True to show the never button. The app shows it after the user selected
 * the not now button a number of times.
 * @param onAlwaysAllowClick Invoked when the user enables link previews.
 * @param onNotNowClick Invoked when the user asks to be asked again later.
 * @param onNeverClick Invoked when the user confirms that link previews stay disabled.
 * @param modifier [Modifier]
 * @param initialShowsNeverConfirmation True to show the confirmation of the never button when the
 * prompt first shows, so that previews and screenshot tests can render the confirmation.
 */
@Composable
fun EnableRichLinkPrompt(
    showsNeverButton: Boolean,
    onAlwaysAllowClick: () -> Unit,
    onNotNowClick: () -> Unit,
    onNeverClick: () -> Unit,
    modifier: Modifier = Modifier,
    initialShowsNeverConfirmation: Boolean = false,
) {
    var showsNeverConfirmation by rememberSaveable {
        mutableStateOf(initialShowsNeverConfirmation)
    }
    Column(
        modifier = modifier.padding(vertical = 12.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(iconPackR.drawable.ic_meeting_share_link),
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MegaText(
                    text = stringResource(sharedR.string.title_enable_rich_links),
                    textColor = TextColor.Primary,
                    style = AppTheme.typography.titleSmall,
                )
                MegaText(
                    text = stringResource(sharedR.string.text_enable_rich_links),
                    textColor = TextColor.Secondary,
                    style = AppTheme.typography.bodySmall,
                )
            }
        }
        if (showsNeverConfirmation) {
            Row(
                modifier = Modifier.padding(top = 8.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextOnlyButtonM3(
                    text = stringResource(sharedR.string.general_yes),
                    onClick = onNeverClick,
                    modifier = Modifier.testTag(ENABLE_RICH_LINK_PROMPT_YES_TAG),
                )
                TextOnlyButtonM3(
                    text = stringResource(sharedR.string.general_no),
                    onClick = onNotNowClick,
                    modifier = Modifier.testTag(ENABLE_RICH_LINK_PROMPT_NO_TAG),
                )
            }
        } else {
            Column(
                modifier = Modifier.padding(top = 8.dp, end = 4.dp),
                horizontalAlignment = Alignment.End,
            ) {
                TextOnlyButtonM3(
                    text = stringResource(sharedR.string.button_always_rich_links),
                    onClick = onAlwaysAllowClick,
                    modifier = Modifier.testTag(ENABLE_RICH_LINK_PROMPT_ALWAYS_TAG),
                )
                TextOnlyButtonM3(
                    text = stringResource(sharedR.string.button_not_now_rich_links),
                    onClick = onNotNowClick,
                    modifier = Modifier.testTag(ENABLE_RICH_LINK_PROMPT_NOT_NOW_TAG),
                )
                if (showsNeverButton) {
                    TextOnlyButtonM3(
                        text = stringResource(sharedR.string.button_never_rich_links),
                        onClick = { showsNeverConfirmation = true },
                        modifier = Modifier.testTag(ENABLE_RICH_LINK_PROMPT_NEVER_TAG),
                    )
                }
            }
        }
    }
}

@CombinedThemePreviews
@Composable
private fun EnableRichLinkPromptPreview() {
    AndroidThemeForPreviews {
        ChatBubble(
            isMine = true,
            subContent = {
                EnableRichLinkPrompt(
                    showsNeverButton = true,
                    onAlwaysAllowClick = {},
                    onNotNowClick = {},
                    onNeverClick = {},
                )
            },
        ) {
            MegaText(
                text = "https://mega.io",
                textColor = TextColor.Primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * Test tag for the always allow button of [EnableRichLinkPrompt].
 */
const val ENABLE_RICH_LINK_PROMPT_ALWAYS_TAG = "enable_rich_link_prompt:always"

/**
 * Test tag for the not now button of [EnableRichLinkPrompt].
 */
const val ENABLE_RICH_LINK_PROMPT_NOT_NOW_TAG = "enable_rich_link_prompt:not_now"

/**
 * Test tag for the never button of [EnableRichLinkPrompt].
 */
const val ENABLE_RICH_LINK_PROMPT_NEVER_TAG = "enable_rich_link_prompt:never"

/**
 * Test tag for the button of [EnableRichLinkPrompt] that confirms never.
 */
const val ENABLE_RICH_LINK_PROMPT_YES_TAG = "enable_rich_link_prompt:yes"

/**
 * Test tag for the button of [EnableRichLinkPrompt] that cancels never.
 */
const val ENABLE_RICH_LINK_PROMPT_NO_TAG = "enable_rich_link_prompt:no"
