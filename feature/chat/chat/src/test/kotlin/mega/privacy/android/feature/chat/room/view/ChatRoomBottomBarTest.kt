package mega.privacy.android.feature.chat.room.view

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.chat.components.composer.CHAT_INPUT_TEXT_TOOLBAR_ATTACHMENT_TAG
import mega.privacy.android.feature.chat.components.composer.CHAT_INPUT_TEXT_TOOLBAR_EXPAND_TAG
import mega.privacy.android.feature.chat.components.composer.CHAT_INPUT_TEXT_TOOLBAR_SEND_TAG
import mega.privacy.android.feature.chat.components.composer.CHAT_TEXT_FIELD_TAG
import mega.privacy.android.feature.chat.components.composer.recorder.VOICE_CLIP_RECORDER_BUTTON_TAG
import mega.privacy.android.feature.chat.room.composer.model.ChatComposerUiState
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.mobile.analytics.event.ChatConversationAddAttachmentButtonPressedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.robolectric.Shadows.shadowOf
import java.io.File
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class ChatRoomBottomBarTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    private val onSendText = mock<(String) -> Unit>()
    private val onUserTyping = mock<() -> Unit>()
    private val onSaveDraft = mock<(String) -> Unit>()
    private val onTextToApplyEventConsumed = mock<() -> Unit>()
    private val onJoin = mock<() -> Unit>()
    private val onTransferEvent = mock<(TransferTriggerEvent) -> Unit>()
    private val onTransferEventConsumed = mock<() -> Unit>()
    private val onMessageCannotBeEditedEventConsumed = mock<() -> Unit>()

    @Test
    fun `test that the composer shows the placeholder with the title when the user can write`() {
        setBottomBar()

        composeRule.onNodeWithTag(CHAT_ROOM_COMPOSER_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("Write message to “Project team”…").assertIsDisplayed()
    }

    @Test
    fun `test that the composer shows the note to self placeholder when the chat room is the note to self chat`() {
        setBottomBar(composerUiState = previewChatComposerUiState().copy(isNoteToSelf = true))

        composeRule.onNodeWithText(
            composeRule.activity.getString(sharedR.string.chat_note_to_self_chat_message_hint)
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the composer and the users typing do not show when the user cannot write`() {
        setBottomBar(
            composerUiState = previewChatComposerUiState(
                canWrite = false,
                usersTyping = persistentListOf("Bob"),
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_COMPOSER_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(CHAT_ROOM_USERS_TYPING_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the composer does not show when the composer is loading`() {
        setBottomBar(composerUiState = ChatComposerUiState.Loading)

        composeRule.onNodeWithTag(CHAT_ROOM_COMPOSER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the users typing do not show when nobody types`() {
        setBottomBar()

        composeRule.onNodeWithTag(CHAT_ROOM_USERS_TYPING_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the users typing show the name when one participant types`() {
        setBottomBar(composerUiState = previewChatComposerUiState(usersTyping = persistentListOf("Bob")))

        composeRule.onNodeWithText("Bob is typing…").assertIsDisplayed()
    }

    @Test
    fun `test that the users typing show both names when two participants type`() {
        setBottomBar(
            composerUiState = previewChatComposerUiState(
                usersTyping = persistentListOf("Bob", "Carol"),
            )
        )

        composeRule.onNodeWithText("Bob, Carol are typing…").assertIsDisplayed()
    }

    @Test
    fun `test that the users typing show the first two names when more than two participants type`() {
        setBottomBar(
            composerUiState = previewChatComposerUiState(
                usersTyping = persistentListOf("Bob", "Carol", "Dave"),
            )
        )

        composeRule.onNodeWithText("Bob, Carol and more are typing…").assertIsDisplayed()
    }

    @Test
    fun `test that send click sends the text and clears the text field`() {
        setBottomBar()

        composeRule.onNodeWithTag(CHAT_TEXT_FIELD_TAG).performTextInput("Hello")
        composeRule.onNodeWithTag(CHAT_INPUT_TEXT_TOOLBAR_SEND_TAG).performClick()

        verify(onSendText).invoke("Hello")
        composeRule.onNodeWithText("Hello").assertDoesNotExist()
    }

    @Test
    fun `test that typing in the text field reports that the user types`() {
        setBottomBar()

        composeRule.onNodeWithTag(CHAT_TEXT_FIELD_TAG).performTextInput("H")

        verify(onUserTyping).invoke()
    }

    @Test
    fun `test that the text to apply goes into the text field without reporting that the user types`() {
        setBottomBar(
            composerUiState = previewChatComposerUiState().copy(textToApplyEvent = triggered("Draft"))
        )

        composeRule.onNodeWithText("Draft").assertIsDisplayed()
        verify(onTextToApplyEventConsumed).invoke()
        verify(onUserTyping, never()).invoke()
    }

    @Test
    fun `test that the draft is saved when the screen pauses`() {
        val lifecycleOwner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        composeRule.runOnUiThread { lifecycleOwner.lifecycle.currentState = Lifecycle.State.RESUMED }
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                BottomBar(
                    infoUiState = previewChatRoomInfoUiState(),
                    composerUiState = previewChatComposerUiState()
                        .copy(textToApplyEvent = triggered("Draft")),
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { lifecycleOwner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE) }

        composeRule.runOnIdle { verify(onSaveDraft).invoke("Draft") }
    }

    @Test
    fun `test that the draft is saved when the composer leaves while the screen is resumed`() {
        val composerUiState = mutableStateOf(
            previewChatComposerUiState().copy(textToApplyEvent = triggered("Draft"))
        )
        setBottomBarWithLifecycle(composerUiState)

        composeRule.runOnIdle { composerUiState.value = composerUiState.value.copy(canWrite = false) }

        composeRule.onNodeWithTag(CHAT_ROOM_COMPOSER_TAG).assertDoesNotExist()
        composeRule.runOnIdle { verify(onSaveDraft).invoke("Draft") }
    }

    @Test
    fun `test that the draft is saved once when the composer leaves after the screen pauses`() {
        val composerUiState = mutableStateOf(
            previewChatComposerUiState().copy(textToApplyEvent = triggered("Draft"))
        )
        val lifecycle = setBottomBarWithLifecycle(composerUiState)

        composeRule.runOnIdle { lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE) }
        composeRule.runOnIdle { composerUiState.value = composerUiState.value.copy(canWrite = false) }

        composeRule.onNodeWithTag(CHAT_ROOM_COMPOSER_TAG).assertDoesNotExist()
        composeRule.runOnIdle { verify(onSaveDraft, times(1)).invoke("Draft") }
    }

    @Test
    fun `test that the transfer event starts the transfer and is consumed`() {
        val event = TransferTriggerEvent.StartChatUpload.VoiceClip(CHAT_ID, File("voice.m4a"))

        setBottomBar(composerUiState = previewChatComposerUiState().copy(transferEvent = triggered(event)))

        composeRule.runOnIdle {
            verify(onTransferEvent).invoke(event)
            verify(onTransferEventConsumed).invoke()
        }
    }

    @Test
    fun `test that the transfer event starts the transfer when the user cannot write`() {
        val event = TransferTriggerEvent.StartChatUpload.VoiceClip(CHAT_ID, File("voice.m4a"))

        setBottomBar(
            composerUiState = previewChatComposerUiState(canWrite = false)
                .copy(transferEvent = triggered(event))
        )

        composeRule.runOnIdle {
            verify(onTransferEvent).invoke(event)
            verify(onTransferEventConsumed).invoke()
        }
    }

    @Test
    fun `test that a snackbar shows when the message cannot be edited`() {
        setBottomBarWithSnackbarHost(
            composerUiState = previewChatComposerUiState().copy(messageCannotBeEditedEvent = triggered)
        )

        composeRule.onNodeWithText(previewChatRoomBottomBarTexts().messageCannotBeEdited)
            .assertIsDisplayed()
        composeRule.runOnIdle { verify(onMessageCannotBeEditedEventConsumed, never()).invoke() }
    }

    @Test
    fun `test that the message cannot be edited event is consumed when the snackbar closes`() {
        setBottomBarWithSnackbarHost(
            composerUiState = previewChatComposerUiState().copy(messageCannotBeEditedEvent = triggered)
        )

        composeRule.mainClock.advanceTimeBy(SNACKBAR_MAX_DURATION_MILLIS)

        composeRule.runOnIdle { verify(onMessageCannotBeEditedEventConsumed).invoke() }
    }

    @Test
    fun `test that attachment click tracks the attachment button event`() {
        setBottomBar()

        composeRule.onNodeWithTag(CHAT_INPUT_TEXT_TOOLBAR_ATTACHMENT_TAG).performClick()

        assertThat(analyticsRule.events).contains(ChatConversationAddAttachmentButtonPressedEvent)
    }

    @Test
    fun `test that the Join button does not show when the user participates in the chat room`() {
        setBottomBar()

        composeRule.onNodeWithTag(CHAT_ROOM_JOIN_BUTTON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that Join click joins the chat room when the user previews the chat room`() {
        setBottomBar(
            infoUiState = previewInfoUiState(),
            composerUiState = previewChatComposerUiState(canWrite = false),
        )

        composeRule.onNodeWithText("Join").performClick()

        verify(onJoin).invoke()
    }

    @Test
    fun `test that the Join button shows progress when the user joins the chat room`() {
        setBottomBar(
            infoUiState = previewInfoUiState()
                .copy(isJoining = true),
            composerUiState = previewChatComposerUiState(canWrite = false),
        )

        composeRule.onNodeWithTag(CHAT_ROOM_JOIN_BUTTON_TAG).assertHasClickAction()
        composeRule.onNodeWithText("Join").assertDoesNotExist()
        composeRule.onNodeWithTag(CHAT_ROOM_JOIN_BUTTON_TAG).performClick()
        verify(onJoin, never()).invoke()
    }

    @Test
    fun `test that the expanded composer stays below the status bar`() {
        composeRule.setContent {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                BottomBar(
                    infoUiState = previewChatRoomInfoUiState(),
                    composerUiState = previewChatComposerUiState().copy(
                        textToApplyEvent = triggered((1..10).joinToString("\n") { "Line $it" })
                    ),
                )
            }
        }
        applyStatusBarInset(topPx = STATUS_BAR_HEIGHT_PX)

        composeRule.onNodeWithTag(CHAT_INPUT_TEXT_TOOLBAR_EXPAND_TAG).performClick()

        val statusBarHeight = with(composeRule.density) { STATUS_BAR_HEIGHT_PX.toDp() }
        val top = composeRule.onNodeWithTag(CHAT_ROOM_BOTTOM_BAR_TAG).getUnclippedBoundsInRoot().top
        assertThat(top.value).isWithin(0.5f).of(statusBarHeight.value)
    }

    @Test
    fun `test that a snackbar shows when the user denies the record audio permission`() {
        setBottomBarWithSnackbarHost()

        denyRecordAudioPermission()

        composeRule.onNodeWithText(previewChatRoomBottomBarTexts().voiceClipPermissionDenied)
            .assertIsDisplayed()
        assertThat(startedActivityIntents().map { it.action })
            .doesNotContain(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
    }

    @Test
    fun `test that the snackbar action opens the app settings when the user denies the record audio permission`() {
        setBottomBarWithSnackbarHost()
        denyRecordAudioPermission()

        composeRule.onNodeWithText(
            composeRule.activity.getString(sharedR.string.general_allow_button)
        ).performClick()
        composeRule.waitForIdle()

        val intent = startedActivityIntents()
            .single { it.action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS }
        assertThat(intent.data?.schemeSpecificPart).isEqualTo(composeRule.activity.packageName)
    }

    private fun setBottomBarWithLifecycle(
        composerUiState: State<ChatComposerUiState.Data>,
    ): LifecycleRegistry {
        val lifecycleOwner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        composeRule.runOnUiThread { lifecycleOwner.lifecycle.currentState = Lifecycle.State.RESUMED }
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                BottomBar(
                    infoUiState = previewChatRoomInfoUiState(),
                    composerUiState = composerUiState.value,
                )
            }
        }
        composeRule.waitForIdle()
        return lifecycleOwner.lifecycle
    }

    private fun setBottomBarWithSnackbarHost(
        composerUiState: ChatComposerUiState = previewChatComposerUiState(),
    ) {
        shadowOf(composeRule.activity.application).denyPermissions(Manifest.permission.RECORD_AUDIO)
        val snackbarHostState = SnackbarHostState()
        composeRule.setContent {
            CompositionLocalProvider(LocalSnackBarHostState provides snackbarHostState) {
                Box(modifier = Modifier.fillMaxSize()) {
                    BottomBar(
                        infoUiState = previewChatRoomInfoUiState(),
                        composerUiState = composerUiState,
                    )
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
            }
        }
    }

    private fun denyRecordAudioPermission() {
        composeRule.onNodeWithTag(VOICE_CLIP_RECORDER_BUTTON_TAG).performTouchInput {
            down(center)
            up()
        }
        val request = shadowOf(composeRule.activity).lastRequestedPermission
        composeRule.runOnUiThread {
            @Suppress("DEPRECATION")
            composeRule.activity.onRequestPermissionsResult(
                request.requestCode,
                request.requestedPermissions,
                intArrayOf(PackageManager.PERMISSION_DENIED),
            )
        }
        composeRule.waitForIdle()
    }

    /**
     * The permission request is also a started activity, so the test reads all of them.
     */
    private fun startedActivityIntents(): List<Intent> {
        val activity = shadowOf(composeRule.activity)
        return generateSequence { activity.nextStartedActivityForResult?.intent }.toList()
    }

    private fun applyStatusBarInset(topPx: Int) {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, topPx, 0, 0))
            .build()
        composeRule.runOnUiThread {
            val content = composeRule.activity.findViewById<ViewGroup>(android.R.id.content)
            content.allViews().forEach { ViewCompat.dispatchApplyWindowInsets(it, insets) }
        }
        composeRule.waitForIdle()
    }

    private fun View.allViews(): Sequence<View> = sequence {
        yield(this@allViews)
        if (this@allViews is ViewGroup) {
            for (index in 0 until childCount) yieldAll(getChildAt(index).allViews())
        }
    }

    private fun previewInfoUiState(): ChatRoomInfoUiState.Data {
        val state = previewChatRoomInfoUiState(isGroup = true)
        return state.copy(chatRoom = state.chatRoom.copy(isPublic = true, isPreview = true))
    }

    private fun setBottomBar(
        infoUiState: ChatRoomInfoUiState = previewChatRoomInfoUiState(),
        composerUiState: ChatComposerUiState = previewChatComposerUiState(),
    ) {
        composeRule.setContent {
            BottomBar(infoUiState = infoUiState, composerUiState = composerUiState)
        }
    }

    @Composable
    private fun BottomBar(
        infoUiState: ChatRoomInfoUiState,
        composerUiState: ChatComposerUiState,
    ) {
        AndroidThemeForPreviews {
            ChatRoomBottomBar(
                infoUiState = infoUiState,
                composerUiState = composerUiState,
                texts = previewChatRoomBottomBarTexts(),
                onSendText = onSendText,
                onUserTyping = onUserTyping,
                onCloseEditing = {},
                onSaveDraft = onSaveDraft,
                onTextToApplyEventConsumed = onTextToApplyEventConsumed,
                onVoiceClipEvent = {},
                onAttachmentClick = {},
                onJoin = onJoin,
                onTransferEvent = onTransferEvent,
                onTransferEventConsumed = onTransferEventConsumed,
                onMessageCannotBeEditedEventConsumed = onMessageCannotBeEditedEventConsumed,
            )
        }
    }

    private companion object {
        const val STATUS_BAR_HEIGHT_PX = 100
        const val CHAT_ID = 1L
        const val SNACKBAR_MAX_DURATION_MILLIS = 15_000L
    }
}
