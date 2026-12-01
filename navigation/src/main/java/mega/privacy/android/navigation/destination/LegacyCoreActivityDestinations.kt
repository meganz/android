package mega.privacy.android.navigation.destination

import android.os.Parcelable
import androidx.annotation.Keep
import androidx.navigation3.runtime.NavKey
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.entity.texteditor.TextEditorMode
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.contract.navkey.NoNodeNavKey
import mega.privacy.android.navigation.contract.navkey.NoSessionNavKey
import mega.privacy.android.navigation.payment.QuotaWarningTrigger
import mega.privacy.android.navigation.payment.QuotaWarningType
import mega.privacy.android.navigation.payment.SubscriptionOfferSource
import mega.privacy.android.navigation.payment.UpgradeAccountSource

@Serializable
@Parcelize
data object OverDiskQuotaPaywallWarningNavKey : NavKey, Parcelable

/**
 * My account route args. It is a [NoNodeNavKey] so that it stays reachable without a root node,
 * which the SDK cannot provide while the device is offline. The screen reads the account details
 * that the app holds in memory, and shows its offline state when they are missing.
 */
@Serializable
@Parcelize
data class MyAccountNavKey(
    val action: String? = null,
    val link: String? = null,
    val resultCode: Int = -1,
) : NoNodeNavKey, Parcelable {
    override fun toString() =
        "MyAccountNavKey(action=$action, hasLink=${link != null}, resultCode=$resultCode)"
}

/**
 * Achievements route args. It is a [NoNodeNavKey] so that it stays reachable without a root node,
 * which the SDK cannot provide while the device is offline.
 */
@Serializable
data object AchievementNavKey : MainNavItemNavKey, NoNodeNavKey

@Serializable
data class WebSiteNavKey(
    val url: String,
    val isBrowserLink: Boolean = false,
) : NoSessionNavKey.Optional {
    override fun toString() = "WebSiteNavKey(isBrowserLink=$isBrowserLink)"
}

/**
 * Opens a MEGA web link in a Custom Tab, or in a browser if no browser supports Custom Tabs.
 * If no browser can open the link, the link opens in the in-app web view.
 *
 * @property url MEGA web link. It can contain a link key.
 */
@Serializable
data class CustomTabNavKey(val url: String) : NoSessionNavKey.Optional {
    override fun toString() = "CustomTabNavKey"
}

/**
 * Contacts route args. It is a [NoNodeNavKey] so that it stays reachable without a root node,
 * which the SDK cannot provide while the device is offline. Contacts are read from the local
 * database, so the list is shown from the cache.
 */
@Serializable
@Parcelize
data object ContactsNavKey : MainNavItemNavKey, NoNodeNavKey, Parcelable

@Serializable
@Parcelize
data class ContactRequestsNavKey(val navType: NavType) : NavKey, Parcelable {
    @Keep
    enum class NavType {
        SentRequests,
        ReceivedRequests,
    }
}


/**
 * Navigation key for ChatHostActivity
 * Supports all variations of intent extras used to launch ChatHostActivity
 *
 * @param chatId Chat ID to open (required if openChatList is false)
 * @param action Intent action string (e.g., ACTION_CHAT_SHOW_MESSAGES)
 * @param link Chat link if opened from a link
 * @param snackbarText Text to show in snackbar
 * @param messageId Message ID
 * @param isOverQuota Over quota indicator
 * @param openChatList True to open chat list instead of specific chat
 * @param createNewChat True if the Chat List screen should open with the Create New Chat flow
 * @param flags Intent flags (e.g., FLAG_ACTIVITY_NEW_TASK, FLAG_ACTIVITY_CLEAR_TOP)
 */
@Serializable
@Parcelize
data class ChatNavKey(
    val chatId: Long,
    val action: String? = null,
    val link: String? = null,
    val snackbarText: String? = null,
    val messageId: Long? = null,
    val isOverQuota: Int? = null,
) : NoSessionNavKey.Optional, Parcelable {
    override fun toString() = "ChatNavKey(chatId=$chatId, action=$action, " +
            "hasLink=${link != null}, hasSnackbarText=${snackbarText != null}, " +
            "messageId=$messageId, isOverQuota=$isOverQuota)"

    companion object {
        @Deprecated("Use NavKeys instead")
        const val LEGACY_CHAT_ID: String = "CHAT_ID"

        @Deprecated("Use NavKeys instead")
        const val LEGACY_MESSAGE_ID: String = "messageId"
    }
}

