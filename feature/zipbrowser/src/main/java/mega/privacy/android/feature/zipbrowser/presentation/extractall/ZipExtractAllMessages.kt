package mega.privacy.android.feature.zipbrowser.presentation.extractall

import android.content.res.Resources
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllDestination
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllFailureReason
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllOutcome
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllResult
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllStopReason
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Builds the texts for the outcome of an extraction. The browser and the notifications share
 * them, so that the user sees the same text in both places.
 */
internal object ZipExtractAllMessages {

    fun progressText(
        resources: Resources,
        destination: ZipExtractAllDestination,
        completed: Int,
        total: Int,
    ): String = resources.getQuantityString(
        when (destination) {
            is ZipExtractAllDestination.Device -> sharedR.plurals.zip_browser_extract_all_progress_device
            is ZipExtractAllDestination.CloudDrive ->
                sharedR.plurals.zip_browser_extract_all_progress_cloud_drive
        },
        total,
        completed,
        total,
    )

    /**
     * The message when every file is extracted.
     */
    fun doneText(resources: Resources, result: ZipExtractAllResult, count: Int): String =
        resources.getQuantityString(
            when (result.request.destination) {
                is ZipExtractAllDestination.Device -> sharedR.plurals.zip_browser_extract_all_done_device
                is ZipExtractAllDestination.CloudDrive ->
                    sharedR.plurals.zip_browser_extract_all_done_cloud_drive
            },
            count,
            count,
        )

    fun failedTitle(resources: Resources, outcome: ZipExtractAllOutcome.Finished): String =
        resources.getQuantityString(
            sharedR.plurals.zip_browser_extract_all_failed_title,
            outcome.failedCount,
            outcome.failedCount,
        )

    /**
     * The number of extracted files, then the files that failed and the reason. Names at most
     * two failed files.
     */
    fun failedBody(
        resources: Resources,
        destination: ZipExtractAllDestination,
        outcome: ZipExtractAllOutcome.Finished,
    ): String {
        val saved = resources.getQuantityString(
            when (destination) {
                is ZipExtractAllDestination.Device -> sharedR.plurals.zip_browser_extract_all_failed_body_device
                is ZipExtractAllDestination.CloudDrive ->
                    sharedR.plurals.zip_browser_extract_all_failed_body_cloud_drive
            },
            outcome.succeededCount,
            outcome.succeededCount,
            outcome.totalCount,
        )
        val names = failedNames(resources, outcome) ?: return saved
        val reason = when (outcome.failureReason) {
            ZipExtractAllFailureReason.Damaged ->
                resources.getString(sharedR.string.zip_browser_extract_all_reason_damaged, names)

            ZipExtractAllFailureReason.PasswordProtected -> resources.getQuantityString(
                sharedR.plurals.zip_browser_extract_all_reason_password,
                outcome.failedCount,
                names,
            )

            ZipExtractAllFailureReason.Unsafe -> resources.getQuantityString(
                sharedR.plurals.zip_browser_extract_all_reason_unsafe,
                outcome.failedCount,
                names,
            )

            ZipExtractAllFailureReason.NotSaved ->
                resources.getString(sharedR.string.zip_browser_extract_all_reason_not_saved, names)

            ZipExtractAllFailureReason.Mixed, null ->
                resources.getString(sharedR.string.zip_browser_extract_all_reason_other, names)
        }
        return "$saved $reason"
    }

    fun stoppedText(resources: Resources, reason: ZipExtractAllStopReason): String =
        resources.getString(
            when (reason) {
                ZipExtractAllStopReason.NoConnection -> sharedR.string.zip_browser_extract_stopped_offline
                ZipExtractAllStopReason.NotEnoughSpace -> sharedR.string.zip_browser_extract_all_stopped_no_space
                ZipExtractAllStopReason.UploadNotStarted -> sharedR.string.zip_browser_extract_all_stopped_upload
                ZipExtractAllStopReason.Unreadable -> sharedR.string.zip_browser_extract_all_stopped_unreadable
            }
        )

    private fun failedNames(resources: Resources, outcome: ZipExtractAllOutcome.Finished): String? {
        val names = outcome.failedNames
        return when {
            names.isEmpty() -> null
            names.size == 1 ->
                resources.getString(sharedR.string.zip_browser_extract_all_failed_names_one, names[0])

            names.size == 2 -> resources.getString(
                sharedR.string.zip_browser_extract_all_failed_names_two,
                names[0],
                names[1],
            )

            else -> resources.getQuantityString(
                sharedR.plurals.zip_browser_extract_all_failed_names_more,
                names.size - 2,
                names[0],
                names[1],
                names.size - 2,
            )
        }
    }
}
