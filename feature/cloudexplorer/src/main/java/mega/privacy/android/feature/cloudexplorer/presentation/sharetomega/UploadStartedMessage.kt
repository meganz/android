package mega.privacy.android.feature.cloudexplorer.presentation.sharetomega

import android.content.res.Resources
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The message for an upload that says where it is going: the folder when its name is known, MEGA
 * otherwise.
 */
internal fun Resources.uploadStartedMessage(count: Int, destinationName: String?): String =
    destinationName?.let { name ->
        getQuantityString(
            sharedR.plurals.share_to_mega_upload_started_to_folder,
            count,
            count,
            name,
        )
    } ?: getQuantityString(sharedR.plurals.share_to_mega_upload_started, count, count)
