package mega.privacy.android.app.presentation.notification.model.extensions

import android.content.Context
import mega.privacy.android.domain.entity.FileRequestUploadAlert
import mega.privacy.android.domain.entity.LinkActivityAlert
import mega.privacy.android.domain.entity.NewSharedNodesAlert
import mega.privacy.android.shared.resources.R as sharedR

/** The counts an alert reports, as the row's own sentence. */
internal fun LinkActivityAlert.countsText(): (Context) -> String = { context ->
    val views = context.resources.getQuantityString(
        sharedR.plurals.notifications_link_activity_views,
        viewCount,
        viewCount
    )
    val downloads = context.resources.getQuantityString(
        sharedR.plurals.notifications_link_activity_downloads,
        downloadCount,
        downloadCount
    )
    context.getString(sharedR.string.notifications_link_activity_message, views, downloads)
}

internal fun FileRequestUploadAlert.countsText(): (Context) -> String =
    addedItemsText(folderCount = folderCount, fileCount = fileCount)

internal fun NewSharedNodesAlert.countsText(): (Context) -> String =
    addedItemsText(folderCount = folderCount, fileCount = fileCount)

private fun addedItemsText(folderCount: Int, fileCount: Int): (Context) -> String = { context ->
    when {
        folderCount > 0 && fileCount > 0 -> context.getString(
            sharedR.string.notifications_file_request_added_files_and_folders,
            context.resources.getQuantityString(
                sharedR.plurals.num_of_files_with_parameter,
                fileCount,
                fileCount
            ),
            context.resources.getQuantityString(
                sharedR.plurals.num_of_folders_with_parameter,
                folderCount,
                folderCount
            ),
        )

        folderCount > 0 -> context.resources.getQuantityString(
            sharedR.plurals.notifications_file_request_added_folders,
            folderCount,
            folderCount
        )

        else -> context.resources.getQuantityString(
            sharedR.plurals.notifications_file_request_added_files,
            fileCount,
            fileCount
        )
    }
}