/**
 * Navigation key for opening a chat showing its messages.
 *
 * The "show messages" action is implicit, so callers only need to provide the
 * chat id. Prefer this over [ChatNavKey] with an explicit action string.
 *
 * @param chatId Chat ID to open.
 * @param openFromList When true, the chat list is placed beneath the chat room so pressing back
 * from the room returns to the list. Use when opening a chat outside the list context (e.g. from a
 * notification) where the list would otherwise not be on the back stack.
 */
@Serializable
@Parcelize
data class ShowChatMessagesNavKey(
    val chatId: Long,
    val openFromList: Boolean = false,
) : NoSessionNavKey.Optional, Parcelable

/**
 * Navigation key for Chat List
 *
 * @param createNewChat True if the Chat List screen should open with the Create New Chat flow
 * @param showMeetingTab True to open the Chat List with the Meetings tab selected
 */
@Serializable
@Parcelize
/**
 * Navigation key for the chat list.
 *
 * It is a [NoNodeNavKey] so that the chat list stays reachable without a root node, which the SDK
 * cannot fetch while offline. The marker is a static type check in
 * `PendingBackStackNavigationHandler`, so it cannot be put behind a feature flag; the screen is
 * safe to show in that state because it reads the chat cache rather than the node tree.
 */
data class ChatListNavKey(
    val createNewChat: Boolean = false,
    val showMeetingTab: Boolean = false,
) : NoNodeNavKey, MainNavItemNavKey, Parcelable

/**
 * Navigation key for ManageChatHistoryActivity
 *
 * @param chatId Chat ID of the chat or meeting room (required)
 * @param email Email of the current user (optional)
 */
@Serializable
@Parcelize
data class ManageChatHistoryNavKey(
    val chatId: Long,
    val email: String? = null,
) : NavKey, Parcelable {
    override fun toString() = "ManageChatHistoryNavKey(chatId=$chatId, hasEmail=${email != null})"
}

@Serializable
data class AddContactToShareNavKey(
    val nodeHandle: List<Long>,
) : NavKey {
    companion object Companion {
        const val KEY = "extra_contacts"
    }
}

/**
 * Navigation key for the contact info screen.
 *
 * @param email Email of the contact, or null when opening from a 1:1 chat.
 * @param chatId Id of the 1:1 chat with the contact, or null when opening by email.
 */
@Serializable
data class ContactInfoNavKey(
    val email: String? = null,
    val chatId: Long? = null,
) : NavKey {
    init {
        require(email != null || chatId != null) { "Either email or chatId must be provided" }
    }

    override fun toString() = "ContactInfoNavKey(hasEmail=${email != null}, chatId=$chatId)"
}

/**
 * Navigation key for the information screen of a group chat (GroupChatInfoActivity).
 *
 * @param chatId Id of the group chat.
 */
@Serializable
data class GroupChatInfoNavKey(val chatId: Long) : NavKey

/**
 * Navigation key for the information screen of a note to self chat or of a pending scheduled
 * meeting (ChatInfoActivity).
 *
 * @param chatId Id of the chat.
 * @param scheduledMeetingId Id of the scheduled meeting, or null for a note to self chat.
 */
@Serializable
data class ChatInfoNavKey(
    val chatId: Long,
    val scheduledMeetingId: Long? = null,
) : NavKey

/**
 * Navigation key for the node attachment history screen (NodeAttachmentHistoryActivity) showing
 * the files shared in a chat.
 *
 * @param chatId Id of the chat whose shared files are shown.
 */
@Serializable
data class NodeAttachmentHistoryNavKey(val chatId: Long) : NavKey

/**
 * Navigation key for the list of folders a contact shares with the user.
 *
 * @param email Email of the contact.
 */
@Serializable
data class ContactSharedFoldersNavKey(val email: String) : NavKey {
    override fun toString() = "ContactSharedFoldersNavKey()"
}

