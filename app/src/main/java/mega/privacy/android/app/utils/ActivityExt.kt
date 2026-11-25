package mega.privacy.android.app.utils

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.annotation.IdRes
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment

@Suppress("UNCHECKED_CAST")
fun <F : Fragment> AppCompatActivity.getFragmentFromNavHost(
    @IdRes navHostId: Int,
    fragmentClass: Class<F>,
): F? {
    val navHostFragment = supportFragmentManager.findFragmentById(navHostId) ?: return null
    for (fragment in navHostFragment.childFragmentManager.fragments) {
        if (fragment.javaClass == fragmentClass) {
            return fragment as F
        }
    }
    return null
}

/**
 * Checks if intent can be handled by 3rd-party apps installed on the device
 */
fun Activity.canHandleIntent(intent: Intent) =
    packageManager.queryIntentActivities(intent, 0).isNotEmpty()


/**
 * Create intent to view a folder in 3rd-party file manager
 */
fun Activity.createViewFolderIntent(folderUri: Uri): Intent? {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        putExtra("android.provider.extra.INITIAL_URI", folderUri)
        putExtra("org.openintents.extra.ABSOLUTE_PATH", folderUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    intent.setDataAndType(folderUri, "resource/folder")
    if (canHandleIntent(intent)) return intent
    return null
}