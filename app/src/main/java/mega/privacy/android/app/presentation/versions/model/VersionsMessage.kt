package mega.privacy.android.app.presentation.versions.model

import androidx.annotation.StringRes

/**
 * A message that the versions screen shows
 */
sealed interface VersionsMessage {

    /**
     * A message from one string resource
     *
     * @property resId The string resource
     */
    data class Text(@StringRes val resId: Int) : VersionsMessage

    /**
     * The result of a deletion of versions. The screen shows the deleted count, the failed count,
     * or both on two lines when some deletions failed.
     *
     * @property deletedCount Number of versions that were deleted
     * @property failedCount Number of versions that were not deleted
     */
    data class DeleteResult(val deletedCount: Int, val failedCount: Int) : VersionsMessage
}
