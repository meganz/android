package mega.privacy.android.navigation.contract.settings

/**
 * Values of [SettingsItem.preferredOrdinal] for the items of the About settings screen, which are
 * bound with [AboutSettings].
 *
 * A module that contributes an About item must use the value of its item, so that the items show
 * in the order of the design even when the modules are in different Gradle modules. The values have
 * gaps of 10, so that a new item can go between two items without a change to the other values.
 */
object AboutSettingsOrdinal {
    /**
     * Position of the Privacy policy item.
     */
    const val PRIVACY_POLICY = 10

    /**
     * Position of the Cookie policy item.
     */
    const val COOKIE_POLICY = 20

    /**
     * Position of the Cookie settings item.
     */
    const val COOKIE_SETTINGS = 30

    /**
     * Position of the Terms of service item.
     */
    const val TERMS_OF_SERVICE = 40

    /**
     * Position of the item that opens the source code of the app.
     */
    const val SOURCE_CODE = 50

    /**
     * Position of the item that shows the versions of the app and of its libraries.
     */
    const val VERSIONS = 60

    /**
     * Position of the Delete account item.
     */
    const val DELETE_ACCOUNT = 70
}
