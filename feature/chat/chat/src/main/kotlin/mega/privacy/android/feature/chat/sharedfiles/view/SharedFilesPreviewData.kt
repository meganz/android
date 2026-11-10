package mega.privacy.android.feature.chat.sharedfiles.view

import de.palm.composestateevents.consumed
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileMessage
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileSender
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesAvailableActions
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesUiState

/**
 * Sample data for the previews and tests of the chat shared files screen.
 */
internal object SharedFilesPreviewData {

    /**
     * Send time of the first sample message, in seconds: 12 March 2026, 14:05 UTC.
     */
    const val FIRST_TIMESTAMP = 1_773_324_300L

    /**
     * Every action the chat can allow.
     */
    val allActions = SharedFilesAvailableActions(
        canDownload = true,
        canSaveOffline = true,
        canImport = true,
        canForward = true,
        canDelete = true,
    )

    /**
     * Sample messages: one of each sender kind, the first one sent by the current user.
     */
    val messages: ImmutableList<SharedFileMessage> = persistentListOf(
        message(
            messageId = 1L,
            sender = SharedFileSender.Me,
            name = "Quarterly report.pdf",
            type = PdfFileTypeInfo,
            isAvailableOffline = true,
        ),
        message(
            messageId = 2L,
            sender = SharedFileSender.Participant("Jane Smith"),
            name = "Holiday photo.jpg",
            type = StaticImageFileTypeInfo("image/jpeg", "jpg"),
        ),
        message(
            messageId = 3L,
            sender = SharedFileSender.Participant(null),
            name = "Meeting notes.txt",
            type = TextFileTypeInfo("text/plain", "txt"),
        ),
    )

    /**
     * Loaded state with the sample [messages].
     */
    fun data(
        items: ImmutableList<SharedFileMessage> = messages,
        hasMore: Boolean = false,
        isLoadingMore: Boolean = false,
        availableActions: SharedFilesAvailableActions = allActions,
    ) = SharedFilesUiState.Data(
        items = items,
        hasMore = hasMore,
        isLoadingMore = isLoadingMore,
        availableActions = availableActions,
        transferEvent = consumed(),
        nameCollisionEvent = consumed(),
        actionResultEvent = consumed(),
        paywallEvent = consumed,
        openFileEvent = consumed(),
    )

    /**
     * A sample message whose file has the given properties.
     */
    fun message(
        messageId: Long,
        sender: SharedFileSender,
        name: String,
        type: FileTypeInfo,
        isAvailableOffline: Boolean = false,
        isDeletable: Boolean = true,
    ) = SharedFileMessage(
        messageId = messageId,
        sender = sender,
        timestamp = FIRST_TIMESTAMP - messageId * SECONDS_PER_DAY,
        isDeletable = isDeletable,
        file = ChatDefaultFile(
            typedFileNode = PreviewFileNode(
                id = NodeId(messageId * 10),
                name = name,
                type = type,
                isAvailableOffline = isAvailableOffline,
            ),
            chatId = CHAT_ID,
            messageId = messageId,
        ),
    )

    private const val CHAT_ID = 100L
    private const val SECONDS_PER_DAY = 86_400L
}

private data class PreviewFileNode(
    override val id: NodeId,
    override val name: String,
    override val type: FileTypeInfo,
    override val isAvailableOffline: Boolean,
) : TypedFileNode {
    override val parentId = NodeId(0L)
    override val base64Id = ""
    override val restoreId: NodeId? = null
    override val label = 0
    override val nodeLabel = null
    override val isFavourite = false
    override val isMarkedSensitive = false
    override val isSensitiveInherited = false
    override val exportedData = null
    override val isTakenDown = false
    override val isIncomingShare = false
    override val isNodeKeyDecrypted = true
    override val creationTime = 0L
    override val serializedData: String? = null
    override val versionCount = 0
    override val description: String? = null
    override val tags: List<String>? = null
    override val size = 2_457_600L
    override val modificationTime = 0L
    override val thumbnailPath: String? = null
    override val previewPath: String? = null
    override val fullSizePath: String? = null
    override val fingerprint: String? = null
    override val originalFingerprint: String? = null
    override val hasThumbnail = false
    override val hasPreview = false
}
