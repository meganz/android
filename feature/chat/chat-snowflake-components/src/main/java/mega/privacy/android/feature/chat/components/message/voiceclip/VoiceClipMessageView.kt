package mega.privacy.android.feature.chat.components.message.voiceclip

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.indicators.ProgressBarIndicator
import mega.android.core.ui.preview.BooleanProvider
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.feature.chat.components.ChatBubble
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Chat message for a voice clip.
 *
 * The message shows a play or pause button, a waveform that shows the play progress, and the
 * [timestamp]. The user can tap or drag horizontally on the waveform to seek. While
 * [loadProgress] is not null, a translucent overlay and a linear progress bar cover the message,
 * and the play button and the waveform do not respond.
 *
 * When the voice clip does not exist, the message shows a disabled style. The play button still
 * responds, so that the caller can tell the user why the clip cannot play.
 *
 * @param isMine True when the message was sent by the current user.
 * @param timestamp Text at the end of the message: usually the total duration while paused and
 * the elapsed time while playing. When null, a placeholder shows.
 * @param modifier [Modifier] of the message bubble.
 * @param isPlaying True when the voice clip plays. The button then shows the pause icon.
 * @param playProgress Play progress from 0 to 1, or null when the voice clip has not started.
 * @param loadProgress Load progress from 0 to 1, or null when the voice clip is loaded.
 * @param exists False when the voice clip file is not available.
 * @param interactionEnabled False to ignore clicks and seeks, for example while the message list
 * is in selection mode.
 * @param showPausedTransfersWarning True to show a warning below the message that tells the user
 * that transfers are paused.
 * @param onPlayClicked Called when the user clicks the play or pause button.
 * @param onSeek Called one time for each seek gesture on the waveform, with the new progress from
 * 0 to 1: when the user taps the waveform, when the user releases a horizontal drag, or when an
 * accessibility service sets the progress. A vertical drag does not seek.
 */
@Composable
fun VoiceClipMessageView(
    isMine: Boolean,
    timestamp: String?,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    playProgress: Float? = null,
    loadProgress: Float? = null,
    exists: Boolean = true,
    interactionEnabled: Boolean = true,
    showPausedTransfersWarning: Boolean = false,
    onPlayClicked: () -> Unit = {},
    onSeek: (Float) -> Unit = {},
) {
    val isLoading = loadProgress != null
    val isMineStyle = isMine && exists
    Column {
        ChatBubble(
            isMine = isMineStyle,
            modifier = modifier.testTag(VOICE_CLIP_MESSAGE_VIEW_TAG),
        ) {
            Box(modifier = Modifier.height(56.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayButton(
                        isMine = isMineStyle,
                        isPlaying = isPlaying,
                        exists = exists,
                        enabled = interactionEnabled && !isLoading,
                        onClick = onPlayClicked,
                    )
                    VoiceClipWaveform(
                        isMine = isMineStyle,
                        playProgress = playProgress,
                        exists = exists,
                        enabled = interactionEnabled && !isLoading && exists,
                        onSeek = onSeek,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                    MegaText(
                        text = timestamp ?: INVALID_TIMESTAMP,
                        textColor = when {
                            !exists -> TextColor.Disabled
                            isMine -> TextColor.Inverse
                            else -> TextColor.Secondary
                        },
                        style = AppTheme.typography.bodySmall,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .testTag(VOICE_CLIP_MESSAGE_VIEW_TIMESTAMP_TAG),
                    )
                }
                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(DSTokens.colors.background.pageBackground.copy(alpha = 0.5f))
                            .testTag(VOICE_CLIP_MESSAGE_VIEW_OVERLAY_TAG),
                    )
                    ProgressBarIndicator(
                        progressPercentage = (loadProgress ?: 0f) * 100f,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .testTag(VOICE_CLIP_MESSAGE_VIEW_LOAD_PROGRESS_TAG),
                    )
                }
            }
        }

        if (showPausedTransfersWarning) {
            MegaText(
                text = stringResource(sharedR.string.manual_resume_alert),
                style = AppTheme.typography.bodySmall,
                textColor = TextColor.Primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .testTag(VOICE_CLIP_MESSAGE_VIEW_PAUSED_TRANSFERS_WARNING_TAG),
            )
        }
    }
}

