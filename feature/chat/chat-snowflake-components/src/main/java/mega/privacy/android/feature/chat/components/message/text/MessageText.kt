package mega.privacy.android.feature.chat.components.message.text

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.android.core.ui.model.MegaSpanStyle
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber

/**
 * Chat message text.
 *
 * Shows the message with its chat format applied (see [toFormattedText]). Links can be tapped
 * when [interactionEnabled] is true. If [editedIndicator] is not null, it is appended in a small
 * italic style.
 *
 * @param message Raw message text that contains the format tags.
 * @param editedIndicator Label that shows the message was edited, for example "(edited)", or
 * null if the message was not edited.
 * @param links Links found in [message], for example URLs, emails or phone numbers.
 * @param interactionEnabled True to enable the tap on links and the long click.
 * @param onLinkClicked Invoked with the tapped link. Returns the link to open, or null to not
 * open a link.
 * @param onLongClick Invoked on a long click.
 * @param modifier [Modifier]
 * @param color Text colour, or null to use [LocalContentColor], which the message bubble provides.
 * @param style Text style.
 */
@Composable
fun MessageText(
    message: String,
    editedIndicator: String?,
    links: List<String>,
    interactionEnabled: Boolean,
    onLinkClicked: (String) -> String?,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: TextColor? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    MessageTextView(
        message = message,
        editedIndicator = editedIndicator,
        links = links,
        interactionEnabled = interactionEnabled,
        onLinkClicked = onLinkClicked,
        onLongClick = onLongClick,
        modifier = modifier,
        style = style,
        color = color,
    )
}

/**
 * Chat message text without interaction, for example a message preview.
 *
 * Shows the message with its chat format applied (see [toFormattedText]).
 *
 * @param message Raw message text that contains the format tags.
 * @param overflow How to show text that does not fit.
 * @param maxLines Maximum number of lines.
 * @param color Text colour, or null to use [LocalContentColor].
 * @param modifier [Modifier]
 * @param style Text style.
 */
@Composable
fun MessageText(
    message: String,
    overflow: TextOverflow,
    maxLines: Int,
    color: TextColor?,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
) {
    MessageTextView(
        message = message,
        overflow = overflow,
        maxLines = maxLines,
        modifier = modifier,
        style = style,
        color = color,
    )
}

@Composable
private fun MessageTextView(
    message: String,
    color: TextColor?,
    modifier: Modifier = Modifier,
    editedIndicator: String? = null,
    links: List<String> = emptyList(),
    interactionEnabled: Boolean = false,
    onLinkClicked: (String) -> String? = { null },
    onLongClick: () -> Unit = { },
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
    style: TextStyle = LocalTextStyle.current,
) {
    val uriHandler = LocalUriHandler.current
    val snackbarHostState = LocalSnackBarHostState.current
    val linkNotAvailableMessage =
        stringResource(sharedR.string.chat_click_link_in_message_intent_not_available)
    val coroutineScope = rememberCoroutineScope()
    val text = message.toMessageText(editedIndicator = editedIndicator, links = links)
    val layoutResult = remember { mutableStateOf<TextLayoutResult?>(null) }

    // The tap opens the link in a coroutine, so composition has no side effects and a
    // recomposition cannot open the link again.
    val onTap: (Int) -> Unit = { offset ->
        text.getStringAnnotations(MESSAGE_TEXT_URL_TAG, offset, offset).firstOrNull()
            ?.let { annotation -> onLinkClicked(annotation.item) }
            ?.let { link ->
                coroutineScope.launch {
                    openMessageLink(
                        link = link,
                        uriHandler = uriHandler,
                        snackbarHostState = snackbarHostState,
                        failureMessage = linkNotAvailableMessage,
                    )
                }
            }
    }
    // The gesture detector reads the latest callbacks, so it does not restart when they change.
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val pressIndicator = Modifier.pointerInput(Unit) {
        detectTapGestures(
            onLongPress = { currentOnLongClick() },
        ) { pos ->
            layoutResult.value?.let { layoutResult ->
                currentOnTap(layoutResult.getOffsetForPosition(pos))
            }
        }
    }
    CompositionLocalProvider(
        LocalContentColor provides (color?.getTextColor(DSTokens.colors.text)
            ?: LocalContentColor.current)
    ) {
        Text(
            text = text,
            modifier = modifier
                .testTag(MESSAGE_TEXT_TAG)
                .then(if (interactionEnabled) pressIndicator else Modifier),
            style = style,
            maxLines = maxLines,
            overflow = overflow,
            onTextLayout = { layoutResult.value = it }
        )
    }
}

