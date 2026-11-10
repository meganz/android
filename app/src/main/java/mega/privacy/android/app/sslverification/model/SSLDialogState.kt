package mega.privacy.android.app.sslverification.model

sealed interface SSLDialogState {
    data object Loading : SSLDialogState
    data class Ready(val webUrl: String) : SSLDialogState

    /**
     * The dialog must not show, because the failure is acknowledged or the connection is
     * verified again.
     */
    data object Hidden : SSLDialogState
}
