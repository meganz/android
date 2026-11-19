package mega.privacy.android.app.presentation.versions.opener

import android.content.Context
import mega.privacy.android.app.presentation.versions.model.VersionFileOpenAction

/**
 * Opens a version of a file in the viewer of its type, with the options of the versions screen
 */
interface VersionFileOpener {

    /**
     * Opens the viewer of the action
     *
     * @param context The context that starts the viewer
     * @param action The viewer to open
     * @return True when the viewer opened, false when it could not open
     */
    suspend fun open(context: Context, action: VersionFileOpenAction): Boolean
}
