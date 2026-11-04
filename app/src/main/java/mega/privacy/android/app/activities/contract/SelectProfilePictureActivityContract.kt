package mega.privacy.android.app.activities.contract

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import mega.privacy.android.app.main.FileExplorerActivity
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.entity.node.NodeId

/**
 * Select an image from the Cloud drive to set as the profile picture
 */
class SelectProfilePictureActivityContract : ActivityResultContract<Unit, NodeId?>() {

    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(context, FileExplorerActivity::class.java).apply {
            action = FileExplorerActivity.ACTION_CHOOSE_PROFILE_PICTURE
        }

    override fun parseResult(resultCode: Int, intent: Intent?): NodeId? =
        intent?.getLongArrayExtra(Constants.NODE_HANDLES)
            ?.firstOrNull()
            ?.takeIf { resultCode == Activity.RESULT_OK }
            ?.let { NodeId(it) }
}
