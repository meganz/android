package mega.privacy.android.legacy.core.ui.controls.textfields

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.LocalTextStyle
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mega.privacy.android.legacy.core.ui.customTextSelectionColors
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.android.shared.original.core.ui.theme.grey_alpha_012
import mega.privacy.android.shared.original.core.ui.theme.white_alpha_012

/**
 * TextField for the App
 */
@Composable
@Deprecated(
    message = "This has been deprecated in favour of all the TextField base component of core-ui inside textfields",
    replaceWith = ReplaceWith("mega.privacy.android.core.ui.controls.textfields")
)
fun MegaTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showBorder: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    shape: Shape = megaTextFieldShape(),
    colors: TextFieldColors = megaTextFieldColors(),
    contentPadding: PaddingValues = PaddingValues(top = 13.dp, bottom = 13.dp),
    defaultMinHeight: Dp = TextFieldDefaults.MinHeight,
    defaultMinWidth: Dp = TextFieldDefaults.MinWidth,
) {
    CompositionLocalProvider(LocalTextSelectionColors provides customTextSelectionColors()) {
        BasicTextField(
            state = state,
            modifier = modifier.megaTextFieldModifier(
                enabled = enabled,
                showBorder = showBorder,
                isError = isError,
                interactionSource = interactionSource,
                shape = shape,
                colors = colors,
                defaultMinHeight = defaultMinHeight,
                defaultMinWidth = defaultMinWidth,
            ),
            enabled = enabled,
            readOnly = readOnly,
            inputTransformation = inputTransformation,
            textStyle = textStyle.withTextColor(colors, enabled),
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            lineLimits = lineLimits,
            interactionSource = interactionSource,
            cursorBrush = SolidColor(colors.cursorColor(isError).value),
            outputTransformation = outputTransformation,
            decorator = megaTextFieldDecorator(
                state = state,
                label = label,
                placeholder = placeholder,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
                singleLine = lineLimits == TextFieldLineLimits.SingleLine,
                enabled = enabled,
                isError = isError,
                interactionSource = interactionSource,
                colors = colors,
                contentPadding = contentPadding,
            ),
        )
    }
}

/**
 * Password variant of [MegaTextField]. It hides the text with [textObfuscationMode] and blocks
 * copy and cut, because it uses [BasicSecureTextField].
 */
@Composable
@Deprecated(
    message = "Use mega.android.core.ui.components.inputfields.PasswordTextInputField of core-ui",
)
fun MegaSecureTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    textObfuscationMode: TextObfuscationMode = TextObfuscationMode.RevealLastTyped,
    enabled: Boolean = true,
    showBorder: Boolean = true,
    textStyle: TextStyle = LocalTextStyle.current,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Password,
        autoCorrectEnabled = false,
    ),
    onKeyboardAction: KeyboardActionHandler? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    shape: Shape = megaTextFieldShape(),
    colors: TextFieldColors = megaTextFieldColors(),
    contentPadding: PaddingValues = PaddingValues(top = 13.dp, bottom = 13.dp),
    defaultMinHeight: Dp = TextFieldDefaults.MinHeight,
    defaultMinWidth: Dp = TextFieldDefaults.MinWidth,
) {
    CompositionLocalProvider(LocalTextSelectionColors provides customTextSelectionColors()) {
        BasicSecureTextField(
            state = state,
            modifier = modifier.megaTextFieldModifier(
                enabled = enabled,
                showBorder = showBorder,
                isError = isError,
                interactionSource = interactionSource,
                shape = shape,
                colors = colors,
                defaultMinHeight = defaultMinHeight,
                defaultMinWidth = defaultMinWidth,
            ),
            enabled = enabled,
            textStyle = textStyle.withTextColor(colors, enabled),
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            interactionSource = interactionSource,
            cursorBrush = SolidColor(colors.cursorColor(isError).value),
            textObfuscationMode = textObfuscationMode,
            decorator = megaTextFieldDecorator(
                state = state,
                label = label,
                placeholder = placeholder,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
                singleLine = true,
                enabled = enabled,
                isError = isError,
                interactionSource = interactionSource,
                colors = colors,
                contentPadding = contentPadding,
            ),
        )
    }
}

@Composable
private fun megaTextFieldShape(): Shape =
    MaterialTheme.shapes.small.copy(bottomEnd = ZeroCornerSize, bottomStart = ZeroCornerSize)

@Composable
private fun megaTextFieldColors(): TextFieldColors = TextFieldDefaults.textFieldColors(
    backgroundColor = Color.Transparent,
    unfocusedIndicatorColor = if (!MaterialTheme.colors.isLight) white_alpha_012 else grey_alpha_012,
    textColor = MaterialTheme.colors.onSurface,
    cursorColor = MaterialTheme.colors.secondary,
    focusedLabelColor = MaterialTheme.colors.secondary,
    focusedIndicatorColor = MaterialTheme.colors.secondary,
)

/**
 * If the color is not provided via the text style, use the content color as a default.
 */
@Composable
private fun TextStyle.withTextColor(colors: TextFieldColors, enabled: Boolean): TextStyle {
    val textColor = color.takeOrElse { colors.textColor(enabled).value }
    return merge(TextStyle(color = textColor))
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
private fun Modifier.megaTextFieldModifier(
    enabled: Boolean,
    showBorder: Boolean,
    isError: Boolean,
    interactionSource: MutableInteractionSource,
    shape: Shape,
    colors: TextFieldColors,
    defaultMinHeight: Dp,
    defaultMinWidth: Dp,
): Modifier = background(colors.backgroundColor(enabled).value, shape)
    .then(
        if (showBorder) {
            Modifier.indicatorLine(enabled, isError, interactionSource, colors)
        } else {
            Modifier
        }
    )
    .defaultMinSize(minWidth = defaultMinWidth, minHeight = defaultMinHeight)
    .fillMaxWidth()

@OptIn(ExperimentalMaterialApi::class)
private fun megaTextFieldDecorator(
    state: TextFieldState,
    label: @Composable (() -> Unit)?,
    placeholder: @Composable (() -> Unit)?,
    leadingIcon: @Composable (() -> Unit)?,
    trailingIcon: @Composable (() -> Unit)?,
    singleLine: Boolean,
    enabled: Boolean,
    isError: Boolean,
    interactionSource: MutableInteractionSource,
    colors: TextFieldColors,
    contentPadding: PaddingValues,
) = TextFieldDecorator { innerTextField ->
    // The decoration box reads the value only to decide whether the label floats and whether
    // the placeholder shows, so the text without the output transformation is enough.
    TextFieldDefaults.TextFieldDecorationBox(
        value = state.text.toString(),
        visualTransformation = VisualTransformation.None,
        innerTextField = innerTextField,
        placeholder = placeholder,
        label = label,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        enabled = enabled,
        isError = isError,
        interactionSource = interactionSource,
        colors = colors,
        contentPadding = contentPadding,
    )
}

@Preview
@Preview(
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun PreviewTextField() {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        MegaTextField(
            state = rememberTextFieldState(),
            placeholder = { Text(text = "This is the label") },
        )
    }
}

@Preview
@Preview(
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun PreviewSecureTextField() {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        MegaSecureTextField(
            state = rememberTextFieldState("password"),
            label = { Text(text = "Password") },
        )
    }
}
