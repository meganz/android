package mega.privacy.android.shared.nodes.dialog.batchrename.mapper

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameResult
import mega.privacy.android.shared.resources.R as sharedR
import javax.inject.Inject

/**
 * Maps a [BatchRenameResult] to the snackbar message.
 */
internal class BatchRenameResultMessageMapper(
    private val successMessage: (renamedCount: Int) -> String,
    private val partialFailureMessage: (renamedCount: Int, failedCount: Int) -> String,
) {

    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : this(
        successMessage = { renamedCount -> context.renamedText(renamedCount) },
        partialFailureMessage = { renamedCount, failedCount ->
            context.getString(
                sharedR.string.batch_rename_partial_failure_message,
                context.renamedText(renamedCount),
                context.resources.getQuantityString(
                    sharedR.plurals.batch_rename_failed_count,
                    failedCount,
                    failedCount,
                ),
            )
        },
    )

    operator fun invoke(result: BatchRenameResult): String =
        if (result.failedCount == 0) successMessage(result.renamedCount)
        else partialFailureMessage(result.renamedCount, result.failedCount)
}

private fun Context.renamedText(renamedCount: Int): String =
    resources.getQuantityString(
        sharedR.plurals.batch_rename_success_message,
        renamedCount,
        renamedCount,
    )
