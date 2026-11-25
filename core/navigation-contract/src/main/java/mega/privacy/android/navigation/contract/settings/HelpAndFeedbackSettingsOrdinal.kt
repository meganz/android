package mega.privacy.android.navigation.contract.settings

/**
 * Values of [SettingsItem.preferredOrdinal] for the items of the Help and feedback settings
 * screen, which are bound with [HelpAndFeedbackSettings].
 *
 * A module that contributes a Help and feedback item must use the value of its item, so that the
 * items show in the order of the design even when the modules are in different Gradle modules. The
 * values have gaps of 10, so that a new item can go between two items without a change to the
 * other values.
 */
object HelpAndFeedbackSettingsOrdinal {
    /**
     * Position of the Help Centre item.
     */
    const val HELP_CENTRE = 10

    /**
     * Position of the Report issue item.
     */
    const val REPORT_ISSUE = 20

    /**
     * Position of the Rate us item.
     */
    const val RATE_US = 30
}