@Composable
private fun PlayButton(
    isMine: Boolean,
    isPlaying: Boolean,
    exists: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                color = if (exists) DSTokens.colors.background.blur else DSTokens.colors.button.disabled,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG),
        contentAlignment = Alignment.Center,
    ) {
        MegaIcon(
            imageVector = if (isPlaying) {
                IconPack.Medium.Regular.Solid.Pause
            } else {
                IconPack.Medium.Regular.Solid.Play
            },
            tint = when {
                !exists -> IconColor.Disabled
                isMine -> IconColor.Inverse
                else -> IconColor.OnColor
            },
            contentDescription = stringResource(
                if (isPlaying) {
                    sharedR.string.chat_voice_clip_message_pause_content_description
                } else {
                    sharedR.string.chat_voice_clip_message_play_content_description
                }
            ),
            modifier = Modifier
                .size(24.dp)
                .testTag(
                    if (isPlaying) VOICE_CLIP_MESSAGE_VIEW_PAUSE_ICON_TAG
                    else VOICE_CLIP_MESSAGE_VIEW_PLAY_ICON_TAG
                ),
        )
    }
}

/**
 * Waveform bars that show the play progress and let the user seek.
 *
 * A tap seeks to the tapped position. A horizontal drag moves the bars with the finger and seeks
 * when the finger is released. A vertical drag does not seek, so that a parent list can scroll.
 *
 * After a seek, the bars show the seek position until [playProgress] changes, so that the
 * progress does not jump back before the player applies the seek.
 */
