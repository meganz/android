package mega.privacy.android.app.activities.contract

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import mega.privacy.android.app.presentation.versions.VersionsFileComposeActivity

/**
 * Starts [VersionsFileComposeActivity] for the file with the input handle. The screen deletes the
 * previous versions itself, so it has no result.
 */
class VersionsFileComposeActivityContract : ActivityResultContract<Long, Unit>() {

    override fun createIntent(context: Context, input: Long): Intent =
        VersionsFileComposeActivity.getIntent(context, input)

    override fun parseResult(resultCode: Int, intent: Intent?) = Unit
}