/**
 * Builds the message text without the chat format, followed by the edited indicator.
 *
 * @param editedIndicator Label that shows the message was edited, or null if it was not edited.
 */
@Composable
fun String.toPlainMessageText(
    editedIndicator: String?,
) = buildAnnotatedString {
    append(this@toPlainMessageText)
    editedIndicator?.let { append(getEditedIndicator(it)) }
}

/**
 * Builds the message text with the chat format applied, followed by the edited indicator.
 * If the format cannot be applied, the raw text is used.
 *
 * @param editedIndicator Label that shows the message was edited, or null if it was not edited.
 * @param links Links found in the text, for example URLs, emails or phone numbers.
 */
@Composable
fun String.toMessageText(
    editedIndicator: String?,
    links: List<String> = emptyList(),
): AnnotatedString {
    // The parse is expensive, so do it again only when the message or its links change.
    val formattedText = remember(this, links) { toFormattedTextOrPlainText(links) }
    return buildAnnotatedString {
        append(formattedText)
        editedIndicator?.let { append(getEditedIndicator(it)) }
    }
}

private fun String.toFormattedTextOrPlainText(links: List<String>): AnnotatedString =
    runCatching { toFormattedText(links) }
        .onFailure { Timber.e(it, "Cannot apply the chat format to the message text") }
        .getOrElse { AnnotatedString(this) }

@Composable
private fun getEditedIndicator(label: String): AnnotatedString =
    buildAnnotatedString {
        append(" ")
        withStyle(
            style = MegaSpanStyle.DefaultColorStyle(
                spanStyle = SpanStyle(fontStyle = FontStyle.Italic, fontSize = 8.sp)
            ).toSpanStyle()
        ) {
            append(label)
        }
    }

/**
 * Opens a link with the URI handler. If no app can open the link, shows a snackbar.
 *
 * @param link Link to open. If it has no scheme, `http://` is added.
 * @param uriHandler Handler that opens the link.
 * @param snackbarHostState Host that shows the snackbar, or null to show no snackbar.
 * @param failureMessage Message to show if no app can open the link.
 */
private suspend fun openMessageLink(
    link: String,
    uriHandler: UriHandler,
    snackbarHostState: SnackbarHostState?,
    failureMessage: String,
) {
    runCatching {
        uriHandler.openUri(link.completeURLProtocol())
    }.onFailure {
        snackbarHostState?.showAutoDurationSnackbar(failureMessage)
    }
}

private fun String.completeURLProtocol() =
    if (this.toUri().scheme.isNullOrBlank()) "http://$this"
    else this

/**
 * Test tag for the chat message text.
 */
const val MESSAGE_TEXT_TAG = "message_text:text"

@CombinedThemePreviews
@Composable
private fun MessageTextOtherPreview() {
    AndroidThemeForPreviews {
        Box(modifier = Modifier.background(DSTokens.colors.background.surface2)) {
            MessageText(
                message = "*Bold* _italic_ ~strikethrough~ `quote` www.mega.io",
                editedIndicator = "(edited)",
                links = listOf("www.mega.io"),
                interactionEnabled = true,
                onLinkClicked = { it },
                onLongClick = {},
                color = TextColor.Primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@CombinedThemePreviews
@Composable
private fun MessageTextOwnPreview() {
    AndroidThemeForPreviews {
        Box(modifier = Modifier.background(DSTokens.colors.button.primary)) {
            MessageText(
                message = "```Multi-line\nquote```",
                editedIndicator = null,
                links = emptyList(),
                interactionEnabled = true,
                onLinkClicked = { it },
                onLongClick = {},
                color = TextColor.Inverse,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}
