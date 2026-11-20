package mega.privacy.android.app.activities.contract

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import mega.privacy.android.app.presentation.versions.VersionsFileComposeActivity
import mega.privacy.android.app.presentation.versions.VersionsFileResultKeys.KEY_DELETE_NODE_HANDLE
import mega.privacy.android.app.presentation.versions.VersionsFileResultKeys.KEY_DELETE_VERSION_HISTORY

/**
 * Starts [VersionsFileComposeActivity] for the file with the input handle. The output is the handle
 * of the file whose version history the caller must delete, or null.
 */
class VersionsFileComposeActivityContract : ActivityResultContract<Long, Long?>() {

    override fun createIntent(context: Context, input: Long): Intent =
        VersionsFileComposeActivity.getIntent(context, input)

    override fun parseResult(resultCode: Int, intent: Intent?): Long? =
        parseVersionsFileResult(resultCode, intent)
}

/**
 * Reads the result of the legacy and the Compose versions screens, because both return the same
 * [KEY_DELETE_VERSION_HISTORY] and [KEY_DELETE_NODE_HANDLE] extras.
 */
internal fun parseVersionsFileResult(resultCode: Int, intent: Intent?): Long? =
    when {
        resultCode == Activity.RESULT_OK && intent?.extras != null
                && intent.getBooleanExtra(KEY_DELETE_VERSION_HISTORY, false) -> {
            intent.getLongExtra(KEY_DELETE_NODE_HANDLE, -1)
        }

        else -> null
    }
