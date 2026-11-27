package mega.privacy.android.legacy.core.ui.controls.chips

import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import mega.privacy.android.legacy.core.ui.controls.keyboard.keyboardAsState
import mega.privacy.android.legacy.core.ui.customTextSelectionColors
import mega.privacy.android.shared.original.core.ui.model.KeyboardState
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.preview.TextFieldProvider
import mega.privacy.android.shared.original.core.ui.preview.TextFieldState as PreviewTextFieldState
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.android.shared.original.core.ui.theme.extensions.grey_alpha_038_white_alpha_038
import mega.privacy.android.shared.original.core.ui.theme.extensions.textColorSecondary

/**
 * Text field Chip
 *
 * @param state             The state of the text in the chip
 * @param onFocusChange     Detects when is focus
 * @param modifier          [Modifier]
 * @param isDisabled        True, if it's disabled. False, if not
 * @param readOnly          True if it is not a edit text view.
 * @param isSmall           True it's small box. False if not.
 * @param inputTransformation Rejects or changes the text that the user enters
 */
@Composable
fun TextFieldChip(
    state: TextFieldState,
    onFocusChange: () -> Unit,
    modifier: Modifier = Modifier,
    isDisabled: Boolean = false,
    readOnly: Boolean = false,
    isSmall: Boolean = true,
    inputTransformation: InputTransformation? = null,
) = Box {

    var isFocused by remember { mutableStateOf(true) }
    val isKeyboardOpen by keyboardAsState()

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    if (isKeyboardOpen == KeyboardState.Closed) {
        focusManager.clearFocus()
    }

    val customTextSelectionColors = customTextSelectionColors()

    CompositionLocalProvider(LocalTextSelectionColors provides customTextSelectionColors) {
        BasicTextField(
            state = state,
            readOnly = readOnly,
            modifier = modifier
                .focusRequester(focusRequester)
                .onFocusChanged {
                    if (isFocused != it.isFocused) {
                        isFocused = it.isFocused
                        if (isFocused) {
                            onFocusChange()
                        }
                    }
                }
                .testTag(TEST_TAG_TEXT_FIELD_CHIP),
            cursorBrush = SolidColor(MaterialTheme.colors.secondary),
            inputTransformation = inputTransformation,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.button.copy(
                textAlign = TextAlign.Center,
                color =
                if (isDisabled)
                    MaterialTheme.colors.grey_alpha_038_white_alpha_038
                else
                    MaterialTheme.colors.onPrimary
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            onKeyboardAction = { focusManager.clearFocus() },
            decorator = TextFieldDecorator { innerTextField ->
                Box(
                    modifier = if (isSmall) modifier
                        .width(IntrinsicSize.Min)
                        .height(IntrinsicSize.Min)
                        .widthIn(min = 40.dp)
                        .heightIn(min = 32.dp)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colors.textColorSecondary,
                            shape = RoundedCornerShape(size = 8.dp)
                        )
                        .padding(top = 6.dp, bottom = 6.dp)
                    else modifier
                        .widthIn(min = 40.dp)
                        .heightIn(min = 32.dp)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colors.textColorSecondary,
                            shape = RoundedCornerShape(size = 8.dp)
                        )
                        .padding(top = 6.dp, bottom = 6.dp),
                ) {
                    innerTextField()
                }
            }
        )
    }
}

@CombinedThemePreviews
@Composable
private fun PreviewTextFieldChip(
    @PreviewParameter(TextFieldProvider::class) state: PreviewTextFieldState,
) {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        TextFieldChip(
            state = rememberTextFieldState("8 Sep 2022"),
            modifier = Modifier,
            isDisabled = true,
            isSmall = false,
            onFocusChange = { }
        )
    }
}

internal const val TEST_TAG_TEXT_FIELD_CHIP = "testTagTextFieldChip"
