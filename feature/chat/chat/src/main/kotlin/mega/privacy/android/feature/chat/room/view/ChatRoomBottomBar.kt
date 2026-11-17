package mega.privacy.android.feature.chat.room.view

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.consumed
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.SpannedText
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.surface.BoxSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.android.core.ui.model.MegaSpanStyle
import mega.android.core.ui.model.SpanIndicator
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.sharedcomponents.handler.rememberAppSettingsHandler
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.chat.components.composer.ChatInputTextToolbar
import mega.privacy.android.feature.chat.components.composer.recorder.VoiceClipRecordEvent
import mega.privacy.android.feature.chat.room.composer.model.ChatComposerUiState
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.mobile.analytics.event.ChatConversationAddAttachmentButtonPressedEvent
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The texts of the [ChatRoomBottomBar] that the caller supplies.
 *
 * @property joinAction Label of the button that joins a chat room that the user previews.
 * @property placeholder Placeholder of the text field. It receives the title of the chat room.
 * @property usersTyping Text that shows that one or two participants type. It receives the names,
 * separated by commas, and the number of names. The text between `[A]` and `[/A]` shows in the
 * secondary color.
 * @property moreUsersTyping Text that shows that more than two participants type. It receives the
 * first two names, separated by commas. The text between `[A]` and `[/A]` shows in the secondary
 * color.
 * @property voiceClipPermissionDenied Text of the snackbar that shows when the user denies the
 * record audio permission for a voice clip.
 * @property messageCannotBeEdited Text of the snackbar that shows when a message cannot be edited.
 */
@Immutable
data class ChatRoomBottomBarTexts(
    val joinAction: String,
    val placeholder: (title: String) -> String,
    val usersTyping: (names: String, count: Int) -> String,
    val moreUsersTyping: (names: String) -> String,
    val voiceClipPermissionDenied: String,
    val messageCannotBeEdited: String,
)

/**
 * The bottom bar of the chat room: the participants that type, the message composer and the
 * button that joins a chat room that the user previews.
 *
 * The composer shows only when [ChatComposerUiState.Data.canWrite] is true, so it is hidden for
 * a user that can only read and while the app is in Offline Mode. The Join button shows while the
 * user previews the chat room from a chat link, and shows progress while the user joins.
 *
 * The bottom bar keeps itself clear of the system bars and the keyboard, because the scaffold of
 * [ChatRoomScreen] does not apply insets to its bottom bar. The scaffold lets the bottom bar take
 * the full height of the screen, which the expanded composer does, so the bottom bar must not go
 * higher than the bottom of the status bar.
 *
 * When the user denies the record audio permission for a voice clip, the bottom bar shows a
 * snackbar in [mega.android.core.ui.components.LocalSnackBarHostState]. The action of the
 * snackbar opens the app settings, so that the user can allow the permission there. The bottom
 * bar also shows a snackbar there when a message cannot be edited.
 *
 * The bottom bar consumes the events of [ChatComposerUiState.Data] also while the composer is
 * hidden, so that a voice clip that the user finished before the app went to Offline Mode is
 * still uploaded.
 *
 * @param infoUiState State of the chat room.
 * @param composerUiState State of the message composer.
 * @param texts Texts that the caller supplies.
 * @param onSendText Sends the text of the text field.
 * @param onUserTyping Called when the user types in the text field.
 * @param onCloseEditing Stops the edit of a message.
 * @param onSaveDraft Saves the text of the text field as the draft, when the screen pauses or
 * when the composer leaves the screen while the screen is resumed.
 * @param onTextToApplyEventConsumed Called after the text of
 * [ChatComposerUiState.Data.textToApplyEvent] is in the text field.
 * @param onVoiceClipEvent Called with each event of the voice clip recorder.
 * @param onAttachmentClick Called when the user taps the attachment button.
 * @param onJoin Joins the chat room that the user previews.
 * @param onTransferEvent Starts the transfer of [ChatComposerUiState.Data.transferEvent].
 * @param onTransferEventConsumed Called after the transfer event is passed to [onTransferEvent].
 * @param onMessageCannotBeEditedEventConsumed Called after the snackbar of
 * [ChatComposerUiState.Data.messageCannotBeEditedEvent] closes.
 * @param modifier [Modifier]
 * @param textFieldState Text and selection of the text field.
 */
