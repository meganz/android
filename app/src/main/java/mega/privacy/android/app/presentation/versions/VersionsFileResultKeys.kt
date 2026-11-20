package mega.privacy.android.app.presentation.versions

/**
 * Keys of the result that the versions screens return to the caller. The legacy and the Compose
 * versions screens use the same keys, so that one result contract can read the result of both.
 */
object VersionsFileResultKeys {

    /**
     * Boolean extra. True when the user confirmed the deletion of the version history, which the
     * caller must do.
     */
    const val KEY_DELETE_VERSION_HISTORY = "deleteVersionHistory"

    /**
     * Long extra. The handle of the file whose version history must be deleted.
     */
    const val KEY_DELETE_NODE_HANDLE = "nodeHandle"
}
