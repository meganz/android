package mega.privacy.android.feature.chat.components.message.voiceclip

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class VoiceClipMessageViewTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that timestamp is shown when it is set`() {
        initComposeRuleContent(timestamp = "00:49")

        composeRule.onNodeWithText("00:49").assertExists()
    }

    @Test
    fun `test that placeholder timestamp is shown when timestamp is null`() {
        initComposeRuleContent(timestamp = null)

        composeRule.onNodeWithText(INVALID_TIMESTAMP).assertExists()
    }

    @Test
    fun `test that load progress and overlay are shown when the voice clip is loading`() {
        initComposeRuleContent(loadProgress = 0.5f)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_LOAD_PROGRESS_TAG).assertExists()
        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_OVERLAY_TAG).assertExists()
    }

    @Test
    fun `test that load progress and overlay are not shown when the voice clip is loaded`() {
        initComposeRuleContent(loadProgress = null)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_LOAD_PROGRESS_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_OVERLAY_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that onPlayClicked is invoked when the play button is clicked`() {
        val onPlayClicked = mock<() -> Unit>()
        initComposeRuleContent(onPlayClicked = onPlayClicked)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG).performClick()

        verify(onPlayClicked).invoke()
    }

    @Test
    fun `test that onPlayClicked is invoked when the voice clip does not exist`() {
        val onPlayClicked = mock<() -> Unit>()
        initComposeRuleContent(exists = false, onPlayClicked = onPlayClicked)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG).performClick()

        verify(onPlayClicked).invoke()
    }

    @Test
    fun `test that play button is disabled when the voice clip is loading`() {
        val onPlayClicked = mock<() -> Unit>()
        initComposeRuleContent(loadProgress = 0f, onPlayClicked = onPlayClicked)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG)
            .assertIsNotEnabled()
            .performClick()

        verify(onPlayClicked, never()).invoke()
    }

    @Test
    fun `test that play button is disabled when interaction is not enabled`() {
        val onPlayClicked = mock<() -> Unit>()
        initComposeRuleContent(interactionEnabled = false, onPlayClicked = onPlayClicked)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG)
            .assertIsNotEnabled()
            .performClick()

        verify(onPlayClicked, never()).invoke()
    }

    @Test
    fun `test that play button is enabled when interaction is enabled and the clip is loaded`() {
        initComposeRuleContent()

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG).assertIsEnabled()
    }

    @Test
    fun `test that play icon is shown when the voice clip does not play`() {
        initComposeRuleContent(isPlaying = false)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_ICON_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PAUSE_ICON_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that pause icon is shown when the voice clip plays`() {
        initComposeRuleContent(isPlaying = true)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PAUSE_ICON_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_ICON_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that play button has the play content description when the clip does not play`() {
        initComposeRuleContent(isPlaying = false)

        composeRule.onNodeWithContentDescription(
            fromId(sharedR.string.chat_voice_clip_message_play_content_description)
        ).assertExists()
    }

    @Test
    fun `test that play button has the pause content description when the clip plays`() {
        initComposeRuleContent(isPlaying = true)

        composeRule.onNodeWithContentDescription(
            fromId(sharedR.string.chat_voice_clip_message_pause_content_description)
        ).assertExists()
    }

    @Test
    fun `test that onSeek is invoked with the touched position when the waveform is tapped`() {
        var seekProgress: Float? = null
        initComposeRuleContent(onSeek = { seekProgress = it })

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG)
            .performTouchInput { click(percentOffset(0.75f, 0.5f)) }

        assertThat(seekProgress).isWithin(0.05f).of(0.75f)
    }

    @Test
    fun `test that onSeek is invoked when the set progress action is performed`() {
        var seekProgress: Float? = null
        initComposeRuleContent(onSeek = { seekProgress = it })

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.3f) }

        assertThat(seekProgress).isEqualTo(0.3f)
    }

    @Test
    fun `test that onSeek is invoked once with the final progress when the waveform is dragged horizontally`() {
        val seeks = mutableListOf<Float>()
        initComposeRuleContent(onSeek = { seeks.add(it) })

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG).performTouchInput {
            down(Offset(width * 0.2f, centerY))
            moveBy(Offset(viewConfiguration.touchSlop * 2, 0f))
            moveTo(Offset(width * 0.8f, centerY))
        }

        assertThat(seeks).isEmpty()
        assertThat(waveformProgress()).isWithin(0.05f).of(0.8f)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG)
            .performTouchInput { up() }

        assertThat(seeks).hasSize(1)
        assertThat(seeks.single()).isWithin(0.05f).of(0.8f)
    }

    @Test
    fun `test that onSeek is not invoked when a vertical swipe on the waveform scrolls the parent`() {
        val onSeek = mock<(Float) -> Unit>()
        composeRule.setContent {
            Column(
                modifier = Modifier
                    .height(200.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                VoiceClipMessageView(isMine = true, timestamp = "00:49", onSeek = onSeek)
                Spacer(modifier = Modifier.height(1000.dp))
            }
        }

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG).performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(0f, -viewConfiguration.touchSlop)) }
            up()
        }

        verify(onSeek, never()).invoke(any())
    }

    @Test
    fun `test that onSeek is invoked once when the waveform is tapped`() {
        val onSeek = mock<(Float) -> Unit>()
        initComposeRuleContent(onSeek = onSeek)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG)
            .performTouchInput { click(center) }

        verify(onSeek, times(1)).invoke(any())
    }

    @Test
    fun `test that waveform shows the seek position until play progress changes when the waveform is tapped`() {
        var playProgress by mutableStateOf<Float?>(0.1f)
        composeRule.setContent {
            VoiceClipMessageView(isMine = true, timestamp = "00:49", playProgress = playProgress)
        }

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG)
            .performTouchInput { click(percentOffset(0.75f, 0.5f)) }
        composeRule.waitForIdle()

        assertThat(waveformProgress()).isWithin(0.05f).of(0.75f)

        playProgress = 0.74f
        composeRule.waitForIdle()

        assertThat(waveformProgress()).isEqualTo(0.74f)
    }

    @Test
    fun `test that waveform shows the seek position until play progress changes when the set progress action is performed`() {
        var playProgress by mutableStateOf<Float?>(0.1f)
        composeRule.setContent {
            VoiceClipMessageView(isMine = true, timestamp = "00:49", playProgress = playProgress)
        }

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.3f) }
        composeRule.waitForIdle()

        assertThat(waveformProgress()).isEqualTo(0.3f)

        playProgress = 0.2f
        composeRule.waitForIdle()

        assertThat(waveformProgress()).isEqualTo(0.2f)
    }

    @Test
    fun `test that waveform shows play progress when interaction is disabled after a seek`() {
        var interactionEnabled by mutableStateOf(true)
        composeRule.setContent {
            VoiceClipMessageView(
                isMine = true,
                timestamp = "00:49",
                playProgress = 0.1f,
                interactionEnabled = interactionEnabled,
            )
        }

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.6f) }
        composeRule.waitForIdle()
        interactionEnabled = false
        composeRule.waitForIdle()

        assertThat(waveformProgress()).isEqualTo(0.1f)
    }

    @Test
    fun `test that onSeek is not invoked when the voice clip is loading`() {
        val onSeek = mock<(Float) -> Unit>()
        initComposeRuleContent(loadProgress = 0.5f, onSeek = onSeek)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG)
            .performTouchInput { click(center) }

        verify(onSeek, never()).invoke(any())
    }

    @Test
    fun `test that onSeek is not invoked when interaction is not enabled`() {
        val onSeek = mock<(Float) -> Unit>()
        initComposeRuleContent(interactionEnabled = false, onSeek = onSeek)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG)
            .performTouchInput { click(center) }

        verify(onSeek, never()).invoke(any())
    }

    @Test
    fun `test that onSeek is not invoked when the voice clip does not exist`() {
        val onSeek = mock<(Float) -> Unit>()
        initComposeRuleContent(exists = false, onSeek = onSeek)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG)
            .performTouchInput { click(center) }

        verify(onSeek, never()).invoke(any())
    }

    @Test
    fun `test that paused transfers warning is shown when showPausedTransfersWarning is true`() {
        initComposeRuleContent(showPausedTransfersWarning = true)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PAUSED_TRANSFERS_WARNING_TAG)
            .assertExists()
        composeRule.onNodeWithText(sharedR.string.manual_resume_alert).assertExists()
    }

    @Test
    fun `test that paused transfers warning is not shown when showPausedTransfersWarning is false`() {
        initComposeRuleContent(showPausedTransfersWarning = false)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PAUSED_TRANSFERS_WARNING_TAG)
            .assertDoesNotExist()
    }

    private fun waveformProgress(): Float =
        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG)
            .fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo]
            .current

    private fun initComposeRuleContent(
        timestamp: String? = "00:49",
        isPlaying: Boolean = false,
        loadProgress: Float? = null,
        exists: Boolean = true,
        interactionEnabled: Boolean = true,
        showPausedTransfersWarning: Boolean = false,
        onPlayClicked: () -> Unit = {},
        onSeek: (Float) -> Unit = {},
    ) {
        composeRule.setContent {
            VoiceClipMessageView(
                isMine = true,
                timestamp = timestamp,
                isPlaying = isPlaying,
                loadProgress = loadProgress,
                exists = exists,
                interactionEnabled = interactionEnabled,
                showPausedTransfersWarning = showPausedTransfersWarning,
                onPlayClicked = onPlayClicked,
                onSeek = onSeek,
            )
        }
    }
}