@Composable
fun ChatRoomBottomBar(
    infoUiState: ChatRoomInfoUiState,
    composerUiState: ChatComposerUiState,
    texts: ChatRoomBottomBarTexts,
    onSendText: (String) -> Unit,
    onUserTyping: () -> Unit,
    onCloseEditing: () -> Unit,
    onSaveDraft: (String) -> Unit,
    onTextToApplyEventConsumed: () -> Unit,
    onVoiceClipEvent: (VoiceClipRecordEvent) -> Unit,
    onAttachmentClick: () -> Unit,
    onJoin: () -> Unit,
    onTransferEvent: (TransferTriggerEvent) -> Unit,
    onTransferEventConsumed: () -> Unit,
    onMessageCannotBeEditedEventConsumed: () -> Unit,
    modifier: Modifier = Modifier,
    textFieldState: TextFieldState = rememberTextFieldState(),
) {
    if (composerUiState is ChatComposerUiState.Data) {
        val snackbarHostState = LocalSnackBarHostState.current
        EventEffect(
            event = composerUiState.transferEvent,
            onConsumed = onTransferEventConsumed,
        ) { event -> onTransferEvent(event) }
        EventEffect(
            event = composerUiState.messageCannotBeEditedEvent,
            onConsumed = onMessageCannotBeEditedEventConsumed,
        ) {
            snackbarHostState?.showAutoDurationSnackbar(texts.messageCannotBeEdited)
        }
    }
    val statusBars = WindowInsets.statusBars
    Column(
        modifier = modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val maxHeight = if (constraints.hasBoundedHeight) {
                    (constraints.maxHeight - statusBars.getTop(this))
                        .coerceAtLeast(constraints.minHeight)
                } else {
                    constraints.maxHeight
                }
                val placeable = measurable.measure(constraints.copy(maxHeight = maxHeight))
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            .navigationBarsPadding()
            .imePadding()
            .testTag(CHAT_ROOM_BOTTOM_BAR_TAG),
    ) {
        if (composerUiState is ChatComposerUiState.Data && composerUiState.canWrite) {
            ChatRoomUsersTypingView(
                usersTyping = composerUiState.usersTyping,
                texts = texts,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            ChatRoomComposer(
                uiState = composerUiState,
                texts = texts,
                textFieldState = textFieldState,
                onSendText = onSendText,
                onUserTyping = onUserTyping,
                onCloseEditing = onCloseEditing,
                onSaveDraft = onSaveDraft,
                onTextToApplyEventConsumed = onTextToApplyEventConsumed,
                onVoiceClipEvent = onVoiceClipEvent,
                onAttachmentClick = onAttachmentClick,
            )
        }
        if (infoUiState is ChatRoomInfoUiState.Data && infoUiState.chatRoom.isPreview) {
            PrimaryFilledButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag(CHAT_ROOM_JOIN_BUTTON_TAG),
                text = texts.joinAction,
                isLoading = infoUiState.isJoining,
                onClick = onJoin,
            )
        }
    }
}

@Composable
private fun ChatRoomComposer(
    uiState: ChatComposerUiState.Data,
    texts: ChatRoomBottomBarTexts,
    textFieldState: TextFieldState,
    onSendText: (String) -> Unit,
    onUserTyping: () -> Unit,
    onCloseEditing: () -> Unit,
    onSaveDraft: (String) -> Unit,
    onTextToApplyEventConsumed: () -> Unit,
    onVoiceClipEvent: (VoiceClipRecordEvent) -> Unit,
    onAttachmentClick: () -> Unit,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    val isTextFieldPressed by interactionSource.collectIsPressedAsState()
    var showEmojiPicker by rememberSaveable { mutableStateOf(false) }
    val currentOnUserTyping by rememberUpdatedState(onUserTyping)
    val appSettingsHandler = rememberAppSettingsHandler(
        message = texts.voiceClipPermissionDenied,
        actionLabel = stringResource(sharedR.string.general_allow_button),
        permissions = arrayOf(Manifest.permission.RECORD_AUDIO),
        onPermissionsGranted = {},
    )
    // An input transformation runs only for the input of the user, and not for the text that the
    // screen puts in the text field. A restored draft therefore does not report the user as
    // typing to the other participants.
    val inputTransformation = remember {
        InputTransformation { if (length > 0) currentOnUserTyping() }
    }

    EventEffect(
        event = uiState.textToApplyEvent,
        onConsumed = onTextToApplyEventConsumed,
    ) { text ->
        textFieldState.setTextAndPlaceCursorAtEnd(text)
        if (text.isNotEmpty()) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnSaveDraft by rememberUpdatedState(onSaveDraft)
    DisposableEffect(lifecycleOwner, textFieldState) {
        val saveDraft = { currentOnSaveDraft(textFieldState.text.toString()) }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) saveDraft()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // The composer also leaves while the screen is resumed, for example when canWrite
            // becomes false in Offline Mode. When the screen is not resumed, ON_PAUSE has
            // already saved the draft, so it is not saved again.
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                saveDraft()
            }
        }
    }
    LaunchedEffect(isTextFieldPressed) {
        if (isTextFieldPressed) showEmojiPicker = false
    }
    BackHandler(enabled = showEmojiPicker) {
        showEmojiPicker = false
    }

    ChatInputTextToolbar(
        state = textFieldState,
        placeholder = if (uiState.isNoteToSelf) {
            stringResource(sharedR.string.chat_note_to_self_chat_message_hint)
        } else {
            texts.placeholder(uiState.title)
        },
        showEmojiPicker = showEmojiPicker,
        onAttachmentClick = {
            Analytics.tracker.trackEvent(ChatConversationAddAttachmentButtonPressedEvent)
            showEmojiPicker = false
            focusManager.clearFocus()
            onAttachmentClick()
        },
        onSendClick = { text ->
            onSendText(text)
            textFieldState.clearText()
        },
        onEmojiClick = {
            showEmojiPicker = !showEmojiPicker
            if (showEmojiPicker) keyboardController?.hide() else keyboardController?.show()
        },
        onVoiceClipEvent = onVoiceClipEvent,
        onRecordAudioPermissionDenied = appSettingsHandler.onPermissionDenied,
        modifier = Modifier.testTag(CHAT_ROOM_COMPOSER_TAG),
        editingMessageContent = uiState.editingMessage?.content,
        onCloseEditing = onCloseEditing,
        inputTransformation = inputTransformation,
        interactionSource = interactionSource,
        focusRequester = focusRequester,
    )
}

