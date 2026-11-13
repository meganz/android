package mega.privacy.android.navigation.contract.settings

/**
 * Values of [SettingsItem.preferredOrdinal] for the items of the Advanced settings screen, which
 * are bound with [AdvancedSettings].
 *
 * A module that contributes an Advanced item must use the value of its item, so that the items show
 * in the order of the design even when the modules are in different Gradle modules. The values have
 * gaps of 10, so that a new item can go between two items without a change to the other values.
 */
object AdvancedSettingsOrdinal {
    /**
     * Position of the item that stops the use of HTTP for transfers.
     */
    const val DONT_USE_HTTP = 10

    /**
     * Position of the Transfers item.
     */
    const val TRANSFERS = 20
}
