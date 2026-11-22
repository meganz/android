package mega.privacy.android.domain.entity.preference

/**
 * Stable [FolderPreference] keys for browsing surfaces whose folders have no real node handle.
 *
 * A real folder's key is its base64 node handle. The other keys use a `section:` or `offline:`
 * prefix, which can never collide with a base64 handle or with each other.
 */
object FolderPreferenceKeys {
    const val INCOMING_SHARES = "section:incoming"
    const val OUTGOING_SHARES = "section:outgoing"
    const val LINKS = "section:links"

    /**
     * Key for the one sort order of the Incoming shares, Outgoing shares and Links tabs when the
     * Shared Items sort order is enabled. Only its sort order is used, because each tab keeps its
     * view type under its own key.
     */
    const val SHARED_ITEMS = "section:shared-items"

    private const val OFFLINE_PREFIX = "offline:"

    /**
     * Key for the Offline root. The root lists the folders of all [OfflineArea]s together, so its
     * key has no area. It starts with "/" after the prefix, so it cannot match an area key.
     */
    const val OFFLINE_ROOT = "$OFFLINE_PREFIX/"

    /**
     * Key for an Offline folder below the Offline root, for example `offline:cloud:/Docs/`,
     * `offline:backups:/Docs/` or `offline:incoming:<handle>:/Docs/`
     *
     * @param area the area that the folder was saved from, because the stored path is relative to
     * that area and the same path can exist in more than one area
     * @param path the folder's path in its area, ending with "/"
     */
    fun offlineFolder(area: OfflineArea, path: String): String {
        val areaSegment = when (area) {
            OfflineArea.CloudDrive -> "cloud"
            OfflineArea.Backups -> "backups"
            is OfflineArea.IncomingShare -> "incoming:${area.handle}"
        }
        return "$OFFLINE_PREFIX$areaSegment:$path"
    }

    /**
     * The area that an Offline folder was saved from
     */
    sealed interface OfflineArea {
        /**
         * Cloud Drive
         */
        data object CloudDrive : OfflineArea

        /**
         * Backups
         */
        data object Backups : OfflineArea

        /**
         * Incoming share
         *
         * @property handle handle of the incoming share that the folder is in
         */
        data class IncomingShare(val handle: String) : OfflineArea
    }
}