@Composable
private fun ChatRoomUsersTypingView(
    usersTyping: ImmutableList<String>,
    texts: ChatRoomBottomBarTexts,
    modifier: Modifier = Modifier,
) {
    if (usersTyping.isEmpty()) return
    val text = if (usersTyping.size <= MAX_NAMED_USERS_TYPING) {
        texts.usersTyping(usersTyping.joinToString(", "), usersTyping.size)
    } else {
        texts.moreUsersTyping(usersTyping.take(MAX_NAMED_USERS_TYPING).joinToString(", "))
    }
    SpannedText(
        value = text,
        spanStyles = mapOf(
            SpanIndicator('A') to MegaSpanStyle.TextColorStyle(
                spanStyle = SpanStyle(fontWeight = FontWeight.Normal),
                textColor = TextColor.Secondary,
            ),
        ),
        modifier = modifier.testTag(CHAT_ROOM_USERS_TYPING_TAG),
        baseStyle = AppTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
        baseTextColor = TextColor.Primary,
    )
}

@CombinedThemePreviews
@Composable
private fun ChatRoomBottomBarComposerPreview() {
    AndroidThemeForPreviews {
        BoxSurface(surfaceColor = SurfaceColor.PageBackground) {
            ChatRoomBottomBar(
                infoUiState = previewChatRoomInfoUiState(isGroup = true),
                composerUiState = previewChatComposerUiState(
                    usersTyping = persistentListOf("Bob", "Carol"),
                ),
                texts = previewChatRoomBottomBarTexts(),
                onSendText = {},
                onUserTyping = {},
                onCloseEditing = {},
                onSaveDraft = {},
                onTextToApplyEventConsumed = {},
                onVoiceClipEvent = {},
                onAttachmentClick = {},
                onJoin = {},
                onTransferEvent = {},
                onTransferEventConsumed = {},
                onMessageCannotBeEditedEventConsumed = {},
            )
        }
    }
}

internal fun previewChatRoomBottomBarTexts() = ChatRoomBottomBarTexts(
    joinAction = "Join",
    placeholder = { title -> "Write message to “$title”…" },
    usersTyping = { names, count ->
        if (count == 1) "$names [A]is typing…[/A]" else "$names [A]are typing…[/A]"
    },
    moreUsersTyping = { names -> "$names [A]and more are typing…[/A]" },
    voiceClipPermissionDenied = "You denied MEGA access to your microphone.",
    messageCannotBeEdited = "This message cannot be edited",
)

internal fun previewChatComposerUiState(
    canWrite: Boolean = true,
    usersTyping: ImmutableList<String> = persistentListOf(),
) = ChatComposerUiState.Data(
    canWrite = canWrite,
    title = "Project team",
    isNoteToSelf = false,
    editingMessage = null,
    usersTyping = usersTyping,
    isGeolocationEnabled = false,
    areTransfersPaused = false,
    textToApplyEvent = consumed(),
    messageCannotBeEditedEvent = consumed,
    transferEvent = consumed(),
)

private const val MAX_NAMED_USERS_TYPING = 2

/**
 * Test tag of the [ChatRoomBottomBar].
 */
const val CHAT_ROOM_BOTTOM_BAR_TAG = "chat_room_bottom_bar"

internal const val CHAT_ROOM_COMPOSER_TAG = "chat_room_bottom_bar:composer"
internal const val CHAT_ROOM_USERS_TYPING_TAG = "chat_room_bottom_bar:users_typing"
internal const val CHAT_ROOM_JOIN_BUTTON_TAG = "chat_room_bottom_bar:join"