@Serializable
data class FileContactInfoNavKey(
    val folderHandle: Long,
    val folderName: String,
) : NavKey {
    override fun toString() = "FileContactInfoNavKey(folderHandle=$folderHandle)"
}

@Serializable
data class TestPasswordNavKey(
    val wrongPasswordCounter: Int = 0,
    val isTestPasswordMode: Boolean = false,
    val isLogoutMode: Boolean = false,
) : NavKey

@Serializable
data class OfflineInfoNavKey(val handle: String) : NavKey

/**
 * Navigation key for the tags screen (TagsActivity) of the given node.
 *
 * @param nodeHandle The node handle whose tags are shown/edited.
 */
@Serializable
data class TagsNavKey(val nodeHandle: Long) : NavKey

/**
 * Navigation key for the version-history screen (VersionsFileActivity) of the given file.
 *
 * @param nodeHandle The file node handle whose versions are shown.
 */
@Serializable
data class VersionsFileNavKey(val nodeHandle: Long) : NavKey

@Serializable
data class AuthenticityCredentialsNavKey(
    val email: String,
    val isIncomingShares: Boolean,
) : NavKey {
    override fun toString() = "AuthenticityCredentialsNavKey(isIncomingShares=$isIncomingShares)"
}

@Serializable
@Parcelize
enum class SyncTab : Parcelable {
    FOLDERS,
    STALLED_ISSUES,
    SOLVED_ISSUES,
}

@Serializable
@Parcelize
data class SyncListNavKey(
    val initialTab: SyncTab = SyncTab.FOLDERS,
) : NavKey, Parcelable

@Serializable
data class SyncNewFolderNavKey(
    val syncType: SyncType = SyncType.TYPE_TWOWAY,
    val isFromDeviceCenter: Boolean = false,
    val remoteFolderHandle: Long? = null,
    val remoteFolderName: String? = null,
) : NavKey {
    override fun toString() = "SyncNewFolderNavKey(syncType=$syncType, " +
            "isFromDeviceCenter=$isFromDeviceCenter, remoteFolderHandle=$remoteFolderHandle)"
}

/**
 * The exclusions of one sync, for a caller outside the sync feature that knows only the sync id.
 * The sync feature reads the local root of the sync.
 *
 * @property syncId The id of the sync
 */
@Serializable
data class SyncExclusionsNavKey(
    val syncId: Long,
) : NavKey

@Serializable
data class SyncSelectStopBackupDestinationNavKey(
    val folderName: String? = null,
) : NavKey {
    override fun toString() = "SyncSelectStopBackupDestinationNavKey()"
}

@Serializable
data object SyncMegaPickerNavKey : NavKey

/**
 * Bottom sheet listing the resolutions available for a stalled sync issue.
 *
 * @param issueId id of the stalled issue. The issue itself is resolved from the shared
 * stalled issues state rather than carried whole, so the key stays serializable.
 * @param syncId id of the sync whose issues the sheet and the dialog read; null for every sync.
 */
@Serializable
data class SyncStalledIssueResolutionNavKey(
    val issueId: String,
    val syncId: Long? = null,
) : NavKey

/**
 * Dialog asking whether a chosen resolution applies to one issue or to all of them.
 *
 * @param issueId id of the stalled issue being resolved
 * @param actionType name of the selected resolution action. The type is internal to the sync
 * feature, so it travels as its enum name and is resolved at the destination.
 * @param syncId id of the sync whose issues the sheet and the dialog read; null for every sync.
 */
@Serializable
data class SyncApplyToAllNavKey(
    val issueId: String,
    val actionType: String,
    val syncId: Long? = null,
) : NavKey

@Serializable
@Parcelize
data class UpgradeAccountNavKey(
    val isUpgrade: Boolean = true,
    val isNewAccount: Boolean = false,
    val source: UpgradeAccountSource = UpgradeAccountSource.UNKNOWN,
) : NavKey, Parcelable

/**
 * Full-screen promo for the recommended discounted plan (DSN-3130 offer landing screen), opened
 * with a slide-up-from-bottom transition.
 *
 * @property source how the screen was opened; reported to analytics
 */
@Serializable
data class SubscriptionOfferNavKey(
    val source: SubscriptionOfferSource,
) : NavKey

