package mega.privacy.android.feature.settings.presentation.home.model

/**
 * Step of the logout flow that opens when the user selects "Log out".
 */
enum class LogoutStep {
    /**
     * The user must test the password before the logout, because the password reminder is due.
     */
    TestPassword,

    /**
     * The user must confirm the logout.
     */
    ConfirmLogout,
}
