package mega.privacy.android.feature.chat.components.message.voiceclip

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot tests for [VoiceClipMessageView], covering own and other messages while paused and
 * while playing, the upload state with the paused transfers warning, and a missing voice clip.
 */
class VoiceClipMessageViewScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VoiceClipMessageViewMine() {
        VoiceClip(isMine = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VoiceClipMessageViewOther() {
        VoiceClip(isMine = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VoiceClipMessageViewMinePlaying() {
        VoiceClip(isMine = true, isPlaying = true, playProgress = 0.5f, timestamp = "00:24")
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VoiceClipMessageViewOtherPlaying() {
        VoiceClip(isMine = false, isPlaying = true, playProgress = 0.5f, timestamp = "00:24")
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VoiceClipMessageViewUploadingWithPausedWarning() {
        VoiceClip(
            isMine = true,
            loadProgress = 0.5f,
            pausedTransfersWarning = "Transfers paused. Tap to resume.",
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VoiceClipMessageViewNotExists() {
        VoiceClip(isMine = true, exists = false, timestamp = null)
    }

    @Composable
    private fun VoiceClip(
        isMine: Boolean,
        isPlaying: Boolean = false,
        playProgress: Float? = null,
        loadProgress: Float? = null,
        exists: Boolean = true,
        timestamp: String? = "00:49",
        pausedTransfersWarning: String? = null,
    ) {
        AndroidThemeForPreviews {
            Box(modifier = Modifier.padding(8.dp)) {
                VoiceClipMessageView(
                    isMine = isMine,
                    timestamp = timestamp,
                    isPlaying = isPlaying,
                    playProgress = playProgress,
                    loadProgress = loadProgress,
                    exists = exists,
                    pausedTransfersWarning = pausedTransfersWarning,
                )
            }
        }
    }
}