/**
 * Downloading and streaming from a public link hit the transfer quota without a session, so the
 * warning is shown to anonymous users too; the screen then upsells plans and routes both of its
 * actions through login.
 */
@Serializable
@Parcelize
data class QuotaWarningUpgradeNavKey(
    val type: QuotaWarningType,
    val trigger: QuotaWarningTrigger,
) : NoSessionNavKey.Optional, Parcelable

@Serializable
@Parcelize
data class FileStorageNavKey(
    val uriPath: String?,
    val highlightedFiles: List<String> = emptyList(),
) : NoSessionNavKey.Optional, Parcelable {
    override fun toString() = "FileStorageNavKey(hasUriPath=${uriPath != null}, " +
            "highlightedFileCount=${highlightedFiles.size})"
}

@Serializable
@Parcelize
data class LegacyZipBrowserNavKey(
    val zipFilePath: String?,
) : NoSessionNavKey.Optional, Parcelable {
    override fun toString() = "LegacyZipBrowserNavKey()"
}

@Serializable
data object LegacyExportRecoveryKeyNavKey : NavKey

@Serializable
data class AlbumContentPreviewNavKey(
    val albumId: Long?,
    val photoId: Long,
    val albumType: String,
    val sortType: String,
    val title: String,
    val anchorIndex: Int = 0,
    val totalCount: Int = 0,
) : NavKey {
    override fun toString() = "AlbumContentPreviewNavKey(albumId=$albumId, photoId=$photoId, " +
            "albumType=$albumType, sortType=$sortType, anchorIndex=$anchorIndex, " +
            "totalCount=$totalCount)"
}

@Serializable
data class AlbumImportPreviewNavKey(
    val photoId: Long,
    val albumLink: String? = null,
) : NoSessionNavKey.Optional {
    override fun toString() =
        "AlbumImportPreviewNavKey(photoId=$photoId, hasLink=${albumLink != null})"
}

/**
 * Starts the slideshow of an album link.
 *
 * @property autoplay the value of the `autoplay` parameter of the album link
 */
@Serializable
data class AlbumImportSlideshowNavKey(
    val albumLink: String?,
    val autoplay: String,
) : NoSessionNavKey.Optional {
    override fun toString() = "AlbumImportSlideshowNavKey(hasLink=${albumLink != null})"
}

@Serializable
data class LegacyAlbumCoverSelectionNavKey(val albumId: Long) : NavKey {
    companion object Companion {
        const val MESSAGE = "extra_message"
    }
}

@Serializable
data class LegacyPhotoSelectionNavKey(
    val albumId: Long,
    val selectionMode: Int,
    val captureResult: Boolean = true,
) : NavKey {
    companion object Companion {
        const val RESULT = "extra_result"
    }
}

@Serializable
data class AlbumGetLinkNavKey(val albumId: Long) : NavKey

@Serializable
data class AlbumGetMultipleLinksNavKey(val albumIds: Set<Long>) : NavKey

/**
 * Opens the image viewer for an image that another app sends to MEGA.
 *
 * The image has no MEGA node, so this destination opens without a session.
 *
 * @property localFilePath the path of the copy of the image in the app cache
 * @property copyUri the app FileProvider uri of the copy; "Save to Cloud Drive" uploads from it
 * @property mimeType the MIME type of the image
 */
@Serializable
data class ExternalImageViewerNavKey(
    val localFilePath: String,
    val copyUri: String,
    val mimeType: String,
) : NoSessionNavKey.Optional {
    override fun toString() = "ExternalImageViewerNavKey(mimeType=$mimeType)"
}

/**
 * Opens the legacy image viewer.
 *
 * @property nodeIds the IDs of the nodes that the image viewer pages through. This field is not
 * serialized, because the list has no size limit and the saved back stack goes through a Binder
 * transaction, which can fail with `TransactionTooLargeException`. The entry reads the list once
 * and then removes the key, so a key restored from saved state has no list.
 */
