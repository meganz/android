package mega.privacy.android.navigation.contract.settings

/**
 * Values of [SettingsItem.preferredOrdinal] for the rows of the settings landing screen, which are
 * bound with [RootSettings]. The landing screen sorts the rows of each [RootSettingsSection] by
 * these values.
 *
 * A module that contributes a landing row must use the value of its row, so that the rows show in
 * the order of the design even when the modules are in different Gradle modules. The values have
 * gaps of 10, so that a new row can go between two rows without a change to the other values.
 */
object RootSettingsOrdinal {
    /**
     * Position of the Appearance row.
     */
    const val APPEARANCE = 10

    /**
     * Position of the File management row.
     */
    const val FILE_MANAGEMENT = 20

    /**
     * Position of the Camera uploads row.
     */
    const val CAMERA_UPLOADS = 30

    /**
     * Position of the Sync row.
     */
    const val SYNC = 40

    /**
     * Position of the Media row.
     */
    const val MEDIA = 50

    /**
     * Position of the Chat and meetings row.
     */
    const val CHAT_AND_MEETINGS = 60

    /**
     * Position of the Security row.
     */
    const val SECURITY = 70

    /**
     * Position of the Advanced row.
     */
    const val ADVANCED = 80

    /**
     * Position of the Help and feedback row.
     */
    const val HELP_AND_FEEDBACK = 90

    /**
     * Position of the About row.
     */
    const val ABOUT = 100
}
