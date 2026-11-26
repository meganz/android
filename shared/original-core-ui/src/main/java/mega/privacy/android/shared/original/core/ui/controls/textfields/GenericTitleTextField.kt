package mega.privacy.android.shared.original.core.ui.controls.textfields

import androidx.annotation.StringRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.TextFieldDefaults.indicatorLine
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme

/**
 * TextField Generic Title
 *
 * @param state                 State of the text
 * @param placeholderId         Placeholder string resource Id
 * @param charLimitErrorId      Char limit error string resource Id
 * @param emptyValueErrorId     Empty value error string resource Id
 * @param shouldInitialFocus    True, if the focus should be requested. False, if not.
 * @param isEmptyValueError     True if it's empty value error. False, if not.
 * @param charLimit             Char limit value. The user can type more characters, but then the
 *                              field shows the char limit error.
 * @param onCharLimitError      Called with true when the text becomes longer than [charLimit], and
 *                              with false when it becomes short enough again.
 */
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun GenericTitleTextField(
    state: TextFieldState,
    charLimit: Int,
    modifier: Modifier = Modifier,
    onCharLimitError: (Boolean) -> Unit = {},
    @StringRes placeholderId: Int? = null,
    @StringRes charLimitErrorId: Int? = null,
    isEmptyValueError: Boolean = false,
    shouldInitialFocus: Boolean = true,
    @StringRes emptyValueErrorId: Int? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    var isFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val isCharLimitError = state.text.length > charLimit
    val currentOnCharLimitError by rememberUpdatedState(onCharLimitError)
    LaunchedEffect(isCharLimitError) {
        currentOnCharLimitError(isCharLimitError)
    }

    Column(modifier = modifier) {

        val textFieldColors = TextFieldDefaults.textFieldColors(
            textColor = DSTokens.colors.text.primary,
            backgroundColor = DSTokens.colors.background.pageBackground,
            cursorColor = DSTokens.colors.border.strongSelected,
            errorCursorColor = DSTokens.colors.support.error,
            errorIndicatorColor = DSTokens.colors.support.error,
            focusedLabelColor = DSTokens.colors.text.primary,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            unfocusedLabelColor = DSTokens.colors.text.onColorDisabled,
            errorLabelColor = DSTokens.colors.text.error,
        )

        val customTextSelectionColors = customTextSelectionColors()

        val keyboardOption = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Default,
            capitalization = KeyboardCapitalization.Sentences
        )

        val isError = isCharLimitError || isEmptyValueError

        CompositionLocalProvider(LocalTextSelectionColors provides customTextSelectionColors) {
            @OptIn(ExperimentalMaterialApi::class)
            BasicTextField(
                state = state,
                modifier = Modifier
                    .defaultMinSize(
                        minWidth = TextFieldDefaults.MinWidth,
                        minHeight = 48.dp
                    )
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged {
                        if (isFocused != it.isFocused) {
                            isFocused = it.isFocused
                        }
                    }
                    .indicatorLine(
                        true,
                        isError,
                        interactionSource,
                        textFieldColors
                    ),
                textStyle = MaterialTheme.typography.h6.copy(
                    color = DSTokens.colors.text.primary,
                    textAlign = TextAlign.Start
                ),
                cursorBrush = SolidColor(textFieldColors.cursorColor(isError).value),
                keyboardOptions = keyboardOption,
                interactionSource = interactionSource,
                lineLimits = TextFieldLineLimits.SingleLine,
                decorator = TextFieldDecorator { innerTextField ->
                    TextFieldDefaults.TextFieldDecorationBox(
                        value = state.text.toString(),
                        visualTransformation = VisualTransformation.None,
                        innerTextField = innerTextField,
                        placeholder = {
                            placeholderId?.let { id ->
                                Text(
                                    text = stringResource(id = id),
                                    style = MaterialTheme.typography.h6.copy(
                                        color = DSTokens.colors.text.onColorDisabled,
                                        textAlign = TextAlign.Start
                                    ),
                                )
                            }
                        },
                        singleLine = true,
                        enabled = true,
                        isError = isError,
                        interactionSource = interactionSource,
                        colors = textFieldColors,
                        contentPadding = PaddingValues(top = 12.dp)
                    )
                }
            )
        }

        charLimitErrorId?.let { id ->
            if (isCharLimitError) {
                ErrorTextTextField(errorText = stringResource(id = id))
            }
        }

        emptyValueErrorId?.let { id ->
            if (isEmptyValueError) {
                ErrorTextTextField(errorText = stringResource(id = id))
            }
        }

        if (shouldInitialFocus) {
            LaunchedEffect(Unit) {
                focusRequester.requestFocus()
            }
        }
    }
}

@CombinedThemePreviews
@Composable
private fun PreviewGenericTitleTextField() {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        GenericTitleTextField(
            state = rememberTextFieldState("title"),
            isEmptyValueError = false,
            charLimit = 30
        )
    }
}
