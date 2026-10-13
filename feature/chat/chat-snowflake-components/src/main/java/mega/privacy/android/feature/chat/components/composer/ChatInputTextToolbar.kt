package mega.privacy.android.feature.chat.components.composer

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.modifiers.conditional
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.feature.chat.components.composer.recorder.VoiceClipRecordEvent
import mega.privacy.android.feature.chat.components.composer.recorder.VoiceClipRecorderView
import mega.privacy.android.feature.chat.components.emoji.ChatEmojiPicker
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.icon.pack.R as IconPackR

/**
 * Message composer of the chat room.
 *
 * The composer has an attachment button, the text field with an emoji button, and a send button.
 * When the text field is empty, the voice clip record button shows instead of the send button.
 * When the text has 4 lines or more, an expand button lets the user show the text field at full
 * height. When the user edits a message, a header above the text field shows the message.
 *
 * @param state Text and selection of the text field
 * @param placeholder Text that shows when the text field is empty
 * @param showEmojiPicker True to show the emoji picker below the composer
 * @param onAttachmentClick Called when the user taps the attachment button
 * @param onSendClick Called with the text when the user taps the send button. The caller must
 * clear [state].
 * @param onEmojiClick Called when the user taps the emoji button
 * @param onVoiceClipEvent Called with each [VoiceClipRecordEvent] of the voice clip recorder
 * @param onRecordAudioPermissionDenied Called when the user denies the record audio permission
 * @param slideToCancelText Hint of the voice clip recorder that tells the user to slide to cancel
 * @param tapAndHoldHintText Hint that shows when the user releases the record button too early
 * @param editMessageTitle Title of the header that shows when the user edits a message
 * @param modifier [Modifier]
 * @param editingMessageContent Text of the message that the user edits, or null when the user does
 * not edit a message
 * @param onCloseEditing Called when the user taps the close button of the edit header
 * @param inputTransformation Applied to the input of the user only
 * @param interactionSource [MutableInteractionSource] of the text field
 * @param focusRequester [FocusRequester] of the text field
 */
@Composable
fun ChatInputTextToolbar(
    state: TextFieldState,
    placeholder: String,
    showEmojiPicker: Boolean,
    onAttachmentClick: () -> Unit,
    onSendClick: (String) -> Unit,
    onEmojiClick: () -> Unit,
    onVoiceClipEvent: (VoiceClipRecordEvent) -> Unit,
    onRecordAudioPermissionDenied: () -> Unit,
    slideToCancelText: String,
    tapAndHoldHintText: String,
    editMessageTitle: String,
    modifier: Modifier = Modifier,
    editingMessageContent: String? = null,
    onCloseEditing: () -> Unit = {},
    inputTransformation: InputTransformation? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    var isInputExpanded by rememberSaveable { mutableStateOf(false) }
    var showExpandButton by remember { mutableStateOf(false) }
    val isEditing = editingMessageContent != null
    // Derived so that typing recomposes the toolbar only when the field changes between empty
    // and not empty.
    val isTextEmpty by remember(state) { derivedStateOf { state.text.isEmpty() } }

    LaunchedEffect(isTextEmpty) {
        if (isTextEmpty) isInputExpanded = false
    }
    BackHandler(enabled = isInputExpanded) {
        isInputExpanded = false
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(DSTokens.colors.background.pageBackground)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.conditional(isInputExpanded) { weight(1f) },
                verticalAlignment = Alignment.Bottom,
            ) {
                ToolbarIcon(
                    painter = painterResource(IconPackR.drawable.ic_plus_circle_medium_thin_outline),
                    tint = IconColor.Secondary,
                    onClick = onAttachmentClick,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag(CHAT_INPUT_TEXT_TOOLBAR_ATTACHMENT_TAG),
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .conditional(isInputExpanded) { fillMaxHeight() }
                        .conditional(!isInputExpanded) {
                            background(
                                color = DSTokens.colors.background.surface2,
                                shape = TextFieldContainerShape,
                            )
                        },
                ) {
                    if (editingMessageContent != null) {
                        ChatEditMessageView(
                            title = editMessageTitle,
                            content = editingMessageContent,
                            onCloseEditing = onCloseEditing,
                            modifier = Modifier
                                .padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 4.dp)
                                .fillMaxWidth(),
                        )
                    }
                    ChatTextField(
                        state = state,
                        isExpanded = isInputExpanded,
                        isEmojiPickerShown = showEmojiPicker,
                        onEmojiClick = onEmojiClick,
                        placeholder = placeholder,
                        inputTransformation = inputTransformation,
                        onTextLayout = {
                            showExpandButton = it.lineCount >= EXPAND_BUTTON_MIN_LINES
                        },
                        interactionSource = interactionSource,
                        focusRequester = focusRequester,
                    )
                }

                if (isTextEmpty) {
                    VoiceClipRecorderView(
                        onVoiceClipEvent = onVoiceClipEvent,
                        onRecordAudioPermissionDenied = onRecordAudioPermissionDenied,
                        slideToCancelText = slideToCancelText,
                        tapAndHoldHintText = tapAndHoldHintText,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                } else {
                    ToolbarIcon(
                        painter = painterResource(IconPackR.drawable.ic_send_horizontal_medium_thin_outline),
                        tint = IconColor.Accent,
                        onClick = {
                            onSendClick(state.text.toString())
                            isInputExpanded = false
                        },
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .testTag(CHAT_INPUT_TEXT_TOOLBAR_SEND_TAG),
                    )
                }
            }

            AnimatedVisibility(visible = showEmojiPicker) {
                ChatEmojiPicker(
                    onEmojiPicked = { state.insertAtSelection(it) },
                    showEmojiPicker = showEmojiPicker,
                    modifier = Modifier.height(rememberEmojiPickerHeight()),
                )
            }
        }

        if (showExpandButton || isInputExpanded) {
            MegaIcon(
                imageVector = if (isInputExpanded) {
                    IconPack.Medium.Thin.Outline.Minimize02
                } else {
                    IconPack.Medium.Thin.Outline.Maximize02
                },
                tint = IconColor.Secondary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = if (isEditing) 48.dp else 8.dp, end = 8.dp)
                    .size(24.dp)
                    .clickable(role = Role.Button) { isInputExpanded = !isInputExpanded }
                    .testTag(CHAT_INPUT_TEXT_TOOLBAR_EXPAND_TAG),
            )
        }
    }
}

