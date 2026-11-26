package mega.privacy.android.app.activities.contract

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import mega.privacy.android.app.main.VersionsFileActivity
import mega.privacy.android.app.utils.Constants

/**
 * Starts the legacy [VersionsFileActivity] for the file with the input handle. The screen deletes
 * the previous versions itself, so it has no result.
 */
class VersionsFileActivityContract : ActivityResultContract<Long, Unit>() {

    override fun createIntent(context: Context, input: Long): Intent =
        Intent(context, VersionsFileActivity::class.java).apply {
            putExtra(Constants.HANDLE, input)
        }

    override fun parseResult(resultCode: Int, intent: Intent?) = Unit
}
