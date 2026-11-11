package mega.privacy.android.feature.auth.presentation.freeaccountlimit.model

/**
 * The reason why more than one free account is in the account switcher. It selects the title and
 * the description of the free account limit dialog.
 */
enum class FreeAccountLimitReason {

    /**
     * The user added a free account while another free account is in the account switcher.
     */
    AccountAdded,

    /** The Pro plan of the current account expired. */
    ProPlanExpired,
}
