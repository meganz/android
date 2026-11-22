package mega.privacy.android.navigation.contract.settings

/**
 * Values of [SettingsItem.preferredOrdinal] for the items of the Security settings screen, which
 * are bound with [SecuritySettings].
 *
 * A module that contributes a Security item must use the value of its item, so that the items show
 * in the order of the design even when the modules are in different Gradle modules. The values have
 * gaps of 10, so that a new item can go between two items without a change to the other values.
 */
object SecuritySettingsOrdinal {
    /**
     * Position of the Recovery key item.
     */
    const val RECOVERY_KEY = 10

    /**
     * Position of the Passcode lock item.
     */
    const val PASSCODE_LOCK = 20

    /**
     * Position of the Change password item.
     */
    const val CHANGE_PASSWORD = 30

    /**
     * Position of the Two-factor authentication item.
     */
    const val TWO_FACTOR_AUTHENTICATION = 40

    /**
     * Position of the item that auto-accepts contact requests received through the QR code.
     */
    const val QR_CODE_AUTO_ACCEPT = 50

    /**
     * Position of the Hide recent activity item.
     */
    const val HIDE_RECENT_ACTIVITY = 60

    /**
     * Position of the Cookie settings item.
     */
    const val COOKIE_SETTINGS = 70
}
