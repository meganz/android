package mega.privacy.android.feature.chat.components.composer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDataType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Text field of the chat composer, with an emoji button at the bottom end.
 *
 * The field has no background, so that the background of the parent shows.
 *
 * @param state Text and selection of the field
 * @param isExpanded True when the field fills the height of the composer. The field then has no
 * line limit.
 * @param isEmojiPickerShown True to show the emoji button as selected
 * @param onEmojiClick Called when the user taps the emoji button
 * @param modifier [Modifier]
 * @param placeholder Text that shows when the field is empty
 * @param inputTransformation Applied to the input of the user only
 * @param onTextLayout Called with each new text layout, for example to get the line count
 * @param interactionSource [MutableInteractionSource] of the field
 * @param focusRequester [FocusRequester] of the field
 */
@Composable
fun ChatTextField(
    state: TextFieldState,
    isExpanded: Boolean,
    isEmojiPickerShown: Boolean,
    onEmojiClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    inputTransformation: InputTransformation? = null,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    Box(modifier = modifier) {
        BasicTextField(
            state = state,
            inputTransformation = inputTransformation,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                // A large draft can make the autofill framework send the field value in one
                // Binder transaction. A transaction above 1 MB crashes the app, so the field
                // must not take part in autofill.
                .semantics { contentDataType = ContentDataType.None }
                .testTag(CHAT_TEXT_FIELD_TAG),
            textStyle = AppTheme.typography.bodyLarge.copy(color = DSTokens.colors.text.primary),
            cursorBrush = SolidColor(DSTokens.colors.border.strongSelected),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            lineLimits = TextFieldLineLimits.MultiLine(
                maxHeightInLines = if (isExpanded) Int.MAX_VALUE else COLLAPSED_MAX_LINES,
            ),
            interactionSource = interactionSource,
            onTextLayout = { getResult -> getResult()?.let(onTextLayout) },
            decorator = TextFieldDecorator { innerTextField ->
                Box(
                    modifier = Modifier.padding(
                        start = 12.dp,
                        top = 10.dp,
                        bottom = 10.dp,
                        end = if (isExpanded) 12.dp else 40.dp,
                    ),
                ) {
                    if (state.text.isEmpty()) {
                        MegaText(
                            text = placeholder,
                            textColor = TextColor.Placeholder,
                            style = AppTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
        )

        MegaIcon(
            imageVector = if (isEmojiPickerShown) {
                IconPack.Medium.Thin.Solid.EmojiSmile
            } else {
                IconPack.Medium.Thin.Outline.EmojiSmile
            },
            tint = IconColor.Secondary,
            contentDescription = stringResource(
                sharedR.string.chat_composer_emoji_content_description
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 8.dp, bottom = 8.dp)
                .size(24.dp)
                .clickable(role = Role.Button, onClick = onEmojiClick)
                .testTag(CHAT_TEXT_FIELD_EMOJI_TAG),
        )
    }
}

private const val COLLAPSED_MAX_LINES = 5

/**
 * Test tag for the input of the chat text field.
 */
const val CHAT_TEXT_FIELD_TAG = "chat_text_field:input"

/**
 * Test tag for the emoji button of the chat text field.
 */
const val CHAT_TEXT_FIELD_EMOJI_TAG = "chat_text_field:emoji"

@CombinedThemePreviews
@Composable
private fun ChatTextFieldPreview(
    @PreviewParameter(EmojiPickerShownProvider::class) isEmojiPickerShown: Boolean,
) {
    AndroidThemeForPreviews {
        ChatTextField(
            state = rememberTextFieldState("How it looks when the text is too long to fit"),
            isExpanded = false,
            isEmojiPickerShown = isEmojiPickerShown,
            onEmojiClick = {},
            placeholder = "Message",
        )
    }
}

private class EmojiPickerShownProvider : PreviewParameterProvider<Boolean> {
    override val values = sequenceOf(false, true)
}
