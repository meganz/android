package mega.privacy.android.shared.original.core.ui.controls.textfields

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.TextFieldDefaults.indicatorLine
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.core.R
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.preview.TextFieldProvider
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.android.shared.original.core.ui.preview.TextFieldState as PreviewTextFieldState

/**
 * Text field for password.
 *
 * @param state            [TextFieldState] that holds the typed password.
 * @param imeAction        [ImeAction]
 * @param modifier         [Modifier]
 * @param onKeyboardAction Called when the user presses the IME action button.
 *                         When null, the default action for [imeAction] runs.
 * @param errorText        Error to show if any.
 * @param hint             Label of the text field. When null, the generic password label is used.
 * @param onFocusChanged   Called with true when the text field gets focus, and false when it loses focus.
 */
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun PasswordTextField(
    state: TextFieldState,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
    onKeyboardAction: KeyboardActionHandler? = null,
    errorText: String? = null,
    hint: String? = null,
    onFocusChanged: (Boolean) -> Unit = {},
) = Column(modifier = modifier) {
    val interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    val isError = errorText != null
    val colors = TextFieldDefaults.textFieldColors(
        textColor = DSTokens.colors.text.primary,
        backgroundColor = DSTokens.colors.background.pageBackground,
        cursorColor = DSTokens.colors.border.strongSelected,
        errorCursorColor = DSTokens.colors.text.error,
        errorIndicatorColor = DSTokens.colors.support.error,
        focusedIndicatorColor = DSTokens.colors.border.strongSelected,
        unfocusedIndicatorColor = DSTokens.colors.border.disabled,
        focusedLabelColor = DSTokens.colors.text.accent,
        unfocusedLabelColor = DSTokens.colors.text.placeholder,
        errorLabelColor = DSTokens.colors.text.error,
    )
    var isFocused by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    val customTextSelectionColors = customTextSelectionColors()
    val hintString =
        hint ?: stringResource(id = mega.privacy.android.shared.resources.R.string.password_text)

    CompositionLocalProvider(LocalTextSelectionColors provides customTextSelectionColors) {
        BasicSecureTextField(
            state = state,
            modifier = Modifier
                .background(Color.Transparent)
                .indicatorLine(true, isError, interactionSource, colors)
                .fillMaxWidth()
                .onFocusChanged {
                    isFocused = it.isFocused
                    onFocusChanged(it.isFocused)
                }
                .semantics { contentType = ContentType.Password },
            textStyle = MaterialTheme.typography.subtitle1.copy(color = DSTokens.colors.text.primary),
            cursorBrush = SolidColor(colors.cursorColor(isError).value),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = imeAction,
                autoCorrectEnabled = false,
            ),
            onKeyboardAction = onKeyboardAction,
            textObfuscationMode = if (showPassword) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
            interactionSource = interactionSource,
            decorator = TextFieldDecorator { innerTextField ->
                val isEmpty = state.text.isEmpty()
                TextFieldDefaults.TextFieldDecorationBox(
                    value = state.text.toString(),
                    innerTextField = innerTextField,
                    enabled = true,
                    singleLine = true,
                    interactionSource = interactionSource,
                    // BasicSecureTextField obfuscates the text, so the decoration box
                    // must not transform it again.
                    visualTransformation = VisualTransformation.None,
                    isError = isError,
                    label = {
                        Text(
                            text = hintString,
                            modifier = Modifier.padding(bottom = if (isFocused) 6.dp else 0.dp),
                            style = when {
                                isError && isFocused -> MaterialTheme.typography.caption.copy(color = DSTokens.colors.text.error)
                                isError && isEmpty -> MaterialTheme.typography.body1.copy(color = DSTokens.colors.text.error)
                                isFocused -> MaterialTheme.typography.caption.copy(color = DSTokens.colors.text.accent)
                                !isEmpty -> MaterialTheme.typography.caption.copy(color = DSTokens.colors.text.placeholder)
                                else -> MaterialTheme.typography.body1.copy(color = DSTokens.colors.text.placeholder)
                            }
                        )
                    },
                    trailingIcon = {
                        if (isFocused) {
                            Icon(
                                modifier = Modifier.clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { showPassword = !showPassword },
                                ),
                                painter = painterResource(id = R.drawable.ic_visibility_outline),
                                tint = if (showPassword) DSTokens.colors.icon.accent else DSTokens.colors.icon.disabled,
                                contentDescription = "see"
                            )
                        }
                    },
                    colors = colors,
                    contentPadding = TextFieldDefaults.textFieldWithoutLabelPadding(
                        start = 0.dp, bottom = 7.dp
                    )
                )
            },
        )
    }

    errorText?.apply { ErrorTextTextField(errorText = this) }
}

@CombinedThemePreviews
@Composable
private fun PreviewErrorPasswordTextField(
    @PreviewParameter(TextFieldProvider::class) previewState: PreviewTextFieldState,
) {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        PasswordTextField(
            state = rememberTextFieldState(previewState.text),
            imeAction = ImeAction.Default,
            errorText = previewState.error,
        )
    }
}