@Composable
private fun VoiceClipWaveform(
    isMine: Boolean,
    playProgress: Float?,
    exists: Boolean,
    enabled: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragProgress by remember { mutableStateOf<Float?>(null) }
    var pendingSeek by remember { mutableStateOf<PendingSeek?>(null) }
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentPlayProgress by rememberUpdatedState(playProgress)
    val visiblePendingSeek = pendingSeek?.takeIf {
        enabled && it.sentAtPlayProgress == playProgress
    }
    val progress = (dragProgress ?: visiblePendingSeek?.progress ?: playProgress ?: 0f)
        .coerceIn(0f, 1f)
    val playedBars = (progress * WAVEFORM_BAR_HEIGHTS.size).toInt()
    val barColor = if (isMine) DSTokens.colors.icon.inverse else DSTokens.colors.text.onColorDisabled

    LaunchedEffect(playProgress, enabled) {
        if (!enabled) dragProgress = null
        if (!enabled || pendingSeek?.sentAtPlayProgress != playProgress) pendingSeek = null
    }

    fun seekTo(target: Float) {
        val newProgress = target.coerceIn(0f, 1f)
        pendingSeek = PendingSeek(progress = newProgress, sentAtPlayProgress = currentPlayProgress)
        currentOnSeek(newProgress)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WAVEFORM_BAR_SPACING),
        modifier = modifier
            .size(width = WAVEFORM_WIDTH, height = 40.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(current = progress, range = 0f..1f)
                if (enabled) {
                    setProgress { target ->
                        seekTo(target)
                        true
                    }
                }
            }
            .then(
                if (enabled) {
                    Modifier.pointerInput(Unit) {
                        fun progressAt(x: Float) = (x / size.width).coerceIn(0f, 1f)
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            val slopChange = awaitHorizontalTouchSlopOrCancellation(
                                pointerId = down.id,
                            ) { change, _ -> change.consume() }
                            if (slopChange != null) {
                                dragProgress = progressAt(slopChange.position.x)
                                val isCompleted = horizontalDrag(slopChange.id) { change ->
                                    change.consume()
                                    dragProgress = progressAt(change.position.x)
                                }
                                val finalProgress = dragProgress
                                dragProgress = null
                                if (isCompleted && finalProgress != null) seekTo(finalProgress)
                            } else {
                                val up = currentEvent.changes.firstOrNull { it.id == down.id }
                                if (up != null && up.changedToUp() && !up.isConsumed) {
                                    up.consume()
                                    seekTo(progressAt(up.position.x))
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
            .testTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG),
    ) {
        WAVEFORM_BAR_HEIGHTS.forEachIndexed { index, height ->
            val alpha = if (index < playedBars) 1f else 0.5f
            Box(
                modifier = Modifier
                    .size(width = WAVEFORM_BAR_WIDTH, height = height.dp)
                    .background(
                        color = if (exists) barColor.copy(alpha = alpha) else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                    )
            )
        }
    }
}

/**
 * Seek [progress] sent to the caller, and the play progress at the time it was sent.
 */
private data class PendingSeek(
    val progress: Float,
    val sentAtPlayProgress: Float?,
)

@CombinedThemePreviews
@Composable
private fun VoiceClipMessageViewPreview(
    @PreviewParameter(BooleanProvider::class) isMine: Boolean,
) {
    AndroidThemeForPreviews {
        VoiceClipMessageView(
            isMine = isMine,
            timestamp = "00:49",
            isPlaying = isMine,
            playProgress = 0.4f.takeIf { isMine },
        )
    }
}

private val WAVEFORM_BAR_HEIGHTS = listOf(
    12, 12, 18, 14, 8, 12, 16, 20, 20, 24, 8, 32, 14, 14, 14,
    12, 12, 12, 12, 12, 12, 12, 12, 12, 12,
)

private val WAVEFORM_BAR_WIDTH = 2.dp

private val WAVEFORM_BAR_SPACING = 2.dp

private val WAVEFORM_END_PADDING = 1.dp

private val WAVEFORM_WIDTH = WAVEFORM_BAR_WIDTH * WAVEFORM_BAR_HEIGHTS.size +
        WAVEFORM_BAR_SPACING * (WAVEFORM_BAR_HEIGHTS.size - 1) +
        WAVEFORM_END_PADDING

internal const val INVALID_TIMESTAMP = "--:--"

/**
 * Test tag for the bubble of a voice clip message.
 */
const val VOICE_CLIP_MESSAGE_VIEW_TAG = "chat_voice_clip_message_view:bubble"

/**
 * Test tag for the play or pause button of a voice clip message.
 */
const val VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG = "chat_voice_clip_message_view:play_button"

/**
 * Test tag for the play icon of a voice clip message, shown while the clip does not play.
 */
const val VOICE_CLIP_MESSAGE_VIEW_PLAY_ICON_TAG = "chat_voice_clip_message_view:play_icon"

/**
 * Test tag for the pause icon of a voice clip message, shown while the clip plays.
 */
const val VOICE_CLIP_MESSAGE_VIEW_PAUSE_ICON_TAG = "chat_voice_clip_message_view:pause_icon"

/**
 * Test tag for the waveform of a voice clip message.
 */
const val VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG = "chat_voice_clip_message_view:waveform"

/**
 * Test tag for the timestamp of a voice clip message.
 */
const val VOICE_CLIP_MESSAGE_VIEW_TIMESTAMP_TAG = "chat_voice_clip_message_view:timestamp"

/**
 * Test tag for the load overlay of a voice clip message.
 */
const val VOICE_CLIP_MESSAGE_VIEW_OVERLAY_TAG = "chat_voice_clip_message_view:overlay"

/**
 * Test tag for the load progress bar of a voice clip message.
 */
const val VOICE_CLIP_MESSAGE_VIEW_LOAD_PROGRESS_TAG = "chat_voice_clip_message_view:load_progress"

/**
 * Test tag for the paused transfers warning below a voice clip message.
 */
const val VOICE_CLIP_MESSAGE_VIEW_PAUSED_TRANSFERS_WARNING_TAG =
    "chat_voice_clip_message_view:paused_transfers_warning"
