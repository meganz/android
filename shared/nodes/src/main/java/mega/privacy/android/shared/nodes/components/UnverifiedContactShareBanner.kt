package mega.privacy.android.shared.nodes.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Banner to show warning for unverified contact share
 *
 * @param folderName Name of the shared folder. The banner shows it in quotes, on one line and
 * with a maximum length, because the folder owner sets the name.
 * @param modifier [Modifier]
 */
@Composable
fun UnverifiedContactShareBanner(
    folderName: String,
    modifier: Modifier = Modifier,
) {
    MegaText(
        modifier = modifier
            .fillMaxWidth()
            .background(DSTokens.colors.notifications.notificationWarning)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        text = stringResource(
            id = sharedR.string.incoming_shared_folder_contact_not_approved_alert_text,
            formatFolderNameForBanner(folderName),
        ),
        textColor = TextColor.Primary,
        style = AppTheme.typography.bodySmall,
    )
}

/**
 * Returns the folder name in quotes, without control and format characters (for example line
 * breaks, bidirectional overrides and zero-width characters), with each whitespace sequence
 * changed to one space, and with a maximum of [MAX_FOLDER_NAME_LENGTH] code points.
 *
 * The folder name comes from another user, so it must not change the layout or the reading
 * order of the banner text around it.
 */
internal fun formatFolderNameForBanner(name: String): String {
    val cleaned = buildString {
        var pendingSpace = false
        var index = 0
        while (index < name.length) {
            val codePoint = name.codePointAt(index)
            index += Character.charCount(codePoint)
            when {
                Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint) ->
                    pendingSpace = isNotEmpty()

                Character.getType(codePoint).toByte() == Character.CONTROL ||
                        Character.getType(codePoint).toByte() == Character.FORMAT -> Unit

                else -> {
                    if (pendingSpace) append(' ')
                    pendingSpace = false
                    appendCodePoint(codePoint)
                }
            }
        }
    }
    val limited = if (cleaned.codePointCount(0, cleaned.length) > MAX_FOLDER_NAME_LENGTH) {
        cleaned.substring(0, cleaned.offsetByCodePoints(0, MAX_FOLDER_NAME_LENGTH)).trimEnd() +
                ELLIPSIS
    } else {
        cleaned
    }
    return "$OPENING_QUOTE$limited$CLOSING_QUOTE"
}

@CombinedThemePreviews
@Composable
private fun UnverifiedContactShareBannerPreview() {
    AndroidThemeForPreviews {
        UnverifiedContactShareBanner(folderName = "Favorite Folder")
    }
}

internal const val MAX_FOLDER_NAME_LENGTH = 64
private const val ELLIPSIS = "…"
private const val OPENING_QUOTE = "“"
private const val CLOSING_QUOTE = "”"
