package mega.privacy.android.shared.original.core.ui.controls.textfields

import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.icon.pack.R.drawable
import mega.privacy.android.core.sharedcomponents.semantics.drawableId
import mega.privacy.android.shared.original.core.ui.controls.text.MegaText
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.android.shared.original.core.ui.theme.extensions.body3

/**
 * TextField Generic Description with Character Limit
 *
 * @param state State of the text.
 * @param maxCharacterLimit The user can type more characters, but then the counter and the border
 * show an error.
 * @param onClearText Called after the clear icon clears [state].
 */
@Composable
fun GenericDescriptionWithCharacterLimitTextField(
    state: TextFieldState,
    maxCharacterLimit: Int,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    showClearIcon: Boolean = true,
    initiallyFocused: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
    onClearText: () -> Unit = {},
) {
    var isFocused by rememberSaveable { mutableStateOf(initiallyFocused) }
    val focusRequester = remember { FocusRequester() }
    val isMaxCharLimitError = state.text.length > maxCharacterLimit
    val isError = errorMessage != null || isMaxCharLimitError
    val keyboardOption = KeyboardOptions(
        keyboardType = KeyboardType.Text,
        imeAction = imeAction,
        capitalization = KeyboardCapitalization.Sentences
    )
    Column(modifier = modifier) {
        OutlinedTextField(
            state = state,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged {
                    if (isFocused != it.isFocused) {
                        isFocused = it.isFocused
                    }
                }
                .height(120.dp)
                .testTag(TEXT_FIELD_WITH_CHARACTER_LIMIT_VIEW_TEXT_FIELD),
            textStyle = MaterialTheme.typography.body3,
            colors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = DSTokens.colors.text.primary,
                cursorColor = DSTokens.colors.text.primary,
                focusedBorderColor = DSTokens.colors.border.strongSelected,
                unfocusedBorderColor = DSTokens.colors.border.strong,
                errorBorderColor = DSTokens.colors.support.error
            ),
            isError = isError,
            keyboardOptions = keyboardOption,
            trailingIcon = {
                if (showClearIcon && state.text.isNotEmpty()) {
                    Box(
                        contentAlignment = Alignment.TopEnd,
                        modifier = Modifier
                            .fillMaxHeight()
                    ) {
                        IconButton(
                            onClick = {
                                state.clearText()
                                onClearText()
                            },
                        ) {
                            Icon(
                                modifier = Modifier
                                    .size(16.dp),
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear text",
                                tint = DSTokens.colors.icon.primary
                            )
                        }
                    }
                }
            }
        )

        MegaText(
            text = "${state.text.length}/${maxCharacterLimit}",
            textColor = if (isError) TextColor.Error else TextColor.Secondary,
            style = MaterialTheme.typography.body3,
            textAlign = TextAlign.Start,
            modifier = Modifier
                .align(Alignment.End)
                .padding(top = 4.dp)
                .testTag(TEXT_FIELD_LIMIT_TEXT_COUNTER_TEST_TAG)
        )

        if (errorMessage != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .testTag(TEXT_FIELD_LIMIT_ERROR_ROW_TEST_TAG),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = drawable.ic_warning_icon),
                    contentDescription = "",
                    modifier = Modifier
                        .wrapContentSize()
                        .testTag(TEXT_FIELD_LIMIT_ICON_ERROR_TEST_TAG)
                        .semantics {
                            drawableId = drawable.ic_warning_icon
                        },
                    colorFilter = ColorFilter.tint(DSTokens.colors.support.error)
                )
                MegaText(
                    text = errorMessage,
                    textColor = TextColor.Error,
                    style = MaterialTheme.typography.body3,
                    textAlign = TextAlign.Start,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .testTag(TEXT_FIELD_LIMIT_TEXT_ERROR_TEST_TAG),
                )
            }
        }
    }

    if (initiallyFocused) {
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }
    }
}

@Composable
@CombinedThemePreviews
private fun TextFieldWithCharacterLimitEmptyPreview() {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        GenericDescriptionWithCharacterLimitTextField(
            state = rememberTextFieldState(),
            maxCharacterLimit = 120,
            errorMessage = "This field is required",
        )
    }
}

@Composable
@CombinedThemePreviews
private fun TextFieldWithCharacterLimitDefaultPreview() {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        GenericDescriptionWithCharacterLimitTextField(
            state = rememberTextFieldState("This is a description with a character limit"),
            maxCharacterLimit = 120,
            initiallyFocused = true,
        )
    }
}

@Composable
@CombinedThemePreviews
private fun TextFieldWithMaxCharacterLimitErrorPreview() {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        GenericDescriptionWithCharacterLimitTextField(
            state = rememberTextFieldState("This is a description with a character limit, but it's too long and takes times to fully read it because the number of characters of it exceeds the allowed limit"),
            maxCharacterLimit = 120,
        )
    }
}

@Composable
@CombinedThemePreviews
private fun TextFieldWithMinCharacterLimitErrorPreview() {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        GenericDescriptionWithCharacterLimitTextField(
            state = rememberTextFieldState("This is.."),
            maxCharacterLimit = 120,
            errorMessage = "Message must be at least 10 characters",
        )
    }
}

internal const val TEXT_FIELD_LIMIT_ERROR_ROW_TEST_TAG =
    "text_field_with_character_limit:error_row"
internal const val TEXT_FIELD_LIMIT_ICON_ERROR_TEST_TAG =
    "text_field_with_character_limit:error_icon"
internal const val TEXT_FIELD_LIMIT_TEXT_ERROR_TEST_TAG =
    "text_field_with_character_limit:limit_text_error"
internal const val TEXT_FIELD_LIMIT_TEXT_COUNTER_TEST_TAG =
    "text_field_with_character_limit:limit_text_counter"
internal const val TEXT_FIELD_WITH_CHARACTER_LIMIT_VIEW_TEXT_FIELD =
    "cancel_subscription_survey_view:text_field_with_character_limit_text_field"