@Serializable
data class LegacyImageViewerNavKey(
    val nodeHandle: Long,
    val parentNodeHandle: Long,
    val nodeSourceType: Int? = null,
    @Transient val nodeIds: List<Long>? = null,
    val isInShare: Boolean = false,
    val url: String? = null,
    val bucketId: String? = null,
    val preserveNodeIdsOrder: Boolean = false,
) : NoSessionNavKey.Optional {
    override fun toString() = "LegacyImageViewerNavKey(nodeHandle=$nodeHandle, " +
            "parentNodeHandle=$parentNodeHandle, nodeSourceType=$nodeSourceType, " +
            "nodeIdCount=${nodeIds?.size}, isInShare=$isInShare, hasUrl=${url != null}, " +
            "hasBucketId=${bucketId != null}, preserveNodeIdsOrder=$preserveNodeIdsOrder)"
}

/**
 * Opens the image viewer on an image in a chat. The user can swipe between the images of the
 * given messages.
 *
 * @property chatId Id of the chat.
 * @property nodeHandle Handle of the node of the image that the viewer shows first. The viewer
 * finds its first image by the node, not by the message.
 * @property messageIds Ids of the attachment messages with the images to show. Messages that
 * have no image are ignored. This field is not serialized, because the list has no size limit and
 * the saved back stack goes through a Binder transaction, which can fail with
 * `TransactionTooLargeException`. The entry reads the list once and then removes the key, so a key
 * restored from saved state has an empty list.
 */
@Serializable
data class LegacyChatImageViewerNavKey(
    val chatId: Long,
    val nodeHandle: Long,
    @Transient val messageIds: List<Long> = emptyList(),
) : NavKey

/**
 * Single NavKey for all text editor entry points (cloud node, local/zip file, chat attachment).
 * Branch in the destination by: chatId != null -> chat; localPath != null -> local file; else -> cloud node.
 */
@Serializable
@Parcelize
data class LegacyTextEditorNavKey(
    val nodeHandle: Long? = null,
    val mode: String = TextEditorMode.View.value,
    val nodeSourceType: Int? = null,
    val fileName: String? = null,
    /** When true (e.g. new text file from Home), matches legacy home-page flag for uploads. */
    val fromHome: Boolean = false,
    val localPath: String? = null,
    val chatId: Long? = null,
    val messageId: Long? = null,
    /** Public file link URL; when set the editor resolves the node from this URL. */
    val publicUrl: String? = null,
    /** Serialized node string for public file links; used by the legacy TextEditorActivity. */
    val serializedNode: String? = null,
    /** Folder link URL the open file belongs to; only reopens it after authentication. */
    val folderLinkUrl: String? = null,
) : NoSessionNavKey.Optional, Parcelable {
    override fun toString() = "LegacyTextEditorNavKey(nodeHandle=$nodeHandle, mode=$mode, " +
            "nodeSourceType=$nodeSourceType, fromHome=$fromHome, " +
            "hasLocalPath=${localPath != null}, chatId=$chatId, messageId=$messageId, " +
            "hasPublicUrl=${publicUrl != null}, hasSerializedNode=${serializedNode != null}, " +
            "hasFolderLinkUrl=${folderLinkUrl != null})"
}

@Serializable
data class LegacyMediaPlayerNavKey(
    val nodeHandle: Long,
    val nodeContentUri: NodeContentUri,
    val nodeSourceType: Int? = null,
    val sortOrder: SortOrder = SortOrder.ORDER_NONE,
    val isFolderLink: Boolean = false,
    val fileName: String,
    val parentHandle: Long,
    val fileHandle: Long,
    val fileTypeInfo: FileTypeInfo,
    val isMediaQueueAvailable: Boolean = true,
    // Not serialized: the search results have no size limit, and the saved back stack goes
    // through a Binder transaction.
    @Transient val searchedItems: List<Long>? = null,
    val nodeHandles: List<Long>? = null,
    val mediaQueueTitle: String? = null,
    val collectionTitle: String? = null,
    val collectionId: Long? = null,
    val chatId: Long? = null,
    val msgId: Long? = null,
    val publicLinkUrl: String? = null,
    val localFilePath: String? = null,
    /**
     * Resume the opened audio item from its saved position whatever its length and however
     * close to the end it was left, as long as a position was kept.
     */
    val resumeFromSavedPosition: Boolean = false,
) : NoSessionNavKey.Optional {
    override fun toString() = "LegacyMediaPlayerNavKey(nodeHandle=$nodeHandle, " +
            "contentType=${nodeContentUri::class.simpleName}, nodeSourceType=$nodeSourceType, " +
            "sortOrder=$sortOrder, isFolderLink=$isFolderLink, parentHandle=$parentHandle, " +
            "fileHandle=$fileHandle, fileType=${fileTypeInfo::class.simpleName}, " +
            "isMediaQueueAvailable=$isMediaQueueAvailable, " +
            "searchedItemCount=${searchedItems?.size}, nodeHandleCount=${nodeHandles?.size}, " +
            "collectionId=$collectionId, chatId=$chatId, msgId=$msgId, " +
            "hasPublicLink=${publicLinkUrl != null}, " +
            "hasLocalFilePath=${localFilePath != null}, " +
            "resumeFromSavedPosition=$resumeFromSavedPosition)"
}

