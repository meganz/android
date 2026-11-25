package mega.privacy.android.shared.original.core.ui.controls.textfields

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState as ComposeTextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextFieldColors
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.TextFieldDefaults.indicatorLine
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.preview.TextFieldProvider
import mega.privacy.android.shared.original.core.ui.preview.TextFieldState
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme

/**
 * Text field generic backed by a `TextFieldState`.
 *
 * @param state           The `TextFieldState` holding the text and selection.
 * @param modifier        [Modifier]
 * @param textFieldModifier [Modifier]
 * @param placeholder     String to show when the field is empty.
 * @param errorText       Error to show if any.
 * @param imeAction       [ImeAction]
 * @param keyboardType Specifies the type of keys available for the Keyboard (e.g. Text, Number)
 * @param onKeyboardAction Handler invoked when the IME action is performed.
 * @param inputTransformation Changes or rejects the text that the user types, for example to
 * limit the length.
 * @param lineLimits The line limits of the text field.
 * @param trailingIcon  the optional trailing icon to be displayed at the end of the text field container
 * @param showIndicatorLine when set to false the indicator line under the text won't be shown
 */
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun GenericTextField(
    state: ComposeTextFieldState,
    modifier: Modifier = Modifier,
    textFieldModifier: Modifier = Modifier,
    placeholder: String = "",
    errorText: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    keyboardType: KeyboardType = KeyboardType.Text,
    onKeyboardAction: KeyboardActionHandler? = null,
    inputTransformation: InputTransformation? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    trailingIcon: @Composable (() -> Unit)? = null,
    showIndicatorLine: Boolean = true,
) = Column(modifier = modifier) {
    val interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    val isError = errorText != null

    val colors = textFieldColors(showIndicatorLine)
    val customTextSelectionColors = customTextSelectionColors()

    CompositionLocalProvider(LocalTextSelectionColors provides customTextSelectionColors) {
        BasicTextField(
            state = state,
            modifier = textFieldModifier
                .testTag(GENERIC_TEXT_FIELD_TEXT_TAG)
                .background(Color.Transparent)
                .indicatorLine(true, isError, interactionSource, colors)
                .fillMaxWidth(),
            textStyle = MaterialTheme.typography.body1.copy(color = DSTokens.colors.text.primary),
            cursorBrush = SolidColor(colors.cursorColor(isError).value),
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction,
            ),
            onKeyboardAction = onKeyboardAction,
            inputTransformation = inputTransformation,
            lineLimits = lineLimits,
            interactionSource = interactionSource,
            decorator = TextFieldDecorator { innerTextField ->
                GenericDecorationBox(
                    text = state.text.toString(),
                    innerTextField = innerTextField,
                    trailingIcon = trailingIcon,
                    singleLine = lineLimits == TextFieldLineLimits.SingleLine,
                    interactionSource = interactionSource,
                    isError = isError,
                    placeholder = placeholder,
                    colors = colors,
                )
            },
        )
    }

    GenericError(errorText)
}

@Composable
private fun GenericError(errorText: String?) {
    errorText?.let {
        ErrorTextTextField(
            modifier = Modifier.testTag(GENERIC_TEXT_FIELD_ERROR_TAG),
            errorText = it
        )
    }
}

@Composable
@OptIn(ExperimentalMaterialApi::class)
private fun GenericDecorationBox(
    text: String,
    innerTextField: @Composable () -> Unit,
    trailingIcon: @Composable (() -> Unit)? = null,
    singleLine: Boolean,
    interactionSource: MutableInteractionSource,
    isError: Boolean,
    placeholder: String,
    colors: TextFieldColors,
) {
    TextFieldDefaults.TextFieldDecorationBox(
        value = text,
        innerTextField = innerTextField,
        enabled = true,
        singleLine = singleLine,
        interactionSource = interactionSource,
        visualTransformation = VisualTransformation.None,
        isError = isError,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.body1
            )
        },
        colors = colors,
        contentPadding = TextFieldDefaults.textFieldWithoutLabelPadding(
            start = 0.dp,
            bottom = 7.dp
        ),
        trailingIcon = trailingIcon
    )
}

/**
 * GENERIC TEXT FIELD ERROR TAG
 */
const val GENERIC_TEXT_FIELD_ERROR_TAG = "generic_text_field:error_text"

internal const val GENERIC_TEXT_FIELD_TEXT_TAG = "generic_text_field:text_field"

@CombinedThemePreviews
@Composable
private fun PreviewGenericTextField(
    @PreviewParameter(TextFieldProvider::class) state: TextFieldState,
) {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        GenericTextField(
            state = rememberTextFieldState(state.text),
            placeholder = "Placeholder",
            imeAction = ImeAction.Default,
            errorText = state.error,
        )
    }
}