@Composable
private fun ToolbarIcon(
    painter: Painter,
    tint: IconColor,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MegaIcon(
        painter = painter,
        tint = tint,
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(8.dp)
            .size(24.dp),
    )
}

/**
 * Height of the emoji picker. The picker takes the height of the keyboard when the keyboard
 * showed before, so that the layout does not jump when the user changes between the two.
 */
@Composable
private fun rememberEmojiPickerHeight(): Dp {
    val isPortrait =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    var keyboardHeight by remember { mutableStateOf(0.dp) }
    val imeHeight = WindowInsets.ime.asPaddingValues().calculateBottomPadding() -
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    keyboardHeight = maxOf(keyboardHeight, imeHeight)
    return when {
        keyboardHeight > 0.dp -> keyboardHeight
        isPortrait -> 300.dp
        else -> 150.dp
    }
}

/**
 * Replaces the current selection with [text] and places the cursor after it.
 *
 * The offsets are normalised because a selection made from end to start has start > end, and
 * [androidx.compose.foundation.text.input.TextFieldBuffer.replace] throws for that.
 */
internal fun TextFieldState.insertAtSelection(text: String) {
    edit {
        val start = selection.min
        replace(start, selection.max, text)
        selection = TextRange(start + text.length)
    }
}

private const val EXPAND_BUTTON_MIN_LINES = 4

/**
 * Pill shape for one line of text, and rounded corners for more lines or for the edit header.
 * The height decides the shape, so that the first frame already has the correct shape.
 */
private object TextFieldContainerShape : Shape {
    private val SingleLineMaxHeight = 56.dp
    private val CornerRadius = 12.dp

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val radius = with(density) {
            if (size.height <= SingleLineMaxHeight.toPx()) size.height / 2 else CornerRadius.toPx()
        }
        return RoundedCornerShape(radius).createOutline(size, layoutDirection, density)
    }
}

/**
 * Test tag for the attachment button of the chat composer.
 */
const val CHAT_INPUT_TEXT_TOOLBAR_ATTACHMENT_TAG = "chat_input_text_toolbar:attachment"

/**
 * Test tag for the send button of the chat composer.
 */
const val CHAT_INPUT_TEXT_TOOLBAR_SEND_TAG = "chat_input_text_toolbar:send"

/**
 * Test tag for the expand button of the chat composer.
 */
const val CHAT_INPUT_TEXT_TOOLBAR_EXPAND_TAG = "chat_input_text_toolbar:expand"

@CombinedThemePreviews
@Composable
private fun ChatInputTextToolbarPreview(
    @PreviewParameter(ToolbarTextProvider::class) text: String,
) {
    AndroidThemeForPreviews {
        ChatInputTextToolbar(
            state = rememberTextFieldState(text),
            placeholder = "Write message to “Team”…",
            showEmojiPicker = false,
            onAttachmentClick = {},
            onSendClick = {},
            onEmojiClick = {},
            onVoiceClipEvent = {},
            onRecordAudioPermissionDenied = {},
            slideToCancelText = "Slide to cancel",
            tapAndHoldHintText = "Tap and hold to record",
            editMessageTitle = "Edit message",
        )
    }
}

private class ToolbarTextProvider : PreviewParameterProvider<String> {
    override val values = sequenceOf("", "Hello", "abc ".repeat(30))
}
