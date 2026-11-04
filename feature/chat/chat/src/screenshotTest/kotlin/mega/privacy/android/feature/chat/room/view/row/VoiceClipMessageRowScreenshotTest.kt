package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.NodeLabel
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.room.voiceclip.model.VoiceClipUiState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Screenshot tests for the row of a chat room voice clip message.
 */
class VoiceClipMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VoiceClipMessageRowLoadedMine() {
        Row(
            isMine = true,
            voiceClip = loaded(position = null, isPlaying = false, timestamp = "0:30"),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VoiceClipMessageRowPlayingOther() {
        Row(
            isMine = false,
            voiceClip = loaded(position = 12.seconds, isPlaying = true, timestamp = "0:12"),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VoiceClipMessageRowLoadingOther() {
        Row(isMine = false, voiceClip = VoiceClipUiState.Loading(progress = 0.4f))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VoiceClipMessageRowUnavailableMine() {
        Row(isMine = true, voiceClip = VoiceClipUiState.Unavailable)
    }

    private fun loaded(
        position: Duration?,
        isPlaying: Boolean,
        timestamp: String,
    ) = VoiceClipUiState.Loaded(
        duration = 30.seconds,
        position = position,
        isPlaying = isPlaying,
        timestamp = timestamp,
    )

    @Composable
    private fun Row(isMine: Boolean, voiceClip: VoiceClipUiState) {
        val message = VoiceClipMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = true,
            isEditable = false,
            isMine = isMine,
            userHandle = 3L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = null,
            exists = true,
            rowId = 4L,
            fileNode = ChatDefaultFile(
                chatId = 1L,
                messageId = 2L,
                messageIndex = 0,
                typedFileNode = PreviewFileNode,
            ),
            name = "voice_clip.m4a",
            size = 8L,
            duration = 30.seconds,
        )
        AndroidThemeForPreviews {
            VoiceClipMessageRow(
                item = ChatMessageItem.UserMessageItem(
                    message = message,
                    reactions = persistentListOf(),
                    showsForwardIcon = true,
                ),
                message = message,
                voiceClip = voiceClip,
                isSelectMode = false,
                isSelected = false,
                senderAvatar = ChatSenderAvatar(
                    name = "Ann",
                    imageFilePath = null,
                    color = 0xFF00ACC1.toInt(),
                ),
                callbacks = ChatMessageRowCallbacks(
                    onLongClick = {},
                    onSelectionChanged = { _, _ -> },
                    onForwardClick = {},
                    onNotSentClick = {},
                    onReactionClick = { _, _ -> },
                    onReactionLongClick = { _, _ -> },
                    onMoreReactionsClick = {},
                ),
                onShown = {},
                onPlayOrPauseClick = {},
                onSeek = {},
                onUnavailableClick = {},
            )
        }
    }

    private object PreviewFileNode : TypedFileNode {
        override val id = NodeId(5L)
        override val name = "voice_clip.m4a"
        override val parentId = NodeId(0L)
        override val base64Id = "5"
        override val restoreId: NodeId? = null
        override val label = 0
        override val nodeLabel: NodeLabel? = null
        override val isFavourite = false
        override val isMarkedSensitive = false
        override val isSensitiveInherited = false
        override val exportedData = null
        override val isTakenDown = false
        override val isIncomingShare = false
        override val isNodeKeyDecrypted = true
        override val creationTime = 0L
        override val serializedData = null
        override val isAvailableOffline = false
        override val versionCount = 0
        override val description: String? = null
        override val tags: List<String>? = null
        override val size = 8L
        override val modificationTime = 0L
        override val type = AudioFileTypeInfo("audio/mp4", "m4a", 30.seconds)
        override val thumbnailPath: String? = null
        override val previewPath: String? = null
        override val fullSizePath: String? = null
        override val fingerprint: String? = null
        override val originalFingerprint: String? = null
        override val hasThumbnail = false
        override val hasPreview = false
    }
}
