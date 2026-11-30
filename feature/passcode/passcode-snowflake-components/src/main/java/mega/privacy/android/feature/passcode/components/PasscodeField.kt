package mega.privacy.android.feature.passcode.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.then
import androidx.compose.material.Divider
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mega.android.core.ui.tokens.theme.DSTokens
internal const val PASSCODE_FIELD_TAG = "passcode_field:text_field"

/**
 * Passcode field. The host view is excluded from autofill while the field is shown, see
 * [ExcludeHostViewFromAutofill].
 *
 * @param onComplete Function to call once full passcode has been entered
 * @param modifier applied to the text field itself, so a test tag on it replaces
 * [PASSCODE_FIELD_TAG] and semantics on it belong to the field the keyboard writes into.
 * @param keyboardOptions Default is NumberPassword, make sure to match the expected input type
 * @param numberOfCharacters Number of expected characters
 * @param maskCharacter Character with which to mask the input, null to not mask
 * @param cellComposable A composable to display each of the passcode characters
 */
@Composable
fun PasscodeField(
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.NumberPassword
    ),
    numberOfCharacters: Int = 4,
    maskCharacter: Char? = '\u2022',
    cellComposable: @Composable (String, Boolean) -> Unit = { character, isFocussed ->
        PasscodeCell(
            char = character,
            isFocussed = isFocussed,
        )
    },
) {
    ExcludeHostViewFromAutofill()
    // Not saveable, so that the passcode is not written to the saved instance state.
    val state = remember { TextFieldState() }
    val currentOnComplete by rememberUpdatedState(onComplete)
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(key1 = Unit) {
        focusRequester.requestFocus()
    }
    val passcodeValue = state.text

    BasicTextField(
        state = state,
        // The complete passcode is reported and cleared in the same edit, as the old onValueChange
        // did, so that no recomposition shows a full field and no later input is added to it.
        inputTransformation = remember(numberOfCharacters) {
            InputTransformation.maxLength(numberOfCharacters).then(InputTransformation {
                if (length == numberOfCharacters) {
                    currentOnComplete(asCharSequence().toString())
                    replace(0, length, "")
                }
            })
        },
        keyboardOptions = keyboardOptions,
        // The caller's modifier comes first so that a test tag or semantics on it apply to the
        // field. Semantics of the same key collapse to the outermost value.
        modifier = modifier
            .testTag(PASSCODE_FIELD_TAG)
            .focusRequester(focusRequester),
        decorator = TextFieldDecorator {
            Row(horizontalArrangement = Arrangement.Center) {
                repeat(numberOfCharacters) { index ->
                    val char = when {
                        index >= passcodeValue.length -> ""
                        else -> maskCharacter?.toString() ?: passcodeValue[index].toString()
                    }
                    val isFocussed = passcodeValue.length == index
                    cellComposable(char, isFocussed)
                }
            }
        }
    )
}

@Composable
private fun PasscodeCell(
    char: String,
    isFocussed: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = Modifier
            .width(40.dp)
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides LocalTextStyle.current.copy(color = DSTokens.colors.text.placeholder)
        ) {
            Text(
                text = char,
                textAlign = TextAlign.Center,
                fontSize = 16.sp,
                modifier = modifier,
            )
            Divider(
                color = if (isFocussed) DSTokens.colors.border.strongSelected else LocalTextStyle.current.color,
            )
        }
    }
}
