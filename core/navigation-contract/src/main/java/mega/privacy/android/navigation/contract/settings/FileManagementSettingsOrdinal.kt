package mega.privacy.android.navigation.contract.settings

/**
 * Values of [SettingsItem.preferredOrdinal] for the items of the File management settings screen,
 * which are bound with [FileManagementSettings].
 *
 * A module that contributes a File management item must use the value of its item, so that the
 * items show in the order of the design even when the modules are in different Gradle modules. The
 * values have gaps of 10, so that a new item can go between two items without a change to the
 * other values.
 */
object FileManagementSettingsOrdinal {
    /**
     * Position of the Rubbish bin item.
     */
    const val RUBBISH_BIN = 10

    /**
     * Position of the File versioning item.
     */
    const val FILE_VERSIONING = 20

    /**
     * Position of the item that clears the offline files.
     */
    const val CLEAR_OFFLINE_FILES = 30

    /**
     * Position of the item that clears the cache.
     */
    const val CLEAR_CACHE = 40

    /**
     * Position of the Sorting and view mode item.
     */
    const val SORTING_AND_VIEW_MODE = 50

    /**
     * Position of the Show hidden items item.
     */
    const val SHOW_HIDDEN_ITEMS = 60

    /**
     * Position of the Download location item.
     */
    const val DOWNLOAD_LOCATION = 70
}
