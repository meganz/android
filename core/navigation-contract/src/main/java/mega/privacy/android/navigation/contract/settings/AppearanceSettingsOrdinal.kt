package mega.privacy.android.navigation.contract.settings

/**
 * Values of [SettingsItem.preferredOrdinal] for the items of the Appearance settings screen, which
 * are bound with [AppearanceSettings].
 *
 * A module that contributes an Appearance item must use the value of its item, so that the items
 * show in the order of the design even when the modules are in different Gradle modules. The
 * values have gaps of 10, so that a new item can go between two items without a change to the
 * other values.
 */
object AppearanceSettingsOrdinal {
    /**
     * Position of the Colour theme item.
     */
    const val COLOUR_THEME = 10

    /**
     * Position of the Hide recent activity item.
     */
    const val HIDE_RECENT_ACTIVITY = 20

    /**
     * Position of the Customise navigation item.
     */
    const val CUSTOMISE_NAVIGATION = 30
}
