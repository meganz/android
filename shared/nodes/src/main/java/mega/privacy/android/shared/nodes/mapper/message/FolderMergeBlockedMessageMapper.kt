package mega.privacy.android.shared.nodes.mapper.message

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import mega.privacy.android.shared.resources.R as SharedR
import javax.inject.Inject

/**
 * Maps the names of the folders that were not merged, because a shared folder is involved, to the
 * message that the name-collision screen returns to its caller. The message is a resolved string
 * like the copy and move messages, because the caller shows the message as it is.
 */
class FolderMergeBlockedMessageMapper @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /**
     * Invoke
     *
     * @param folderNames The names of the folders that were not merged.
     * @return One line for each folder, or null when [folderNames] is empty.
     */
    operator fun invoke(folderNames: List<String>): String? =
        folderNames
            .map { context.getString(SharedR.string.name_collision_folder_merge_blocked_message, it) }
            .takeIf { it.isNotEmpty() }
            ?.joinToString(separator = "\n")
}
