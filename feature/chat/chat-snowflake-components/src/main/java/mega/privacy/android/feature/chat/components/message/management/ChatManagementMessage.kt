package mega.privacy.android.feature.chat.components.message.management

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.icon.pack.IconPack

/**
 * Centred text of a chat management message, for example "Ann added Bob to this group chat".
 *
 * The text is [template] with each placeholder replaced by the argument at the same position.
 * The arguments, for example the names of participants or a chat title, are emphasised, so that
 * they stand out from the description of the event.
 *
 * @param template A text in the format of an Android string resource, with `%1$s`, `%2$s` (or
 * `%s`) placeholders for [arguments]. Use the raw resource text, not a formatted one, so that the
 * component can find the arguments in the text.
 * @param arguments The values of the placeholders of [template], in placeholder order.
 * @param modifier [Modifier]
 * @param icon An optional icon before the text, for example the outcome of a call. The icon has
 * no content description, because the text tells the same information.
 */
@Composable
fun ChatManagementMessage(
    template: String,
    arguments: List<String>,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val argumentColor = DSTokens.colors.text.primary
    val text = remember(template, arguments, argumentColor) {
        buildManagementMessageText(
            template = template,
            arguments = arguments,
            argumentStyle = SpanStyle(color = argumentColor, fontWeight = FontWeight.SemiBold),
        )
    }
    if (icon == null) {
        Text(
            text = text,
            style = AppTheme.typography.bodyMedium,
            color = DSTokens.colors.text.secondary,
            textAlign = TextAlign.Center,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag(CHAT_MANAGEMENT_MESSAGE_TAG),
        )
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            MegaIcon(
                imageVector = icon,
                contentDescription = null,
                tint = IconColor.Secondary,
                modifier = Modifier
                    .size(16.dp)
                    .testTag(CHAT_MANAGEMENT_MESSAGE_ICON_TAG),
            )
            Text(
                text = text,
                style = AppTheme.typography.bodyMedium,
                color = DSTokens.colors.text.secondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .testTag(CHAT_MANAGEMENT_MESSAGE_TAG),
            )
        }
    }
}

/**
 * Replaces the placeholders of [template] with [arguments] and applies [argumentStyle] to each
 * argument.
 *
 * The function supports the placeholders of the string resources of the app: `%1$s` with an
 * explicit position, `%s` with the next position and `%%` for a percent sign. The function keeps
 * any other text, and a placeholder that has no argument, as it is. It does not use
 * [String.format], because the arguments can contain any text, for example a chat title, and the
 * function must know where each argument is to emphasise it.
 */
internal fun buildManagementMessageText(
    template: String,
    arguments: List<String>,
    argumentStyle: SpanStyle,
): AnnotatedString = buildAnnotatedString {
    var nextIndex = 0
    var lastEnd = 0
    placeholderRegex.findAll(template).forEach { match ->
        append(template.substring(lastEnd, match.range.first))
        lastEnd = match.range.last + 1
        if (match.value == "%%") {
            append('%')
            return@forEach
        }
        val index = match.groupValues[1].toIntOrNull()?.minus(1) ?: nextIndex++
        val argument = arguments.getOrNull(index)
        if (argument == null) {
            append(match.value)
        } else {
            withStyle(argumentStyle) { append(argument) }
        }
    }
    append(template.substring(lastEnd))
}

private val placeholderRegex = Regex("""%%|%(?:(\d+)\$)?s""")

@CombinedThemePreviews
@Composable
private fun ChatManagementMessagePreview() {
    AndroidThemeForPreviews {
        ChatManagementMessage(
            template = "%2\$s added %1\$s to this group chat",
            arguments = listOf("Bob", "Ann"),
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ChatManagementMessageWithIconPreview() {
    AndroidThemeForPreviews {
        ChatManagementMessage(
            template = "Call ended. Duration: %1\$s",
            arguments = listOf("1 hour, 2 minutes"),
            icon = IconPack.Medium.Thin.Outline.Phone02,
        )
    }
}

/**
 * Test tag for the text of a chat management message.
 */
const val CHAT_MANAGEMENT_MESSAGE_TAG = "chat_management_message:text"

/**
 * Test tag for the icon of a chat management message.
 */
const val CHAT_MANAGEMENT_MESSAGE_ICON_TAG = "chat_management_message:icon"