@Serializable
data object VideoSectionNavKey : NavKey

@Serializable
data class MediaTimelinePhotoPreviewNavKey(
    val id: Long,
    val sortType: String,
    val filterType: String,
    val mediaSource: String,
    val anchorIndex: Int = 0,
    val totalCount: Int = 0,
    val anchorThumbnailPath: String? = null,
    val sortOrder: String = "",
) : NavKey {
    override fun toString() = "MediaTimelinePhotoPreviewNavKey(id=$id, sortType=$sortType, " +
            "filterType=$filterType, mediaSource=$mediaSource, anchorIndex=$anchorIndex, " +
            "totalCount=$totalCount, hasAnchorThumbnail=${anchorThumbnailPath != null}, " +
            "sortOrder=$sortOrder)"
}

@Serializable
data class LegacyAddToAlbumActivityNavKey(
    val photoIds: List<Long>,
    val viewType: Int, // 0 => Album, 1 => Albums & Playlists
) : NavKey {

    companion object {
        const val ADD_TO_ALBUM_RESULT = "ADD_TO_ALBUM_RESULT"
    }
}

@Serializable
data class LegacySettingsCameraUploadsActivityNavKey(
    val isShowHowToUploadPrompt: Boolean = false,
) : NavKey

/**
 * Navigation key for the Camera backup permissions screen, shown when the user attempts to
 * enable Camera uploads while the required media permissions have not been granted yet.
 */
@Serializable
data object CameraBackupPermissionsNavKey : NavKey

/**
 * Navigation key for GetLinkActivity that handles legacy navigation.
 *
 * @param handles List of node handles to get their links. If empty, the navigation destination will skip launching the Activity.
 */
@Serializable
data class GetLinkNavKey(
    val handles: List<Long> = emptyList(),
) : NavKey

@Serializable
data class LegacyVideoToPlaylistNavKey(
    val nodeHandle: Long,
) : NavKey {
    companion object {
        const val ADD_VIDEO_TO_PLAYLIST_RESULT = "ADD_VIDEO_TO_PLAYLIST_RESULT"
    }
}

@Serializable
data class ContactAttachmentNavKey(
    val chatId: Long,
    val messageId: Long,
) : NavKey

@Serializable
data object BusinessExpiredAlertNavKey : NavKey

@Serializable
data class LeftMeetingNavKey(
    val callEndedDueToFreePlanLimits: Boolean = false,
    val callEndedDueToTooManyParticipants: Boolean = false,
) : NoSessionNavKey.Optional

@Serializable
data class FileExplorerNavKey(
    val action: String,
    val shareUri: String? = null,
    val mimeType: String? = null,
) : NavKey {
    override fun toString() =
        "FileExplorerNavKey(action=$action, hasShareUri=${shareUri != null}, mimeType=$mimeType)"

    companion object {
        const val RESULT_FOLDER_HANDLE = "result_folder_handle"
    }
}

/**
 * Audio section route args. It is a [NoNodeNavKey] so that the section stays reachable without a
 * root node, which the SDK cannot provide while the device is offline.
 *
 * This key only forwards to `AudioNavKey`, which must carry the same marker, because the
 * navigation handler applies the root node condition to every destination it receives.
 */
@Serializable
data object AudioSectionNavKey : NoNodeNavKey
