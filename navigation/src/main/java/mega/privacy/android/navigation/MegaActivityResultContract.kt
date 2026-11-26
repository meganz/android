package mega.privacy.android.navigation

import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract
import mega.privacy.android.domain.entity.node.AddVideoToPlaylistResult
import mega.privacy.android.domain.entity.node.NameCollision
import mega.privacy.android.domain.entity.node.chat.SendToChatResult
import mega.privacy.android.navigation.camera.CameraArg

/**
 * Centralized interface for all activity result contracts used in the MEGA application.
 *
 * Provides type-safe contracts for handling various user interactions and navigation flows
 * using the AndroidX Activity Result API.
 *
 * @see ActivityResultContract
 * @see SendToChatResult
 */
interface MegaActivityResultContract {

    /**
     * Contract for the legacy file versions screen. The screen deletes the previous versions
     * itself, so it has no result.
     *
     * @return [ActivityResultContract] with input type [Long] (file handle) and no output
     */
    val versionsFileActivityResultContract: ActivityResultContract<Long, Unit>

    /**
     * Contract for the Compose implementation of the file versions screen. The input is the same
     * as [versionsFileActivityResultContract]. The screen deletes the previous versions itself,
     * so it has no result.
     *
     * @return [ActivityResultContract] with input type [Long] (file handle) and no output
     */
    val versionsFileComposeActivityResultContract: ActivityResultContract<Long, Unit>

    /**
     * Contract for selecting destination folder for move operations.
     *
     * @return [ActivityResultContract] with input type [LongArray] (node handles to move)
     *         and output type [Pair<LongArray, Long>?] (node handles and target folder handle)
     */
    val selectFolderToMoveActivityResultContract: ActivityResultContract<LongArray, Pair<LongArray, Long>?>

    /**
     * Contract for selecting destination folder for copy operations.
     *
     * @return [ActivityResultContract] with input type [LongArray] (node handles to copy)
     *         and output type [Pair<LongArray, Long>?] (node handles and target folder handle)
     */
    val selectFolderToCopyActivityResultContract: ActivityResultContract<LongArray, Pair<LongArray, Long>?>

    /**
     * Contract for sending files/folders to chat conversations.
     *
     * @return [ActivityResultContract] with input type [LongArray] (node handles to send)
     *         and output type [SendToChatResult?] (result containing node, chat, and user handles)
     */
    val sendToChatActivityResultContract: ActivityResultContract<LongArray, SendToChatResult?>

    /**
     * Contract for hidden nodes onboarding process.
     *
     * @return [ActivityResultContract] with input type [Boolean] (onboarding state)
     *         and output type [Boolean] (onboarding completion status)
     */
    @Deprecated("Migrate to Nav 3 to access this activity")
    val hiddenNodeOnboardingActivityResultContract: ActivityResultContract<Boolean, Boolean>

    /**
     * Contract for in-app camera functionality.
     */
    val inAppCameraResultContract: ActivityResultContract<CameraArg, Uri?>

    /**
     * Contract for handling name collisions in file operations.
     *
     * @return [ActivityResultContract] with input type [ArrayList<NameCollision>] (list of name collisions)
     *         and output type [String?] (resulting file name or null if no resolution was made)
     */
    val nameCollisionActivityContract: ActivityResultContract<ArrayList<NameCollision>, String?>

    /**
     * Contract for opening a multiple documents and persisting their URIs.
     */
    val openMultipleDocumentsPersistable: ActivityResultContract<Array<String>, List<@JvmSuppressWildcards Uri>>

    /**
     * Contract for add to in file operations.
     */
    val addToAlbumResultContract: ActivityResultContract<Pair<Array<Long>, Int>, String?>

    /**
     * Contract for adding a video to a playlist.
     */
    val videoToPlaylistActivityContract: ActivityResultContract<Long, AddVideoToPlaylistResult?>
}